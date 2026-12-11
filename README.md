# Educar E-commerce

O Educar é um Web Service REST para comercialização de aulas e pacotes de autoescola. O projeto reúne um catálogo público, operações de compra para clientes e recursos administrativos para gerenciar ofertas, pedidos e agendamentos.

## Identificação acadêmica

| Campo | Identificação |
| --- | --- |
| Instituição | Universidade Estadual do Tocantins — UNITINS |
| Curso | Sistemas de Informação |
| Disciplina | Tópicos em Programação I |
| Desenvolvedor | Lucas Gabryel Pereira Santos |
| Ano | 2026 |

## Funcionalidades

- **Acesso público.** Consulte as ofertas por nome, tipo, faixa de preço ou ID. A API oferece login, cadastro simples ou completo de cliente e recuperação de senha.
- **Cliente.** Gerencie os próprios dados, senha e favoritos. Complete o cadastro para registrar compras. Consulte o próprio histórico, inclusive pedidos cancelados.
- **Administração.** Gerencie alunos, instrutores, veículos, autoescolas, categorias de habilitação, aulas práticas, aulas teóricas e pacotes. Cadastre e acompanhe agendamentos e pedidos administrativos.
- **Logs.** Os 15 Resources registram consultas em `DEBUG`, operações relevantes concluídas em `INFO` e recusas de login em `WARN`. O perfil `dev` habilita `DEBUG` para a categoria dos Resources.

## Tecnologias e arquitetura

O projeto usa Java 25, Quarkus 3.39.5, Quarkus REST com Jackson, CDI/ArC, Hibernate ORM com Panache, Jakarta Validation, PostgreSQL via JDBC, SmallRye JWT, SmallRye OpenAPI com Swagger UI e Quarkus Mailer. Os testes usam JUnit e REST Assured. O Maven Wrapper 3.3.4 executa o Maven 3.9.16.

```text
.mvn/wrapper/                    Configuração do Maven Wrapper
src/main/java/br/unitins/
  resource/                      Endpoints REST, validação de entradas e respostas HTTP
  dto/                           Contratos de entrada, saída e projeções do catálogo
  service/                       Regras de negócio e transações
  repository/                    Consultas e persistência via Panache
  model/                         Entidades JPA, relacionamentos e tipos de domínio
  security/                      Revalidação da identidade autenticada
  problem/                       Problem Details e diagnóstico sanitizado
  problem/mapper/                Conversão de exceções em respostas HTTP
src/main/resources/              Configuração da aplicação e dados iniciais
src/main/docker/                 Dockerfiles para os modos de empacotamento do Quarkus
src/test/java/br/unitins/         Testes REST, de serviço, persistência e validação
```

`OfertaAula` usa herança JPA `JOINED` para aulas teóricas, aulas práticas e pacotes. Os itens de pacote e de pedido referenciam ofertas. Um pedido pertence a um aluno e preserva o nome e o preço unitário praticados em cada item. Os valores monetários usam `BigDecimal`.

Uma conta `Usuario` pode ter um vínculo único com `Aluno`. Os favoritos pertencem à conta, com unicidade por oferta. A exclusão de uma oferta com pedido vinculado é bloqueada. Pedidos criados pelo cliente podem ser cancelados e continuam no histórico. Agendamentos relacionam aluno, instrutor, veículo e aula prática. As escritas usam bloqueios transacionais para preservar a disponibilidade e a compatibilidade de categoria.

## Pré-requisitos e configuração

Instale JDK 25, PostgreSQL, Git e OpenSSL. O Maven Wrapper faz parte do projeto. Use Mailpit se quiser demonstrar a recuperação de senha localmente.

### Bancos de dados

Os endereços padrão são `localhost:5432/autoescola` para a aplicação e `localhost:5432/autoescola_test` para os testes. Em uma instalação nova, abra `psql -h localhost -U postgres -d postgres` com uma conta que possa criar papéis e bancos. O exemplo abaixo usa papéis distintos e pede as senhas de forma interativa.

```sql
CREATE ROLE educar_dev LOGIN;
\password educar_dev
CREATE ROLE educar_test LOGIN;
\password educar_test
CREATE DATABASE autoescola OWNER educar_dev;
CREATE DATABASE autoescola_test OWNER educar_test;
```

O Hibernate usa `update` no banco de desenvolvimento. **O perfil `test` usa `drop-and-create` e recria o esquema.** Confirme o perfil, a URL JDBC efetiva e as sobrescritas de configuração antes de rodar a suíte. Use um banco `autoescola_test` isolado e descartável.

### Variáveis de ambiente

Em uma instalação sem `.env`, copie [`.env.example`](.env.example) para `.env` na raiz e substitua os placeholders pelas credenciais locais. No PowerShell, use `Copy-Item .env.example .env`. No Linux, use `cp .env.example .env`. As mesmas variáveis podem ser fornecidas pela sessão do terminal.

| Variáveis | Uso |
| --- | --- |
| `EDUCAR_DB_USER`, `EDUCAR_DB_PASSWORD` | Conexão padrão com o PostgreSQL. |
| `EDUCAR_TEST_DB_USER`, `EDUCAR_TEST_DB_PASSWORD` | Conexão do perfil de testes. |
| `EDUCAR_JWT_PUBLIC_KEY`, `EDUCAR_JWT_PRIVATE_KEY` | Localização das chaves RSA. Em `dev`, o padrão aponta para `.jwt/`. Em `prod`, forneça os caminhos. |
| `EDUCAR_JWT_ISSUER`, `EDUCAR_JWT_AUDIENCE`, `EDUCAR_JWT_TTL` | Emissor, audiência e validade do JWT. A validade padrão é de 1.800 segundos. |
| `EDUCAR_BOOTSTRAP_ADMIN_ENABLED`, `EDUCAR_BOOTSTRAP_ADMIN_EMAIL`, `EDUCAR_BOOTSTRAP_ADMIN_PASSWORD` | Inicialização do primeiro administrador. O bootstrap fica desativado por padrão. |
| `EDUCAR_BOOTSTRAP_DEMO_ENABLED`, `EDUCAR_BOOTSTRAP_DEMO_EMAIL`, `EDUCAR_BOOTSTRAP_DEMO_PASSWORD` | Inicialização opcional de um cliente de demonstração no modo `dev`. |
| `EDUCAR_LOGIN_MAX_FALHAS`, `EDUCAR_LOGIN_JANELA`, `EDUCAR_LOGIN_BLOQUEIO`, `EDUCAR_LOGIN_MAX_ORIGENS` | Limite de recusas, janela, duração do bloqueio e capacidade por instância. Use ISO-8601 para as durações. |
| `EDUCAR_RECUPERACAO_SENHA_VALIDADE` | Validade do código de recuperação em ISO-8601. O padrão é `PT15M`. |
| `QUARKUS_MAILER_HOST`, `QUARKUS_MAILER_PORT`, `QUARKUS_MAILER_FROM` | Servidor, porta e remetente SMTP. Para autenticação ou TLS, veja [AUTENTICACAO.md](AUTENTICACAO.md). |
| `QUARKUS_DATASOURCE_JDBC_URL` | Sobrescrita opcional da conexão JDBC. Confirme a configuração também no perfil ativo antes de executar testes. |

### Chaves e primeiro administrador

Crie o diretório `.jwt` na raiz com `New-Item -ItemType Directory -Path .jwt -Force` no PowerShell ou `mkdir -p .jwt` no Linux. Em uma instalação nova, gere o par RSA com OpenSSL.

```sh
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out .jwt/private.pem
openssl pkey -in .jwt/private.pem -pubout -out .jwt/public.pem
```

Restrinja o acesso ao arquivo privado. Em teste, o Quarkus usa um par efêmero. **Mantenha o `.env` local e as chaves privadas fora do GitHub e do ZIP de entrega.**

Para criar o primeiro administrador, configure `EDUCAR_BOOTSTRAP_ADMIN_ENABLED=true` e preencha as duas variáveis de credenciais do administrador no ambiente local. Inicie a aplicação. Depois da criação, desative a opção e remova as credenciais de bootstrap do ambiente. A existência de uma conta `ADMIN` impede a criação de outra por esse procedimento. [Detalhes de autenticação e bootstrap](AUTENTICACAO.md)

## Execução

Na raiz do projeto, execute os comandos adequados ao seu sistema.

| Operação | Windows PowerShell | Linux |
| --- | --- | --- |
| Iniciar em desenvolvimento | `.\mvnw.cmd quarkus:dev` | `./mvnw quarkus:dev` |
| Executar a suíte completa | `.\mvnw.cmd clean test` | `./mvnw clean test` |
| Gerar o artefato após validar a suíte | `.\mvnw.cmd package -DskipTests` | `./mvnw package -DskipTests` |

No modo de desenvolvimento, os endereços locais usam a porta HTTP padrão `8080`.

- [Swagger UI](http://localhost:8080/q/swagger-ui/) para consultar operações e testar chamadas.
- [OpenAPI](http://localhost:8080/q/openapi) para ler o contrato gerado. Use `?format=json` para obter JSON.
- [Quarkus Dev UI](http://localhost:8080/q/dev-ui/) para inspecionar a aplicação em desenvolvimento.

O empacotamento JVM gera `target/quarkus-app/quarkus-run.jar`. Mantenha o diretório `target/quarkus-app/` completo. Para executar com `java -jar target/quarkus-app/quarkus-run.jar`, configure o banco e as chaves externas exigidas pelo perfil `prod`.

Para demonstrar a recuperação de senha, inicie `./mailpit.exe --listen 127.0.0.1:8025 --smtp 127.0.0.1:1025` no Windows ou `mailpit --listen 127.0.0.1:8025 --smtp 127.0.0.1:1025` no Linux com o binário no `PATH`. A aplicação usa a porta SMTP `1025`. Consulte as mensagens na [caixa local do Mailpit](http://127.0.0.1:8025/).

## Autenticação e segurança

- O login emite JWT assinado com RS256. As senhas usam BCrypt com custo 12. No Swagger UI, faça login e cole apenas o valor do token em **Authorize**. Em chamadas diretas, envie `Authorization: Bearer <JWT>`.
- `ADMIN` acessa os módulos administrativos. `CLIENTE` acessa as operações da própria conta. A cada autenticação por JWT, a aplicação revalida no banco a conta ativa, o perfil e a versão de autenticação. Alterar ou redefinir a senha invalida JWTs anteriores.
- O limite de login é configurável por IP da conexão. Por padrão, cinco recusas em cinco minutos iniciam um bloqueio de cinco minutos. Durante o bloqueio, o login retorna `429` com `Retry-After`. As cotas ficam em memória por instância, reiniciam com o processo e são compartilhadas por clientes atrás do mesmo NAT ou proxy.
- O servidor calcula preços e totais da compra. A conta precisa ter aluno ativo para comprar. O histórico e os favoritos são filtrados pelo titular autenticado.
- A recuperação responde `202` de forma genérica e processa o envio em segundo plano. O código tem validade limitada e uso único. O banco guarda somente o hash do código.
- Os erros tratados pela camada REST usam Problem Details (RFC 9457). O identificador de ocorrência evita repetir o caminho da requisição. O diagnóstico preserva contexto técnico e omite credenciais, tokens, códigos, dados pessoais e mensagens brutas de exceção.

## Endpoints principais

### Acesso público e operações de cliente

| Método | Caminho | Finalidade | Acesso |
| --- | --- | --- | --- |
| POST | `/auth/login` | Emitir JWT | Público |
| GET | `/auth/me` | Consultar a identidade autenticada | ADMIN ou CLIENTE |
| GET | `/catalogo` | Listar ou filtrar ofertas | Público |
| GET | `/catalogo/{id}` | Consultar detalhes da oferta | Público |
| POST | `/usuarios/cadastro-simples` | Criar conta sem vínculo com aluno | Público |
| POST | `/usuarios/cadastro-completo` | Criar conta com vínculo com aluno | Público |
| PATCH | `/usuarios/me/completar-cadastro` | Vincular aluno à própria conta | CLIENTE |
| GET | `/usuarios/me` | Consultar dados da própria conta | CLIENTE |
| PATCH | `/usuarios/me` | Editar nome, e-mail ou telefone conforme o cadastro | CLIENTE |
| PATCH | `/usuarios/me/senha` | Alterar senha autenticada | CLIENTE |
| POST | `/usuarios/recuperar-senha` | Solicitar instruções de recuperação | Público |
| POST | `/usuarios/redefinir-senha` | Redefinir senha usando o código recebido | Público |
| GET | `/usuarios/me/lista-desejos` | Listar favoritos da própria conta | CLIENTE |
| POST | `/usuarios/me/lista-desejos/{idOferta}` | Adicionar oferta à lista | CLIENTE |
| DELETE | `/usuarios/me/lista-desejos/{idOferta}` | Remover oferta da lista | CLIENTE |
| POST | `/usuarios/me/pedidos` | Registrar compra em `AGUARDANDO_PAGAMENTO` | CLIENTE com aluno ativo |
| GET | `/usuarios/me/pedidos` | Listar compras do titular | CLIENTE |
| GET | `/usuarios/me/pedidos/{id}` | Consultar compra do titular | CLIENTE |

### Administração

Todas as operações abaixo exigem `ADMIN`. Nos nove módulos de CRUD, `GET` e `POST` no caminho base listam e cadastram. No caminho base seguido de `/{id}`, use `GET`, `PUT` e `DELETE` para consultar, atualizar e excluir, conforme as regras do módulo.

| Módulo | Caminho base | Consultas e operações adicionais |
| --- | --- | --- |
| Alunos | `/alunos` | `GET /busca`, `/cpf/{cpf}`, `/email/{email}`, `/ativos` |
| Instrutores | `/instrutores` | `GET /busca`, `/cpf/{cpf}`, `/categoria/{idCategoria}`, `/ativos` |
| Veículos | `/veiculos` | `GET /placa/{placa}`, `/categoria/{idCategoria}`, `/autoescola/{idAutoescola}`, `/ativos` |
| Autoescolas | `/autoescolas` | `GET /busca`, `/cnpj/{cnpj}` |
| Categorias de habilitação | `/categorias-habilitacao` | `GET /busca` |
| Aulas práticas | `/aulas-praticas` | `GET /busca`, `/categoria/{idCategoria}`, `/faixa-preco` |
| Aulas teóricas | `/aulas-teoricas` | `GET /busca`, `/faixa-preco` |
| Pacotes de aulas | `/pacotes-aulas` | `GET /busca`, `/faixa-preco` |
| Agendamentos | `/agendamentos-aulas` | `GET /aluno/{idAluno}`, `/instrutor/{idInstrutor}`, `/veiculo/{idVeiculo}`, `/data/{data}`, `/status/{status}`. Use `PATCH /{id}/status?status=...` para alterar o status. |

Os caminhos da última coluna são relativos ao caminho base do módulo.

| Método | Caminho | Finalidade | Acesso |
| --- | --- | --- | --- |
| GET, POST | `/pedidos` | Listar ou cadastrar pedidos administrativos | ADMIN |
| GET | `/pedidos/{id}`, `/pedidos/aluno/{alunoId}`, `/pedidos/status/{status}` | Consultar por ID, aluno ou status | ADMIN |
| PATCH | `/pedidos/{id}/status` | Alterar status pelo corpo JSON ou pela query `status` | ADMIN |
| DELETE | `/pedidos/{id}` | Excluir pedido criado administrativamente | ADMIN |

## Testes automatizados

A execução confirmada em **10/12/2026** registrou **274 testes aprovados**, com zero falhas, erros ou testes ignorados e resultado `BUILD SUCCESS`. A suíte cobre endpoints, autorização, recuperação de senha, compras, integridade e concorrência com PostgreSQL.

## Escopo e limitações

A entrega é um backend REST. A compra registra o pedido e seu status. O processamento financeiro por um provedor de pagamento e uma interface de loja estão fora do escopo. A busca de endereços de clientes foi dispensada na atividade. A autenticação usa SmallRye JWT, e Keycloak permanece como possibilidade futura.

O limite de login e a fila de recuperação operam em memória. Em múltiplas instâncias, as cotas de login são independentes e a fila não persiste após reinícios. Para detalhes de autenticação, segurança, compra e recuperação, consulte [AUTENTICACAO.md](AUTENTICACAO.md).
