# Educar E-commerce

## Contexto acadêmico e objetivo

O Educar E-commerce é o projeto acadêmico de Web Service REST desenvolvido ao longo do semestre no contexto da Unitins. O sistema aplica o e-commerce ao domínio de autoescola, com cadastro e gestão de alunos, autoescolas, instrutores, veículos, categorias de habilitação, ofertas de aula, agendamentos e pedidos. A evolução do sistema deve atender ao checklist do professor em `ENTREGA-FINAL-EDUCAR.txt`.

## Requisitos do professor

1. Implementar cinco CRUDs.
2. Buscar produtos para o e-commerce com um novo DTO.
3. Buscar produto por ID com um novo DTO.
4. Disponibilizar lista de desejos com JWT.
5. Disponibilizar login de administrador e cliente.
6. Buscar endereços por cliente com JWT.
7. Permitir compra de produtos com JWT.
8. Disponibilizar histórico de compras com JWT.
9. Permitir edição de dados do usuário com JWT.
10. Permitir alteração de senha com JWT.
11. Permitir recuperação de senha (“esqueci minha senha”).
12. Disponibilizar cadastro de usuário do e-commerce nas modalidades simples e completa.

Keycloak é opcional. A implementação de autenticação e autorização com Keycloak vale 0,5 ponto extra. Trate escolhas de arquitetura ainda pendentes como propostas sujeitas a aprovação.

## Tecnologias e versões

- Java 25 como alvo de compilação no `pom.xml`. Java e `javac` 25.0.2 foram verificados no ambiente da Etapa 02.
- Quarkus 3.39.5, conforme o BOM e o plugin Maven. O projeto usa Quarkus REST, Jackson, CDI/ArC, Hibernate ORM com Panache, JDBC PostgreSQL, Hibernate Validator para Jakarta Validation e SmallRye OpenAPI.
- Maven Wrapper 3.3.4, com distribuição Maven 3.9.16 configurada. Maven Compiler Plugin 3.15.0 e Surefire e Failsafe 3.5.6.
- PostgreSQL como SGBD configurado. A versão do servidor não foi verificada. Os testes usam JUnit via Quarkus e REST Assured, com versões gerenciadas pelo BOM.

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

- Preserve os testes existentes e crie testes para toda nova funcionalidade. Os 105 testes aprovados constituem um resultado histórico, ainda não reproduzido nesta auditoria.
- O banco local padrão é `autoescola`, com geração de esquema `update`. O perfil `%test` usa `autoescola_test` com `drop-and-create`. Antes de executar a suíte, confirme o perfil e o destino efetivo da conexão, incluindo sobrescritas de configuração, e use um banco de testes isolado e descartável. A proteção de `TestCleanup` cobre a limpeza de agendamentos e atua depois da inicialização do Hibernate.
- É proibido armazenar senhas em texto puro. Use hash apropriado para senhas e mantenha credenciais de infraestrutura fora do código versionado. É proibido expor credenciais, tokens e outros dados sensíveis em respostas, logs, código, documentação ou relatórios.
- Restrinja as alterações ao escopo autorizado e preserve as alterações locais existentes. É proibido realizar commits ou pushes sem autorização explícita.
- Após cada implementação, apresente um relatório com o escopo entregue, os arquivos alterados, as verificações e seus resultados, os impedimentos ou verificações pendentes e as decisões tomadas. Aguarde autorização antes de avançar para outra etapa.
