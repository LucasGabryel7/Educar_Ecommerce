package br.unitins.resource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import br.unitins.dto.AulaTeoricaDTO;
import br.unitins.dto.ItemPacoteAulaDTO;
import br.unitins.dto.PacoteAulasDTO;
import br.unitins.service.AulaTeoricaService;
import br.unitins.service.PacoteAulasService;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

@QuarkusTest
class CatalogoResourceTest {

    @Inject
    AulaTeoricaService aulaTeoricaService;

    @Inject
    PacoteAulasService pacoteService;

    @Test
    void listaOfertasPublicasEConsultaDetalhes() {
        Long idAula = aulaTeoricaService.cadastrar(new AulaTeoricaDTO(
                "VitrineHttp Teorica", "Leitura de placas", new BigDecimal("60.00"), 8)).id();
        Long idPacote = pacoteService.cadastrar(new PacoteAulasDTO(
                "VitrineHttp Pacote", "Duas aulas", new BigDecimal("100.00"),
                List.of(new ItemPacoteAulaDTO(idAula, 2)))).id();

        given().queryParam("nome", "vITRINEhTTP")
                .get("/catalogo").then().statusCode(200)
                .body("tipo", contains("AULA_TEORICA", "PACOTE_AULAS"));

        given().queryParam("nome", "VitrineHttp").queryParam("tipo", "PACOTE_AULAS")
                .queryParam("precoMin", "100").queryParam("precoMax", "100")
                .get("/catalogo").then().statusCode(200)
                .body("id", contains(idPacote.intValue()))
                .body("[0]", not(hasKey("itens")));

        given().get("/catalogo/{id}", idAula).then().statusCode(200)
                .body("tipo", equalTo("AULA_TEORICA")).body("cargaHoraria", equalTo(8))
                .body("$", not(hasKey("itens")));

        given().get("/catalogo/{id}", idPacote).then().statusCode(200)
                .body("quantidadeAulas", equalTo(2))
                .body("itens.idOferta", contains(idAula.intValue()))
                .body("itens.quantidade", contains(2));
    }

    @Test
    void retornaListaVaziaEProblemaParaIdInexistente() {
        given().queryParam("nome", "Oferta inexistente %_")
                .get("/catalogo").then().statusCode(200).body("$", empty());

        given().get("/catalogo/{id}", Long.MAX_VALUE).then().statusCode(404)
                .contentType("application/problem+json").body("status", equalTo(404));
    }

    @ParameterizedTest
    @CsvSource({"tipo,OUTRO", "precoMin,abc", "precoMin,-1", "precoMax,-1"})
    void converteFiltroInvalidoEmProblema(String filtro, String valor) {
        given().queryParam(filtro, valor).get("/catalogo").then().statusCode(400)
                .contentType("application/problem+json").body("status", equalTo(400));
    }

    @Test
    void rejeitaFaixaInvertida() {
        given().queryParam("precoMin", "200").queryParam("precoMax", "100")
                .get("/catalogo").then().statusCode(400)
                .contentType("application/problem+json").body("status", equalTo(400));
    }
}
