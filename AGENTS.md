# Educar E-commerce

## Contexto acadêmico e objetivo

O Educar E-commerce é o projeto acadêmico de Web Service REST desenvolvido ao longo do semestre no contexto da Unitins. O sistema aplica o e-commerce ao domínio de autoescola, com cadastro e gestão de alunos, autoescolas, instrutores, veículos, categorias de habilitação, ofertas de aula, agendamentos e pedidos. A evolução do sistema deve atender ao checklist do professor em `ENTREGA-FINAL-EDUCAR.txt`.

Use o projeto do professor exclusivamente como referência técnica. Melhorias tecnicamente justificadas são permitidas, preservando a arquitetura e as funcionalidades existentes.

## Requisitos do professor

1. Implementar cinco CRUDs.
2. Buscar produtos para o e-commerce com um novo DTO.
3. Buscar produto por ID com um novo DTO.
4. Disponibilizar lista de desejos com JWT.
5. Disponibilizar login de administrador e cliente.
6. Busca de endereços por cliente com JWT dispensada pelo professor. Endereços de clientes estão fora do escopo.
7. Permitir compra de produtos com JWT.
8. Disponibilizar histórico de compras com JWT.
9. Permitir edição de dados do usuário com JWT.
10. Permitir alteração de senha com JWT.
11. Permitir recuperação de senha (“esqueci minha senha”).
12. Disponibilizar cadastro de usuário do e-commerce nas modalidades simples e completa.
13. Implementar logs na camada Resource, com níveis adequados e sem registrar dados sensíveis.

Keycloak é opcional. A implementação de autenticação e autorização com Keycloak vale 0,5 ponto extra. Trate escolhas de arquitetura ainda pendentes como propostas sujeitas a aprovação.

## Tecnologias e versões

- Java 25 como alvo de compilação no `pom.xml`. Java e `javac` 25.0.2 foram verificados no ambiente da Etapa 02.
- Quarkus 3.39.5, conforme o BOM e o plugin Maven. O projeto usa Quarkus REST, Jackson, CDI/ArC, Hibernate ORM com Panache, JDBC PostgreSQL, Hibernate Validator para Jakarta Validation e SmallRye OpenAPI.
- Maven Wrapper 3.3.4, com distribuição Maven 3.9.16 configurada. Maven Compiler Plugin 3.15.0 e Surefire e Failsafe 3.5.6.
- PostgreSQL como SGBD configurado. A suíte da auditoria usou PostgreSQL 18.6 descartável. Os testes usam JUnit via Quarkus e REST Assured, com versões gerenciadas pelo BOM.

## Arquitetura e convenções

Preserve a organização existente em `src/main/java/br/unitins` e mantenha as responsabilidades de cada camada.

- `resource` define os endpoints, valida as entradas com `@Valid` e produz as respostas HTTP.
- `dto` define os contratos de entrada e saída. Use DTOs nos endpoints e anotações de Jakarta Validation para restrições de entrada.
- `service` concentra as regras de negócio, a coordenação da persistência e os limites transacionais das operações de escrita.
- `repository` concentra as consultas e o acesso a dados via Panache.
- `model` concentra as entidades, os mapeamentos Jakarta Persistence e os tipos de domínio.
- `problem` e `problem.mapper` padronizam os erros HTTP com `ProblemDetails` e `application/problem+json`. Reutilize os mapeadores e `RegraNegocioException` conforme o tipo de erro.

Preserve a nomenclatura de autoescola e use os nomes já adotados no código. A linguagem comercial do checklist descreve os requisitos da API. Na implementação, preserve a hierarquia JPA `JOINED` de `OfertaAula`, classe abstrata com os subtipos `AulaTeorica`, `AulaPratica` e `PacoteAulas`.

Preserve os relacionamentos existentes, incluindo os vínculos entre `Pedido`, `Aluno` e `ItemPedido`, entre `PacoteAulas` e `ItemPacoteAula` e as referências dos itens a `OfertaAula`. Preserve também os vínculos de `AgendamentoAula` com aluno, instrutor, veículo e aula, de `Veiculo` com autoescola, categoria e documento, de `Instrutor` com autoescola e categorias e de `AulaPratica` com a categoria de habilitação. Mantenha cardinalidades, obrigatoriedade, lados proprietários, cascatas e remoção de órfãos conforme os mapeamentos existentes.

Use `BigDecimal` para preços, subtotais, totais e demais valores monetários, inclusive em DTOs e cálculos. Preserve a precisão e a escala definidas pelos contratos e mapeamentos.

## Testes, segurança e escopo

SmallRye JWT valida tokens RS256 e BCrypt (custo 12) protege senhas. A entidade `Usuario` representa a identidade de segurança e pode ter um vínculo 1:1 opcional e sem cascata com `Aluno`. Os perfis de autorização são `ADMIN` e `CLIENTE`. O catálogo e o login são públicos. Os recursos administrativos exigem `ADMIN`. A conta e o perfil são revalidados no banco a cada autenticação JWT.

- `GET /usuarios/me` e `PATCH /usuarios/me` exigem `CLIENTE` e identificam a conta pelo ID no subject do JWT. A troca de e-mail atualiza a credencial de login. JWTs já emitidos continuam vinculados ao mesmo ID e seguem a validade e as revalidações vigentes.
- O PATCH aceita nome, e-mail e telefone, este último para contas vinculadas a um aluno. Campos omitidos conservam o valor. Corpo vazio, campos explicitamente nulos e atributos desconhecidos geram HTTP 400. A troca efetiva de e-mail exige `senhaAtual`.
- Em escritas sobre uma conta vinculada, bloqueie primeiro `Usuario` e depois acesse `Aluno`. Nome e e-mail são sincronizados na mesma transação. O CRUD administrativo sincroniza o nome e exige o e-mail vigente da conta em atualizações de alunos vinculados.
- `PATCH /usuarios/me/senha` exige `CLIENTE`, valida a senha atual e atualiza o hash BCrypt e a versão de autenticação na mesma transação, sob bloqueio de `Usuario`. Nome e e-mail podem mudar sem incrementar a versão.
- O JWT mantém o ID no subject e inclui a versão na claim obrigatória `auth_version`. A autenticação compara a claim com o valor do banco. Tokens de versão anterior ou emitidos antes da introdução da claim exigem novo login. O login lê o hash e a versão da mesma linha antes de validar a senha.
- A coluna `usuario.versao_autenticacao` é `bigint NOT NULL DEFAULT 0`. A atualização de esquema do Hibernate inicializa as contas preexistentes com zero.
- A recuperação pública retorna `202` com mensagem genérica. O processamento usa fila em memória com capacidade limitada e só emite para `CLIENTE` ativo, com intervalo mínimo de 60 segundos por conta.
- A recuperação usa 256 bits aleatórios e guarda apenas o SHA-256 do código em `recuperacao_senha`, com um registro por conta e validade padrão de 15 minutos. Emissão, redefinição e revogação bloqueiam primeiro `Usuario`. A redefinição consome o código e incrementa a versão JWT na mesma transação. Troca autenticada de senha ou de e-mail revoga códigos pendentes.
- O Quarkus Mailer envia o código após a confirmação da transação, somente ao endereço da conta. Os testes usam uma caixa simulada. Registre falhas operacionais sem incluir destinatários, códigos, hashes ou conteúdo do e-mail.
- A lista de desejos pertence a `Usuario` e aceita as três modalidades de oferta do catálogo para contas `CLIENTE`, inclusive com cadastro simples. Projete os dados vigentes da oferta no DTO de resumo em uma consulta, com ordenação decrescente pela criação do favorito e pelo seu ID.
- Serialize adições e remoções pelo bloqueio de `Usuario`. O banco garante unicidade por usuário e oferta e remove apenas as associações de favoritos quando a oferta ou a conta é efetivamente excluída. As restrições dos CRUDs administrativos continuam aplicáveis.
- `POST /usuarios/me/pedidos` exige `CLIENTE` com aluno ativo. A transação bloqueia `Usuario`, lê `Aluno` sob bloqueio compartilhado e bloqueia as linhas de `OfertaAula` para leitura em ordem crescente de ID. O bloqueio compartilhado permite compras concorrentes preservando os preços da operação. As exclusões administrativas de ofertas bloqueiam a mesma linha para escrita antes das verificações.
- A compra aceita até 50 ofertas distintas e até 1.000 unidades por oferta. O preço vigente do catálogo, inclusive o preço cadastrado do pacote, é aplicado pelo servidor. O item preserva o nome e o preço unitário praticados. O subtotal e o total são persistidos com a precisão monetária vigente, e novos pedidos começam em `AGUARDANDO_PAGAMENTO`.
- `GET /usuarios/me/pedidos` e `GET /usuarios/me/pedidos/{id}` exigem `CLIENTE` e filtram pelo aluno vinculado ao titular. A listagem inclui todos os status e ordena por data e ID decrescentes. O cadastro simples recebe lista vazia e o aluno inativo conserva acesso ao histórico. Pedido inexistente ou de outro aluno retorna `404`.
- Os pedidos feitos pelo cliente são identificados por `pedido.compra_cliente` (`boolean NOT NULL DEFAULT false`). A exclusão física deles retorna `409`; o cancelamento administrativo preserva a entrada no histórico. Pedidos cadastrados pelo administrador conservam o contrato de exclusão. A exclusão de oferta referenciada por pedido retorna `409`, preservando o pedido, a oferta e seus favoritos.

- Escritas sobre agendamento existente bloqueiam primeiro a linha de `AgendamentoAula`, antes de ler o status e os vínculos vigentes. Na criação, atualização completa e reativação de cancelados, obtenha bloqueios pessimistas de escrita nesta ordem: `Aluno`, `Instrutor`, `Veiculo`. Em trocas de recursos, bloqueie os IDs anterior e novo em ordem crescente dentro de cada tipo, uma vez por linha.
- Valide situação, categorias e conflitos após obter os bloqueios correspondentes e persista na mesma transação, mantendo os bloqueios até seu término. O protocolo usa o isolamento `READ COMMITTED` do PostgreSQL e serializa operações que compartilham um recurso, inclusive quando seus horários são distintos. Alterações e exclusões administrativas de aluno, instrutor e veículo usam os mesmos bloqueios de linha. As consultas de conflito e de vínculos não bloqueiam as demais linhas de agendamento. A ordem `Usuario` → `Aluno` continua valendo nas operações de conta.
- A suíte completa registrou 259 testes aprovados em 08/12/2026 após a correção de concorrência, com perfil `test` e PostgreSQL descartável. Os testes concorrentes exercitam transações reais e verificam a espera em `pg_locks` e o estado persistido após a conclusão.
- Em 10/12/2026, a suíte registrou 263 testes aprovados após os logs nos 15 Resources e 274 após a auditoria corretiva, com zero falhas, erros ou testes ignorados.
- A limitação de login usa o IP da conexão direta. Por padrão, cinco recusas em cinco minutos iniciam um bloqueio de cinco minutos. Durante o bloqueio, o login retorna `429` com `Retry-After`. A cota é local a cada instância e os cabeçalhos de encaminhamento ficam desabilitados.
- A camada de erros fornece Problem Details com uma URN de ocorrência. Os logs de diagnóstico preservam tipo, origem e códigos técnicos disponíveis, com filtragem de mensagens de infraestrutura e sem dados pessoais ou credenciais.

- Preserve as funcionalidades e os testes existentes. Crie testes para toda nova funcionalidade. As execuções confirmadas registraram 137 testes aprovados em 02/12/2026, 190 em 03/12/2026 às 23:08, 202 às 23:30 e 213 às 23:56. O usuário também confirmou 225 testes aprovados após a lista de desejos. Em 08/12/2026, a suíte completa registrou 235 testes aprovados após a implementação de compra e histórico, com o perfil `test` e um cluster PostgreSQL descartável. Todas tiveram 0 falhas, 0 erros e 0 testes ignorados.
- O banco local padrão é `autoescola`, com geração de esquema `update`. O perfil `%test` usa `autoescola_test` com `drop-and-create`. Antes de executar a suíte, confirme o perfil e o destino efetivo da conexão, incluindo sobrescritas de configuração, e use um banco de testes isolado e descartável. A proteção de `TestCleanup` cobre a limpeza de agendamentos e atua depois da inicialização do Hibernate.
- É proibido armazenar senhas em texto puro. Use hash apropriado para senhas e mantenha credenciais de infraestrutura fora do código versionado. É proibido expor credenciais, tokens e outros dados sensíveis em respostas, logs, código, documentação ou relatórios.
- Restrinja as alterações ao escopo autorizado e preserve as alterações locais existentes. É proibido realizar commits ou pushes sem autorização explícita.
- Após cada implementação, apresente um relatório com o escopo entregue, os arquivos alterados, as verificações e seus resultados, os impedimentos ou verificações pendentes e as decisões tomadas. Aguarde autorização antes de avançar para outra etapa.
