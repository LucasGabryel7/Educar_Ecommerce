# Autenticação do Educar

O login usa SmallRye JWT e SmallRye JWT Build do BOM do Quarkus. O BCrypt vem de Quarkus Elytron Security Common e usa custo 12. O limite de 72 bytes UTF-8 é verificado antes do hash ou da verificação. Espaços da senha são preservados. Credenciais incorretas, contas inexistentes e contas inativas recebem a mesma resposta, com uma verificação BCrypt de custo equivalente para e-mails inexistentes.

`Usuario` é a identidade de segurança. Seus campos são nome, e-mail normalizado e único, hash, perfil textual (`ADMIN` ou `CLIENTE`), situação ativa e vínculo opcional com `Aluno`. A associação unidirecional tem chave estrangeira única e não usa cascata. A exclusão de um aluno vinculado é rejeitada pelo serviço e protegida pela chave estrangeira.

## Configuração no Windows

Em PowerShell, com OpenSSL instalado, gere o par RSA local. A pasta `.jwt` é ignorada pelo Git. Restrinja o acesso ao arquivo privado à conta que executa a aplicação.

```powershell
New-Item -ItemType Directory -Path .jwt -Force
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out .jwt/private.pem
openssl pkey -in .jwt/private.pem -pubout -out .jwt/public.pem
```

- Defina `EDUCAR_DB_USER` e `EDUCAR_DB_PASSWORD` em um `.env` local ou na sessão com as credenciais do banco de desenvolvimento. Use o [exemplo de configuração](.env.example) e execute `.\mvnw.cmd quarkus:dev` na raiz.
- Desenvolvimento usa `.jwt/public.pem` e `.jwt/private.pem` por padrão. Em produção defina `EDUCAR_JWT_PUBLIC_KEY` e `EDUCAR_JWT_PRIVATE_KEY` com caminhos externos precedidos de `file:`, como `file:C:/EducarSegredos/public.pem`. Use um par por ambiente. Nunca distribua a chave privada dentro da aplicação.
- `EDUCAR_JWT_ISSUER`, `EDUCAR_JWT_AUDIENCE` e `EDUCAR_JWT_TTL` configuram emissor, audiência e validade em segundos. O padrão é 1800 segundos.
- Para testes, defina `EDUCAR_TEST_DB_USER` e `EDUCAR_TEST_DB_PASSWORD` para um banco `autoescola_test` descartável, distinto de `autoescola`. Confirme o destino efetivo e verifique a ausência de sobrescritas de datasource ou JWT antes de executar `.\mvnw.cmd test`. O esquema é recriado. O Quarkus gera um par RSA efêmero próprio do ambiente de teste.

Versões anteriores do repositório contêm valores fixos de conexão. Se esses valores forem credenciais reais, considere-as expostas a quem possui acesso ao histórico.

### Contas iniciais

Para criar o primeiro administrador, forneça `EDUCAR_BOOTSTRAP_ADMIN_ENABLED=true`, `EDUCAR_BOOTSTRAP_ADMIN_EMAIL` e `EDUCAR_BOOTSTRAP_ADMIN_PASSWORD` à sessão da aplicação. Para uma conta de demonstração de perfil `CLIENTE` sem aluno vinculado, faça o mesmo com `EDUCAR_BOOTSTRAP_DEMO_ENABLED`, `EDUCAR_BOOTSTRAP_DEMO_EMAIL` e `EDUCAR_BOOTSTRAP_DEMO_PASSWORD` no modo de desenvolvimento.

Desligue as opções após a criação. A existência de qualquer `ADMIN`, inclusive inativo, impede outro pelo bootstrap. O PostgreSQL serializa inicializações concorrentes com um bloqueio transacional da tabela de usuários. Contas existentes são preservadas. O bootstrap fica desativado por padrão e é ignorado em testes. Os endpoints públicos de cadastro atribuem exclusivamente o perfil `CLIENTE`.

## API e permissões

| Operação | Sem token | CLIENTE | ADMIN |
|---|---|---|---|
| `POST /auth/login` | Público | Público | Público |
| `POST /usuarios/cadastro-simples` e `POST /usuarios/cadastro-completo` | Público | Público | Público |
| `GET /catalogo` e `GET /catalogo/{id}` | Público | Público | Público |
| `GET /auth/me` | 401 | Permitido | Permitido |
| `POST /usuarios/me/pedidos` | 401 | Permitido com aluno ativo | 403 |
| `GET /usuarios/me/pedidos` e `GET /usuarios/me/pedidos/{id}` | 401 | Permitido para o titular | 403 |
| CRUDs administrativos, incluindo alunos e pedidos | 401 | 403 | Permitido |

Envie `POST /auth/login` com `Content-Type: application/json`. Exemplo fictício:

```json
{"email":"aluno@example.test","senha":"<senha-da-conta>"}
```

Exemplo de resposta `200`:

```json
{
  "token": "<JWT>",
  "tipoToken": "Bearer",
  "expiresIn": 1800,
  "usuario": {"id":42,"nome":"Aluno de exemplo","email":"aluno@example.test","perfil":"CLIENTE","ativo":true,"idAluno":null}
}
```

Envie `Authorization: Bearer <JWT>` para `GET /auth/me`. A resposta tem a mesma estrutura do campo `usuario`. Entradas inválidas retornam 400, credenciais inválidas retornam 401 e permissões insuficientes retornam 403.

O token RS256 contém `iss`, `sub` (ID da conta), `groups`, `iat`, `exp`, `aud` e `auth_version` (versão de autenticação em formato textual). O Quarkus valida assinatura e claims. Um augmentor de identidade consulta a conta para cada autenticação JWT e exige que ela esteja ativa, com o perfil e a versão de autenticação presentes no token. A verificação vale para requisições subsequentes. Falhas antes da camada REST usam as respostas de segurança do Quarkus.

A rota `PATCH /usuarios/me/senha` aceita `senhaAtual`, `novaSenha` e `confirmacaoNovaSenha` de um `CLIENTE` autenticado e retorna `204 No Content`. A troca de senha atualiza o hash e incrementa a versão na mesma transação. Faça novo login após a troca ou ao usar um token emitido antes da introdução de `auth_version`. Alterações de nome ou e-mail preservam a versão. Em bancos que usam atualização de esquema pelo Hibernate, a coluna `usuario.versao_autenticacao` é criada com valor inicial zero para contas novas e preexistentes.

## Compra e histórico

Envie o cabeçalho `Authorization: Bearer <JWT>` nos três endpoints. Para registrar uma compra, use `POST /usuarios/me/pedidos` com `Content-Type: application/json` e informe IDs de ofertas do catálogo.

```json
{
  "itens": [
    {"idOferta": 1, "quantidade": 2},
    {"idOferta": 5, "quantidade": 1}
  ]
}
```

O POST retorna `201 Created`, com o pedido e o cabeçalho `Location` apontando para seu detalhe. A API associa o pedido ao aluno da conta identificada pelo JWT. Um cadastro incompleto ou aluno inativo recebe `409 Conflict`. São aceitas de 1 a 50 ofertas distintas, com quantidades inteiras de 1 a 1.000 por oferta. Envie cada oferta uma vez. Campos adicionais, duplicatas de oferta e valores que ultrapassem R$ 99.999.999,99 geram `400`. Se uma oferta não existir, o POST retorna `404` e a compra inteira é descartada.

A aula prática, a aula teórica e o pacote usam o preço vigente no catálogo. Para o pacote, vale seu próprio preço cadastrado. O servidor calcula e persiste os valores e inicia o pedido em `AGUARDANDO_PAGAMENTO`. Cada item mantém o ID da oferta, o nome e o preço unitário registrados na compra, além da quantidade e do subtotal. A descrição e a composição atual da oferta podem ser consultadas no catálogo.

`GET /usuarios/me/pedidos` retorna `200 OK` com os pedidos do aluno em ordem de data e ID decrescentes, inclusive os cancelados. Um cadastro simples ou um aluno sem pedidos recebe `[]`. O aluno inativo pode consultar suas compras. Use `GET /usuarios/me/pedidos/{id}` para o detalhe. Um pedido inexistente ou vinculado a outro aluno recebe a mesma resposta `404`.

O módulo administrativo continua podendo cadastrar pedidos e alterar status. O `DELETE /pedidos/{id}` retorna `409` para compras criadas pelo cliente. Para cancelá-las, altere o status para `CANCELADO`. A exclusão administrativa de uma oferta vinculada a um pedido retorna `409` com Problem Details e preserva os favoritos. Quando a oferta pode ser excluída, suas associações de favoritos são removidas.

## Recuperação de senha

- Envie `POST /usuarios/recuperar-senha` com `{"email":"cliente@example.test"}`. Um e-mail com formato válido recebe `202 Accepted` e a mesma mensagem, inclusive quando a conta não é elegível ou está no intervalo mínimo de 60 segundos.
- Quando chegar a mensagem, copie o código para `POST /usuarios/redefinir-senha` com `{"token":"<codigo-recebido>","novaSenha":"<nova-senha>","confirmacaoNovaSenha":"<nova-senha>"}`. O sucesso retorna `204 No Content`. Em seguida, faça login com a nova senha.

O e-mail contém um código opaco de 256 bits em Base64 URL-safe. O banco guarda apenas seu SHA-256, a associação com a conta, os horários e o estado do último código. A validade padrão é de 15 minutos e pode ser configurada em `EDUCAR_RECUPERACAO_SENHA_VALIDADE` como duração ISO-8601. Uma nova emissão elegível substitui o código anterior. Alterações de senha ou de e-mail invalidam códigos pendentes. A redefinição também invalida JWTs anteriores incrementando `auth_version`.

Para demonstrar no Windows, execute o binário do Mailpit com as interfaces locais:

```powershell
.\mailpit.exe --listen 127.0.0.1:8025 --smtp 127.0.0.1:1025
```

Com a aplicação rodando, solicite a recuperação de uma conta `CLIENTE` ativa pelo Swagger UI. Abra a caixa do Mailpit em `http://127.0.0.1:8025/` e copie o código diretamente para a requisição de redefinição. [Instalação do Mailpit](https://mailpit.axllent.org/docs/install/)

Os valores SMTP padrão apontam para esse servidor local na porta 1025. Para outro servidor, configure `QUARKUS_MAILER_HOST`, `QUARKUS_MAILER_PORT` e `QUARKUS_MAILER_FROM`, além de `QUARKUS_MAILER_USERNAME` e `QUARKUS_MAILER_PASSWORD` quando o servidor exigir autenticação. Para segurança no transporte, configure `QUARKUS_MAILER_START_TLS=REQUIRED` ou `QUARKUS_MAILER_TLS=true` conforme o servidor. O perfil de teste usa a caixa simulada do Mailer. [Configuração do Quarkus Mailer](https://quarkus.io/guides/mailer-reference/)

O processamento da solicitação ocorre em uma fila limitada em memória. O envio começa depois da confirmação da transação. Se o SMTP informar falha, a emissão é invalidada e o intervalo mínimo continua valendo. Paradas do processo, fila cheia e atrasos ou rejeições posteriores à aceitação SMTP podem impedir a entrega. Se isso acontecer, aguarde o intervalo e solicite outro código.

## Atualização de instalações anteriores

Tokens emitidos com o grupo legado `Usuario` exigem novo login. Se houver registros legados ou uma restrição de perfil que ainda aceite o valor antigo, planeje uma migração autorizada antes de iniciar a aplicação atualizada. Com a aplicação parada, faça backup e confira os valores existentes e a definição do esquema. Em uma transação, ajuste a restrição de perfil conforme necessário, converta apenas as linhas de `Usuario` para `CLIENTE`, valide a contagem e reaplique uma restrição que aceite `ADMIN` e `CLIENTE`. Reverta caso qualquer verificação falhe. A mesma alteração de restrição pode ser necessária em uma tabela vazia criada no esquema anterior.

## Limitação de tentativas de login

O servidor conta recusas de credenciais por endereço IP da conexão, independentemente do e-mail informado ou da existência da conta. Por padrão, a quinta recusa dentro de cinco minutos ainda retorna o `401` genérico e inicia uma pausa de cinco minutos para aquela origem. Durante a pausa, o login responde `429` com Problem Details e `Retry-After` em segundos. A limitação afeta apenas novos logins. JWTs já emitidos continuam seguindo suas regras de validade.

As propriedades `educar.login.max-falhas`, `educar.login.janela`, `educar.login.bloqueio` e `educar.login.max-origens` configuram a política. Use durações ISO-8601 nas propriedades de tempo. Tentativas em andamento ocupam vagas enquanto o BCrypt é executado. Se elas ocuparem todas as vagas disponíveis, o servidor pode responder `429` temporariamente. Em caso de capacidade cheia, novas origens recebem `429`. Novas tentativas acionam a limpeza de entradas expiradas, no máximo uma vez por minuto.

O Quarkus está configurado para usar o endereço da conexão direta. Atrás de um proxy reverso ou NAT, clientes que compartilham um endereço também compartilham a cota. O limite está em memória por instância e reinicia com o processo. Origens distribuídas ou instâncias distintas têm cotas independentes. Os logs de autenticação omitem credenciais, e-mails, tokens e IPs.

[JWT e RBAC no Quarkus](https://quarkus.io/guides/security-jwt/) · [Assinatura de JWT no Quarkus](https://quarkus.io/guides/security-jwt-build/)
