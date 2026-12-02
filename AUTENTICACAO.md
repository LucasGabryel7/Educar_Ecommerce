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

- Defina `EDUCAR_DB_USER` e `EDUCAR_DB_PASSWORD` na sessão com as credenciais do banco de desenvolvimento. Execute `.\mvnw.cmd quarkus:dev` na raiz.
- Desenvolvimento usa `.jwt/public.pem` e `.jwt/private.pem` por padrão. Em produção defina `EDUCAR_JWT_PUBLIC_KEY` e `EDUCAR_JWT_PRIVATE_KEY` com caminhos externos precedidos de `file:`, como `file:C:/EducarSegredos/public.pem`. Use um par por ambiente. Nunca distribua a chave privada dentro da aplicação.
- `EDUCAR_JWT_ISSUER`, `EDUCAR_JWT_AUDIENCE` e `EDUCAR_JWT_TTL` configuram emissor, audiência e validade em segundos. O padrão é 1800 segundos.
- Para testes, defina `EDUCAR_TEST_DB_USER` e `EDUCAR_TEST_DB_PASSWORD` para um banco `autoescola_test` descartável, distinto de `autoescola`. Confirme o destino efetivo e verifique a ausência de sobrescritas de datasource ou JWT antes de executar `.\mvnw.cmd test`. O esquema é recriado. O Quarkus gera um par RSA efêmero próprio do ambiente de teste.

Versões anteriores do repositório contêm valores fixos de conexão. Se esses valores forem credenciais reais, considere-as expostas a quem possui acesso ao histórico.

### Contas iniciais

Para criar o primeiro administrador, forneça `EDUCAR_BOOTSTRAP_ADMIN_ENABLED=true`, `EDUCAR_BOOTSTRAP_ADMIN_EMAIL` e `EDUCAR_BOOTSTRAP_ADMIN_PASSWORD` à sessão da aplicação. Para uma conta de demonstração de perfil `CLIENTE` sem aluno vinculado, faça o mesmo com `EDUCAR_BOOTSTRAP_DEMO_ENABLED`, `EDUCAR_BOOTSTRAP_DEMO_EMAIL` e `EDUCAR_BOOTSTRAP_DEMO_PASSWORD` no modo de desenvolvimento.

Desligue as opções após a criação. A existência de qualquer `ADMIN`, inclusive inativo, impede outro pelo bootstrap. O PostgreSQL serializa inicializações concorrentes com um bloqueio transacional da tabela de usuários. Contas existentes são preservadas. A inicialização fica desativada por padrão e não executa em testes. Nenhum endpoint público cria contas ou atribui perfis.

## API e permissões

| Operação | Sem token | CLIENTE | ADMIN |
|---|---|---|---|
| `POST /auth/login` | Público | Público | Público |
| `GET /catalogo` e `GET /catalogo/{id}` | Público | Público | Público |
| `GET /auth/me` | 401 | Permitido | Permitido |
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

O token RS256 contém `iss`, `sub` (ID da conta), `groups`, `iat`, `exp` e `aud`. O Quarkus valida assinatura e claims. Um augmentor de identidade consulta a conta para cada autenticação JWT e rejeita a identidade se a conta tiver sido removida, desativada ou estiver com perfil diferente. A verificação vale para requisições subsequentes e não cancela uma operação que já tenha sido autorizada. Falhas antes da camada REST usam as respostas de segurança do Quarkus.

## Atualização de instalações anteriores

Tokens emitidos com o grupo legado `Usuario` exigem novo login. Se houver registros legados ou uma restrição de perfil que ainda aceite o valor antigo, planeje uma migração autorizada antes de iniciar a aplicação atualizada. Com a aplicação parada, faça backup e confira os valores existentes e a definição do esquema. Em uma transação, ajuste a restrição de perfil conforme necessário, converta apenas as linhas de `Usuario` para `CLIENTE`, valide a contagem e reaplique uma restrição que aceite `ADMIN` e `CLIENTE`. Reverta caso qualquer verificação falhe. A mesma alteração de restrição pode ser necessária em uma tabela vazia criada no esquema anterior.

A limitação de tentativas de login fica pendente para a auditoria final de segurança do backend.

[JWT e RBAC no Quarkus](https://quarkus.io/guides/security-jwt/) · [Assinatura de JWT no Quarkus](https://quarkus.io/guides/security-jwt-build/)
