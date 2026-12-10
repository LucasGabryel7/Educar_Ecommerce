package br.unitins.resource;

import static br.unitins.util.UsuariosDeTeste.SENHA;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import br.unitins.dto.AlunoDTO;
import br.unitins.dto.AulaPraticaDTO;
import br.unitins.dto.AulaTeoricaDTO;
import br.unitins.dto.CategoriaHabilitacaoDTO;
import br.unitins.dto.ItemPacoteAulaDTO;
import br.unitins.dto.ItemPedidoDTO;
import br.unitins.dto.PacoteAulasDTO;
import br.unitins.dto.PedidoDTO;
import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.repository.AlunoRepository;
import br.unitins.repository.ItemPedidoRepository;
import br.unitins.repository.OfertaAulaRepository;
import br.unitins.repository.PedidoRepository;
import br.unitins.repository.UsuarioRepository;
import br.unitins.service.AlunoService;
import br.unitins.service.AulaPraticaService;
import br.unitins.service.AulaTeoricaService;
import br.unitins.service.CategoriaHabilitacaoService;
import br.unitins.service.PacoteAulasService;
import br.unitins.util.UsuariosDeTeste;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

@QuarkusTest
class PedidoClienteResourceTest {
    private static final String ROTA = "/usuarios/me/pedidos";
    private static final String AULA = "/aulas-teoricas/{id}";
    private static final String PROBLEM = "application/problem+json";
    private static final BigDecimal PRECO = new BigDecimal("50.25");

    @Inject
    UsuariosDeTeste contas;
    @Inject
    UsuarioRepository usuarios;
    @Inject
    AlunoRepository alunos;
    @Inject
    AlunoService alunoService;
    @Inject
    OfertaAulaRepository ofertas;
    @Inject
    PedidoRepository pedidos;
    @Inject
    ItemPedidoRepository itens;
    @Inject
    AulaTeoricaService teoricas;
    @Inject
    AulaPraticaService praticas;
    @Inject
    CategoriaHabilitacaoService categorias;
    @Inject
    PacoteAulasService pacotes;
    @Inject
    EntityManager em;

    private final Deque<Runnable> limpezas = new ArrayDeque<>();

    @AfterEach
    void limpar() {
        limpezas.forEach(Runnable::run);
    }

    @Test
    void compraAsTresModalidadesComValoresDoCatalogoEPreservaNomeEPrecoNoHistorico() {
        String cliente = token(clienteCompleto());
        String admin = token(conta(PerfilUsuario.ADMIN, false));
        long teorica = teorica(PRECO);
        long categoria = categorias.cadastrar(new CategoriaHabilitacaoDTO("PCX", "Categoria da compra")).id();
        limpezas.addFirst(() -> categorias.excluir(categoria));
        long pratica = praticas.cadastrar(new AulaPraticaDTO("Prática", null, new BigDecimal("75.30"), categoria)).id();
        limpezas.addFirst(() -> praticas.excluir(pratica));
        long pacote = pacotes.cadastrar(new PacoteAulasDTO("Pacote", null, new BigDecimal("85.75"),
                List.of(new ItemPacoteAulaDTO(teorica, 2)))).id();
        limpezas.addFirst(() -> pacotes.excluir(pacote));
        given().get("/catalogo/{id}", pacote).then().statusCode(200).body("preco", equalTo(85.75f));

        Response compra = comprar(cliente, Map.of("itens", List.of(
                new ItemPedidoDTO(teorica, 2), new ItemPedidoDTO(pratica, 1), new ItemPedidoDTO(pacote, 2))));
        long id = registrar(compra);
        compra.then().header("Location", endsWith(ROTA + "/" + id))
                .body("status", equalTo("AGUARDANDO_PAGAMENTO"))
                .body("$", not(hasKey("idAluno")))
                .body("itens.idOferta", contains((int) teorica, (int) pratica, (int) pacote))
                .body("itens.quantidade", contains(2, 1, 2))
                .body("itens.precoUnitario", contains(50.25f, 75.30f, 85.75f))
                .body("itens.subtotal", contains(100.50f, 75.30f, 171.50f))
                .body("valorTotal", equalTo(347.30f));

        given().auth().oauth2(admin).contentType(ContentType.JSON)
                .body(new AulaTeoricaDTO("Nome atualizado", "Outra descrição", new BigDecimal("29.99"), 8))
                .put(AULA, teorica).then().statusCode(200);
        detalhe(cliente, id).then().statusCode(200)
                .body("itens[0].nomeOferta", equalTo("Teórica da compra"))
                .body("itens[0].precoUnitario", equalTo(50.25f))
                .body("itens[0].subtotal", equalTo(100.50f))
                .body("valorTotal", equalTo(347.30f));
        listar(cliente).then().statusCode(200).body("id", contains((int) id))
                .body("[0].valorTotal", equalTo(347.30f));
        given().auth().oauth2(admin).delete(AULA, teorica).then().statusCode(409).contentType(PROBLEM);
        given().auth().oauth2(admin).delete("/aulas-praticas/{id}", pratica).then().statusCode(409).contentType(PROBLEM);
        given().auth().oauth2(admin).delete("/pacotes-aulas/{id}", pacote).then().statusCode(409).contentType(PROBLEM);
    }

    @Test
    void cadastroSimplesEAlunoInativoNaoCompramMasPodemConsultarHistorico() {
        String simples = token(conta(PerfilUsuario.CLIENTE, false));
        Usuario completo = clienteCompleto();
        String cliente = token(completo);
        long oferta = teorica(PRECO);
        listar(simples).then().statusCode(200).body("$", empty());
        listar(cliente).then().statusCode(200).body("$", empty());
        comprar(simples, corpo(oferta)).then().statusCode(409).contentType(PROBLEM)
                .body("detail", containsString("Complete o cadastro"));

        long pedido = registrar(comprar(cliente, corpo(oferta)));
        QuarkusTransaction.requiringNew().run(() -> alunos.findById(completo.getAluno().getId()).setAtivo(false));
        comprar(cliente, corpo(oferta)).then().statusCode(409).contentType(PROBLEM)
                .body("detail", containsString("inativo"));
        listar(cliente).then().statusCode(200).body("id", contains((int) pedido));
        detalhe(cliente, pedido).then().statusCode(200);
        detalhe(simples, pedido).then().statusCode(404).contentType(PROBLEM);
    }

    @Test
    void rejeitaEntradaInvalidaDuplicatasECamposControladosPeloServidor() {
        String cliente = token(clienteCompleto());
        long oferta = teorica(PRECO);
        String item = """
                {"idOferta":%d,"quantidade":1}
                """.formatted(oferta);
        String itensValidos = "\"itens\":[" + item + "]";
        for (String json : List.of("{}", "null", "{\"itens\":null}", "{\"itens\":[]}", "{\"itens\":[null]}",
                "{\"itens\":[{\"idOferta\":0,\"quantidade\":1}]}",
                "{\"itens\":[{\"idOferta\":1,\"quantidade\":0}]}",
                "{\"itens\":[{\"idOferta\":1,\"quantidade\":1001}]}",
                "{\"itens\":[{\"idOferta\":1,\"quantidade\":1.5}]}",
                "{\"itens\":[{\"idOferta\":1,\"quantidade\":2147483648}]}",
                "{\"itens\":[{\"idOferta\":1,\"quantidade\":\"1\"}]}",
                "{\"itens\":[{\"idOferta\":1,\"quantidade\":1,\"precoUnitario\":0}]}",
                "{\"itens\":[{\"idOferta\":1,\"quantidade\":1,\"subtotal\":0}]}",
                "{\"itens\":[" + String.join(",", Collections.nCopies(51, item)) + "]}",
                "{\"itens\":[" + item + "," + item + "]}",
                "{" + itensValidos + ",\"idAluno\":2}",
                "{" + itensValidos + ",\"idUsuario\":2}",
                "{" + itensValidos + ",\"valorTotal\":0}",
                "{" + itensValidos + ",\"status\":\"PAGO\"}")) {
            comprar(cliente, json).then().statusCode(400);
        }
        listar(cliente).then().statusCode(200).body("$", empty());
    }

    @Test
    void pedidoComOfertaInexistenteOuValorAcimaDoLimiteNaoGravaPedidoNemItens() {
        Usuario conta = clienteCompleto();
        String cliente = token(conta);
        long oferta = teorica(PRECO);
        long cara = teorica(new BigDecimal("99999999.99"));
        long inelegivel = teorica(PRECO);
        QuarkusTransaction.requiringNew().run(() -> ofertas.findById(inelegivel).setPreco(BigDecimal.ZERO));
        comprar(cliente, Map.of("itens", List.of(new ItemPedidoDTO(oferta, 1),
                new ItemPedidoDTO(Long.MAX_VALUE, 1)))).then().statusCode(404).contentType(PROBLEM);
        comprar(cliente, Map.of("itens", List.of(new ItemPedidoDTO(oferta, 1),
                new ItemPedidoDTO(cara, 1)))).then().statusCode(400).contentType(PROBLEM);
        comprar(cliente, corpo(inelegivel)).then().statusCode(400).contentType(PROBLEM)
                .body("detail", containsString("preço inválido"));
        listar(cliente).then().statusCode(200).body("$", empty());
        assertEquals(0, pedidos.count("aluno.id", conta.getAluno().getId()));
        assertEquals(0, itens.count("oferta.id in ?1", List.of(oferta, cara, inelegivel)));
    }

    @Test
    void historicoIsolaDoisAlunosOrdenaEmpatesEIncorporaPedidosAdministrativosECancelados() {
        Usuario titular = clienteCompleto();
        String cliente = token(titular);
        Usuario outro = conta(PerfilUsuario.CLIENTE, false);
        Long alunoOutro = alunoService.cadastrar(new AlunoDTO("Segundo comprador", "52998224725",
                "0000-0000", outro.getEmail(), true)).id();
        QuarkusTransaction.requiringNew().run(() ->
                usuarios.findById(outro.getId()).vincularAluno(alunos.findById(alunoOutro)));
        String segundo = token(outro);
        String admin = token(conta(PerfilUsuario.ADMIN, false));
        long oferta = teorica(PRECO);
        long anterior = registrar(comprar(cliente, corpo(oferta)));
        long externo = registrar(comprar(segundo, corpo(oferta)));
        long recente = registrar(comprar(cliente, corpo(oferta)));
        PedidoDTO administrativo = new PedidoDTO(titular.getAluno().getId(),
                List.of(new ItemPedidoDTO(oferta, 1), new ItemPedidoDTO(oferta, 2)));
        Response cadastroAdmin = given().auth().oauth2(admin).contentType(ContentType.JSON).body(administrativo)
                .post("/pedidos");
        long idAdmin = registrar(cadastroAdmin);
        cadastroAdmin.then().body("itens.size()", equalTo(2)).body("valorTotal", equalTo(150.75f));

        QuarkusTransaction.requiringNew().run(() -> pedidos.update("dataCriacao = ?1 where id in ?2",
                LocalDateTime.of(2026, 1, 1, 12, 0), List.of(anterior, recente, idAdmin)));
        given().auth().oauth2(admin).queryParam("status", "CANCELADO")
                .patch("/pedidos/{id}/status", recente).then().statusCode(200);
        listar(cliente).then().statusCode(200).body("id", contains((int) idAdmin, (int) recente, (int) anterior))
                .body("[1].status", equalTo("CANCELADO"));
        QuarkusTransaction.requiringNew().run(() -> pedidos.update("dataCriacao = ?1 where id = ?2",
                LocalDateTime.of(2026, 1, 2, 12, 0), anterior));
        listar(cliente).then().statusCode(200).body("id", contains((int) anterior, (int) idAdmin, (int) recente));
        listar(segundo).then().statusCode(200).body("id", contains((int) externo));
        String ausente = detalhe(cliente, Long.MAX_VALUE).then().statusCode(404).contentType(PROBLEM)
                .extract().path("detail");
        detalhe(cliente, externo).then().statusCode(404).contentType(PROBLEM).body("detail", equalTo(ausente));
        detalhe(segundo, anterior).then().statusCode(404).contentType(PROBLEM).body("detail", equalTo(ausente));

        given().auth().oauth2(admin).delete("/pedidos/{id}", recente).then().statusCode(409).contentType(PROBLEM);
        detalhe(cliente, recente).then().statusCode(200).body("status", equalTo("CANCELADO"));
        given().auth().oauth2(admin).delete("/pedidos/{id}", idAdmin).then().statusCode(204);
    }

    @Test
    void exigeJwtDeClienteValidoEmTodasAsRotasEPreservaAcessoAdministrativo() {
        assertAcessoRecusado(null, 401);
        assertAcessoRecusado(token(conta(PerfilUsuario.ADMIN, false)), 403);
        String cliente = token(clienteCompleto());
        given().auth().oauth2(cliente).get("/pedidos").then().statusCode(403);
        given().auth().oauth2(cliente).delete("/pedidos/1").then().statusCode(403);
        String senhaNova = "outra senha fictícia de teste";
        given().auth().oauth2(cliente).contentType(ContentType.JSON)
                .body(Map.of("senhaAtual", SENHA, "novaSenha", senhaNova, "confirmacaoNovaSenha", senhaNova))
                .patch("/usuarios/me/senha").then().statusCode(204);
        assertAcessoRecusado(cliente, 401);
    }

    @Test
    void exclusaoConcorrenteQueConfirmaPrimeiroFazCompraRetornar404() throws Exception {
        String cliente = token(clienteCompleto());
        long oferta = teorica(PRECO);
        var compra = QuarkusTransaction.requiringNew().call(() -> {
            ofertas.bloquearParaExclusao(oferta);
            var pendente = CompletableFuture.supplyAsync(() -> comprar(cliente, corpo(oferta)));
            aguardarBloqueio(pendente);
            teoricas.excluir(oferta);
            return pendente;
        });
        compra.get(15, TimeUnit.SECONDS).then().statusCode(404).contentType(PROBLEM);
        listar(cliente).then().statusCode(200).body("$", empty());
        assertEquals(0, itens.count("oferta.id", oferta));
    }

    @Test
    void exclusaoConcorrenteAguardaCompraEPreservaOfertaEPedido() throws Exception {
        String cliente = token(clienteCompleto());
        String admin = token(conta(PerfilUsuario.ADMIN, false));
        long oferta = teorica(PRECO);
        var requisicoes = QuarkusTransaction.requiringNew().call(() -> {
            ofertas.bloquearParaExclusao(oferta);
            var compra = CompletableFuture.supplyAsync(() -> comprar(cliente, corpo(oferta)));
            aguardarBloqueio(compra);
            var exclusao = CompletableFuture.supplyAsync(() -> given().auth().oauth2(admin).delete(AULA, oferta));
            aguardarBloqueio(exclusao, compra);
            return List.of(compra, exclusao);
        });
        long pedido = registrar(requisicoes.get(0).get(15, TimeUnit.SECONDS));
        requisicoes.get(1).get(15, TimeUnit.SECONDS).then().statusCode(409).contentType(PROBLEM);
        detalhe(cliente, pedido).then().statusCode(200).body("itens.idOferta", contains((int) oferta));
        given().get("/catalogo/{id}", oferta).then().statusCode(200);
    }

    @Test
    void compraAguardaAtualizacaoConcorrenteERespeitaPrecoConfirmado() throws Exception {
        String cliente = token(clienteCompleto());
        long oferta = teorica(PRECO);
        var compra = QuarkusTransaction.requiringNew().call(() -> {
            teoricas.atualizar(oferta, new AulaTeoricaDTO("Teórica mais recente", null, new BigDecimal("83.50"), 8));
            ofertas.flush();
            var pendente = CompletableFuture.supplyAsync(() -> comprar(cliente, corpo(oferta)));
            aguardarBloqueio(pendente);
            return pendente;
        });
        long pedido = registrar(compra.get(15, TimeUnit.SECONDS));
        detalhe(cliente, pedido).then().statusCode(200)
                .body("itens[0].nomeOferta", equalTo("Teórica mais recente"))
                .body("itens[0].precoUnitario", equalTo(83.50f)).body("valorTotal", equalTo(83.50f));
    }

    @Test
    void compraAguardaDesativacaoConcorrenteDoAlunoERetorna409() throws Exception {
        Usuario conta = clienteCompleto();
        String cliente = token(conta);
        long oferta = teorica(PRECO);
        var compra = QuarkusTransaction.requiringNew().call(() -> {
            var aluno = conta.getAluno();
            alunoService.atualizar(aluno.getId(), new AlunoDTO(aluno.getNome(), aluno.getCpf(),
                    aluno.getTelefone(), conta.getEmail(), false));
            var pendente = CompletableFuture.supplyAsync(() -> comprar(cliente, corpo(oferta)));
            aguardarBloqueio(pendente);
            return pendente;
        });
        compra.get(15, TimeUnit.SECONDS).then().statusCode(409).contentType(PROBLEM);
        listar(cliente).then().statusCode(200).body("$", empty());
    }

    private void aguardarBloqueio(CompletableFuture<Response> pendente) throws InterruptedException {
        aguardarBloqueio(pendente, null);
    }

    private void aguardarBloqueio(CompletableFuture<Response> pendente, CompletableFuture<Response> anterior)
            throws InterruptedException {
        long prazo = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        int esperadas = anterior == null ? 1 : 2;
        while (!pendente.isDone() && (anterior == null || !anterior.isDone()) && System.nanoTime() < prazo) {
            Number bloqueadas = (Number) em.createNativeQuery("""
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
            if (bloqueadas.intValue() == esperadas) {
                return;
            }
            Thread.sleep(25);
        }
        fail("As requisições não aguardaram a transação concorrente.");
    }

    private Usuario clienteCompleto() {
        return conta(PerfilUsuario.CLIENTE, true);
    }

    private Usuario conta(PerfilUsuario perfil, boolean completo) {
        Usuario conta = contas.criar(perfil, true, completo);
        limpezas.addFirst(() -> contas.excluir(conta.getId()));
        return conta;
    }

    private long teorica(BigDecimal preco) {
        long id = teoricas.cadastrar(new AulaTeoricaDTO("Teórica da compra", "Descrição", preco, 8)).id();
        limpezas.addFirst(() -> {
            if (ofertas.findByIdOptional(id).isPresent()) {
                teoricas.excluir(id);
            }
        });
        return id;
    }

    private long registrar(Response resposta) {
        long id = resposta.then().statusCode(201).extract().jsonPath().getLong("id");
        limpezas.addFirst(() -> QuarkusTransaction.requiringNew().run(() ->
                pedidos.findByIdOptional(id).ifPresent(pedidos::delete)));
        return id;
    }

    private static Map<String, Object> corpo(long idOferta) {
        return Map.of("itens", List.of(new ItemPedidoDTO(idOferta, 1)));
    }

    private static String token(Usuario usuario) {
        return given().contentType(ContentType.JSON).body(Map.of("email", usuario.getEmail(), "senha", SENHA))
                .post("/auth/login").then().statusCode(200).extract().path("token");
    }

    private static Response comprar(String token, Object corpo) {
        return given().auth().oauth2(token).contentType(ContentType.JSON).body(corpo).post(ROTA);
    }

    private static Response listar(String token) {
        return given().auth().oauth2(token).get(ROTA);
    }

    private static Response detalhe(String token, long id) {
        return given().auth().oauth2(token).get(ROTA + "/{id}", id);
    }

    private static void assertAcessoRecusado(String token, int status) {
        var requisicao = given();
        if (token != null) {
            requisicao.auth().oauth2(token);
        }
        requisicao.get(ROTA).then().statusCode(status);
        requisicao.get(ROTA + "/1").then().statusCode(status);
        requisicao.contentType(ContentType.JSON).body(corpo(1)).post(ROTA).then().statusCode(status);
    }
}
