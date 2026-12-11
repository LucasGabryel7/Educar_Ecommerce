package br.unitins.resource;

import static br.unitins.util.UsuariosDeTeste.SENHA;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import br.unitins.dto.AulaPraticaDTO;
import br.unitins.dto.AulaTeoricaDTO;
import br.unitins.dto.CategoriaHabilitacaoDTO;
import br.unitins.dto.ItemPacoteAulaDTO;
import br.unitins.dto.ItemPedidoDTO;
import br.unitins.dto.PacoteAulasDTO;
import br.unitins.dto.PedidoDTO;
import br.unitins.model.ItemListaDesejos;
import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.repository.ItemListaDesejosRepository;
import br.unitins.repository.OfertaAulaRepository;
import br.unitins.repository.UsuarioRepository;
import br.unitins.service.AulaPraticaService;
import br.unitins.service.AulaTeoricaService;
import br.unitins.service.CategoriaHabilitacaoService;
import br.unitins.service.PacoteAulasService;
import br.unitins.service.PedidoService;
import br.unitins.util.UsuariosDeTeste;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

@QuarkusTest
class ListaDesejosResourceTest {
    private static final String ROTA = "/usuarios/me/lista-desejos";
    private static final String ROTA_OFERTA = ROTA + "/{idOferta}";
    private static final BigDecimal PRECO = new BigDecimal("80.25");

    @Inject
    UsuariosDeTeste contas;
    @Inject
    UsuarioRepository usuarios;
    @Inject
    OfertaAulaRepository ofertas;
    @Inject
    ItemListaDesejosRepository itens;
    @Inject
    AulaTeoricaService teoricas;
    @Inject
    AulaPraticaService praticas;
    @Inject
    CategoriaHabilitacaoService categorias;
    @Inject
    PacoteAulasService pacotes;
    @Inject
    PedidoService pedidos;
    @Inject
    EntityManager entityManager;

    private final Deque<Runnable> limpezas = new ArrayDeque<>();

    @AfterEach
    void limpar() {
        for (Runnable limpeza : limpezas) {
            limpeza.run();
        }
    }

    @Test
    void listaVaziaParaClienteComCadastroSimples() {
        String token = token(criarConta(PerfilUsuario.CLIENTE, false));
        listar(token).then().statusCode(200).body("$", empty());
    }

    @Test
    void clienteComCadastroCompletoFavoritaAsTresModalidadesERecebeOsResumosOrdenados() {
        Usuario cliente = criarConta(PerfilUsuario.CLIENTE, true);
        String token = token(cliente);
        Long teorica = criarTeorica();
        Long pratica = criarPratica();
        Long pacote = criarPacote(teorica);

        adicionar(token, teorica).then().statusCode(201).body("tipo", equalTo("AULA_TEORICA"));
        adicionar(token, pratica).then().statusCode(201).body("tipo", equalTo("AULA_PRATICA"));
        adicionar(token, pacote).then().statusCode(201).body("tipo", equalTo("PACOTE_AULAS"));
        verificarListaCompleta(token, teorica, pratica, pacote);

        QuarkusTransaction.requiringNew().run(() -> itens.update(
                "dataCriacao = ?1 where usuario.id = ?2", LocalDateTime.of(2026, 1, 1, 12, 0), cliente.getId()));
        verificarListaCompleta(token, teorica, pratica, pacote);
    }

    @Test
    void rejeitaOfertaInexistenteEFavoritoDuplicadoComProblemDetails() {
        Usuario cliente = criarConta(PerfilUsuario.CLIENTE, false);
        String token = token(cliente);
        Long oferta = criarTeorica();

        adicionar(token, Long.MAX_VALUE).then().statusCode(404).contentType("application/problem+json");
        adicionar(token, oferta).then().statusCode(201);
        adicionar(token, oferta).then().statusCode(409).contentType("application/problem+json");
        listar(token).then().statusCode(200).body("id", contains(oferta.intValue()));

        ConstraintViolationException erro = assertThrows(ConstraintViolationException.class,
                () -> QuarkusTransaction.requiringNew().run(() -> itens.persistAndFlush(
                        new ItemListaDesejos(usuarios.findById(cliente.getId()), ofertas.findById(oferta)))));
        assertEquals("23505", erro.getSQLState());
    }

    @Test
    void removeSomenteFavoritoDoTitularEAceitaRemocaoRepetida() {
        Usuario primeiro = criarConta(PerfilUsuario.CLIENTE, false);
        Usuario segundo = criarConta(PerfilUsuario.CLIENTE, false);
        String tokenPrimeiro = token(primeiro);
        String tokenSegundo = token(segundo);
        Long ofertaComum = criarTeorica();
        Long exclusivaDoSegundo = criarTeorica();
        adicionar(tokenPrimeiro, ofertaComum).then().statusCode(201);
        adicionar(tokenSegundo, ofertaComum).then().statusCode(201);
        adicionar(tokenSegundo, exclusivaDoSegundo).then().statusCode(201);
        listar(tokenPrimeiro).then().statusCode(200).body("id", contains(ofertaComum.intValue()));

        given().auth().oauth2(tokenPrimeiro).queryParam("idUsuario", segundo.getId())
                .delete(ROTA_OFERTA, ofertaComum).then().statusCode(204);
        remover(tokenPrimeiro, ofertaComum).then().statusCode(204);
        remover(tokenPrimeiro, exclusivaDoSegundo).then().statusCode(204);
        listar(tokenPrimeiro).then().statusCode(200).body("$", empty());
        listar(tokenSegundo).then().statusCode(200)
                .body("id", contains(exclusivaDoSegundo.intValue(), ofertaComum.intValue()));
        given().get("/catalogo/{id}", ofertaComum).then().statusCode(200);
    }

    @Test
    void exigeJwtEPerfilClienteEmTodasAsRotas() {
        assertAcessoRecusado(null, 401);
        assertAcessoRecusado(token(criarConta(PerfilUsuario.ADMIN, false)), 403);
    }

    @Test
    void rejeitaJwtRevogadoPelaTrocaDeSenhaEmTodasAsRotas() {
        String token = token(criarConta(PerfilUsuario.CLIENTE, false));
        String novaSenha = "nova senha fictícia";
        given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("senhaAtual", SENHA, "novaSenha", novaSenha, "confirmacaoNovaSenha", novaSenha))
                .patch("/usuarios/me/senha").then().statusCode(204);

        assertAcessoRecusado(token, 401);
    }

    @Test
    void mostraPrecoNomeEDescricaoAtuaisDepoisDeAlteracaoAdministrativa() {
        String cliente = token(criarConta(PerfilUsuario.CLIENTE, false));
        String admin = token(criarConta(PerfilUsuario.ADMIN, false));
        Long oferta = criarTeorica();
        adicionar(cliente, oferta).then().statusCode(201);
        BigDecimal precoVigente = new BigDecimal("142.75");

        given().auth().oauth2(admin).contentType(ContentType.JSON)
                .body(new AulaTeoricaDTO("Nome atualizado", "Descrição nova", precoVigente, 8))
                .put("/aulas-teoricas/{id}", oferta).then().statusCode(200);

        Response lista = listar(cliente);
        lista.then().statusCode(200).body("id", contains(oferta.intValue()))
                .body("[0].nome", equalTo("Nome atualizado"), "[0].descricao", equalTo("Descrição nova"));
        assertEquals(precoVigente, new BigDecimal(lista.jsonPath().getString("[0].preco")));
    }

    @Test
    void exclusaoAdministrativaRemoveFavoritosDeTodosEPreservaAulasDoPacote() {
        String primeiro = token(criarConta(PerfilUsuario.CLIENTE, false));
        String segundo = token(criarConta(PerfilUsuario.CLIENTE, false));
        String admin = token(criarConta(PerfilUsuario.ADMIN, false));
        Long teorica = criarTeorica();
        Long pacote = criarPacote(teorica);
        adicionar(primeiro, pacote).then().statusCode(201);
        adicionar(segundo, pacote).then().statusCode(201);
        adicionar(primeiro, teorica).then().statusCode(201);

        given().auth().oauth2(admin).delete("/pacotes-aulas/{id}", pacote).then().statusCode(204);
        given().get("/catalogo/{id}", pacote).then().statusCode(404);
        assertEquals(0L, itens.count("ofertaAula.id", pacote));
        given().get("/catalogo/{id}", teorica).then().statusCode(200);
        listar(primeiro).then().statusCode(200).body("id", contains(teorica.intValue()));
        listar(segundo).then().statusCode(200).body("$", empty());

        given().auth().oauth2(admin).delete("/aulas-teoricas/{id}", teorica).then().statusCode(204);
        listar(primeiro).then().statusCode(200).body("$", empty());
    }

    @Test
    void preservaBloqueioAdministrativoParaAulaQueFazParteDePacote() {
        String cliente = token(criarConta(PerfilUsuario.CLIENTE, false));
        String admin = token(criarConta(PerfilUsuario.ADMIN, false));
        Long teorica = criarTeorica();
        criarPacote(teorica);
        adicionar(cliente, teorica).then().statusCode(201);

        given().auth().oauth2(admin).delete("/aulas-teoricas/{id}", teorica).then().statusCode(400)
                .contentType("application/problem+json").body("detail", containsString("pacote"));
        listar(cliente).then().statusCode(200).body("id", contains(teorica.intValue()));
    }

    @Test
    void preservaOfertaEFavoritoQuandoPedidoImpedeExclusao() {
        Usuario cliente = criarConta(PerfilUsuario.CLIENTE, true);
        String token = token(cliente);
        String admin = token(criarConta(PerfilUsuario.ADMIN, false));
        Long oferta = criarTeorica();
        Long pedido = pedidos.cadastrar(new PedidoDTO(cliente.getAluno().getId(),
                List.of(new ItemPedidoDTO(oferta, 1)))).id();
        limpezas.addFirst(() -> pedidos.excluir(pedido));
        adicionar(token, oferta).then().statusCode(201);

        given().auth().oauth2(admin).delete("/aulas-teoricas/{id}", oferta).then().statusCode(409)
                .contentType("application/problem+json").body("detail", containsString("pedidos"));
        given().get("/catalogo/{id}", oferta).then().statusCode(200);
        given().auth().oauth2(admin).get("/pedidos/{id}", pedido).then().statusCode(200)
                .body("itens.idOferta", contains(oferta.intValue()));
        listar(token).then().statusCode(200).body("id", contains(oferta.intValue()));
    }

    @Test
    void adicoesConcorrentesCriamSomenteUmaAssociacao() throws Exception {
        Usuario cliente = criarConta(PerfilUsuario.CLIENTE, false);
        String token = token(cliente);
        Long oferta = criarTeorica();

        List<CompletableFuture<Response>> requisicoes = QuarkusTransaction.requiringNew().call(() -> {
            usuarios.findByIdOptional(cliente.getId(), LockModeType.PESSIMISTIC_WRITE).orElseThrow();
            var pendentes = List.of(CompletableFuture.supplyAsync(() -> adicionar(token, oferta)),
                    CompletableFuture.supplyAsync(() -> adicionar(token, oferta)));
            aguardarBloqueio(pendentes);
            return pendentes;
        });

        Response primeira = requisicoes.get(0).get(15, TimeUnit.SECONDS);
        Response segunda = requisicoes.get(1).get(15, TimeUnit.SECONDS);
        assertEquals(List.of(201, 409), List.of(primeira.statusCode(), segunda.statusCode()).stream().sorted().toList());
        (primeira.statusCode() == 409 ? primeira : segunda).then().contentType("application/problem+json");
        assertEquals(1L, itens.count("usuario.id = ?1 and ofertaAula.id = ?2", cliente.getId(), oferta));
    }

    @Test
    void exclusaoDaOfertaDuranteAdicaoRetorna404SemCriarOrfao() throws Exception {
        String token = token(criarConta(PerfilUsuario.CLIENTE, false));
        Long oferta = criarTeorica();

        CompletableFuture<Response> requisicao = QuarkusTransaction.requiringNew().call(() -> {
            entityManager.createNativeQuery("select id from oferta_aula where id = :id for update")
                    .setParameter("id", oferta).getSingleResult();
            var pendente = CompletableFuture.supplyAsync(() -> adicionar(token, oferta));
            aguardarBloqueio(List.of(pendente));
            teoricas.excluir(oferta);
            return pendente;
        });
        requisicao.get(15, TimeUnit.SECONDS).then().statusCode(404).contentType("application/problem+json");
        assertEquals(0L, itens.count("ofertaAula.id", oferta));
        listar(token).then().statusCode(200).body("$", empty());
    }

    private void verificarListaCompleta(String token, Long teorica, Long pratica, Long pacote) {
        Response resposta = listar(token);
        resposta.then().statusCode(200).body("id", contains(pacote.intValue(), pratica.intValue(), teorica.intValue()))
                .body("tipo", contains("PACOTE_AULAS", "AULA_PRATICA", "AULA_TEORICA"));
        for (Map<String, Object> resumo : resposta.jsonPath().<Map<String, Object>>getList("$")) {
            assertEquals(Set.of("id", "nome", "descricao", "preco", "tipo"), resumo.keySet());
        }
    }

    private void aguardarBloqueio(List<CompletableFuture<Response>> requisicoes) throws InterruptedException {
        long prazo = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (requisicoes.stream().noneMatch(CompletableFuture::isDone) && System.nanoTime() < prazo) {
            Number bloqueadas = (Number) entityManager.createNativeQuery("""
                    with recursive bloqueados(pid) as (
                        select pid from pg_locks
                        where not granted and pg_backend_pid() = any(pg_blocking_pids(pid))
                        union
                        select espera.pid from pg_locks espera
                        join bloqueados anterior on anterior.pid = any(pg_blocking_pids(espera.pid))
                        where not espera.granted
                    )
                    select count(*) from bloqueados
                    """).getSingleResult();
            if (bloqueadas.intValue() == requisicoes.size()) {
                return;
            }
            Thread.sleep(25);
        }
        throw new AssertionError("As requisições não aguardaram a transação concorrente.");
    }

    private Usuario criarConta(PerfilUsuario perfil, boolean cadastroCompleto) {
        Usuario usuario = contas.criar(perfil, true, cadastroCompleto);
        limpezas.addFirst(() -> contas.excluir(usuario.getId()));
        return usuario;
    }

    private Long criarTeorica() {
        Long id = teoricas.cadastrar(new AulaTeoricaDTO("Teórica favorita", "Regras de trânsito", PRECO, 8)).id();
        limpezas.addFirst(() -> {
            if (ofertas.findByIdOptional(id).isPresent()) {
                teoricas.excluir(id);
            }
        });
        return id;
    }

    private Long criarPratica() {
        Long categoria = categorias.cadastrar(new CategoriaHabilitacaoDTO("LDX", "Categoria da lista de desejos")).id();
        limpezas.addFirst(() -> categorias.excluir(categoria));
        Long id = praticas.cadastrar(new AulaPraticaDTO("Prática favorita", "Direção defensiva", PRECO, categoria)).id();
        limpezas.addFirst(() -> praticas.excluir(id));
        return id;
    }

    private Long criarPacote(Long idAula) {
        Long id = pacotes.cadastrar(new PacoteAulasDTO(
                "Pacote favorito", "Aulas de trânsito", PRECO, List.of(new ItemPacoteAulaDTO(idAula, 2)))).id();
        limpezas.addFirst(() -> {
            if (ofertas.findByIdOptional(id).isPresent()) {
                pacotes.excluir(id);
            }
        });
        return id;
    }

    private String token(Usuario usuario) {
        return given().contentType(ContentType.JSON).body(Map.of("email", usuario.getEmail(), "senha", SENHA))
                .post("/auth/login").then().statusCode(200).extract().path("token");
    }

    private void assertAcessoRecusado(String token, int status) {
        var requisicao = given();
        if (token != null) {
            requisicao.auth().oauth2(token);
        }
        requisicao.get(ROTA).then().statusCode(status);
        String rotaOfertaInexistente = ROTA + "/" + Long.MAX_VALUE;
        requisicao.post(rotaOfertaInexistente).then().statusCode(status);
        requisicao.delete(rotaOfertaInexistente).then().statusCode(status);
    }

    private Response adicionar(String token, Long idOferta) {
        return given().auth().oauth2(token).post(ROTA_OFERTA, idOferta);
    }

    private Response listar(String token) {
        return given().auth().oauth2(token).get(ROTA);
    }

    private Response remover(String token, Long idOferta) {
        return given().auth().oauth2(token).delete(ROTA_OFERTA, idOferta);
    }
}
