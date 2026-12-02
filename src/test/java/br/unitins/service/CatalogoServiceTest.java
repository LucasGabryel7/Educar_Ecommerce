package br.unitins.service;

import static br.unitins.dto.TipoOfertaAula.AULA_PRATICA;
import static br.unitins.dto.TipoOfertaAula.AULA_TEORICA;
import static br.unitins.dto.TipoOfertaAula.PACOTE_AULAS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.unitins.dto.OfertaAulaDetalheDTO;
import br.unitins.dto.OfertaAulaResumoDTO;
import br.unitins.model.AulaPratica;
import br.unitins.model.AulaTeorica;
import br.unitins.model.CategoriaHabilitacao;
import br.unitins.model.ItemPacoteAula;
import br.unitins.model.PacoteAulas;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;

@QuarkusTest
class CatalogoServiceTest {

    @Inject
    CatalogoService catalogo;

    @Inject
    EntityManager entityManager;

    @Test
    @TestTransaction
    void consultaHierarquiaComFiltrosEDetalhes() {
        CategoriaHabilitacao categoria = new CategoriaHabilitacao();
        categoria.setNome("CATLG");
        entityManager.persist(categoria);

        AulaPratica pratica = new AulaPratica();
        pratica.setNome("VitrineCatalogo Pratica");
        pratica.setPreco(new BigDecimal("90.00"));
        pratica.setCategoriaHabilitacao(categoria);
        entityManager.persist(pratica);

        AulaTeorica teorica = new AulaTeorica();
        teorica.setNome("VitrineCatalogo Teorica");
        teorica.setPreco(new BigDecimal("50.00"));
        teorica.setCargaHoraria(12);
        entityManager.persist(teorica);

        PacoteAulas pacote = new PacoteAulas();
        pacote.setNome("VitrineCatalogo Pacote");
        pacote.setPreco(new BigDecimal("150.00"));
        ItemPacoteAula item = new ItemPacoteAula();
        item.setOferta(teorica);
        item.setQuantidade(3);
        pacote.adicionarItem(item);
        entityManager.persist(pacote);
        entityManager.flush();
        entityManager.clear();

        List<Long> ids = List.of(pratica.getId(), teorica.getId(), pacote.getId());
        assertEquals(ids, catalogo.listar(null, null, null, null).stream()
                .map(OfertaAulaResumoDTO::id).filter(ids::contains).toList());
        assertEquals(List.of(AULA_PRATICA, AULA_TEORICA, PACOTE_AULAS),
                catalogo.listar("VitrineCatalogo", null, null, null).stream()
                        .map(OfertaAulaResumoDTO::tipo).toList());
        assertEquals(ids, idsDaConsulta("viTRINEcatalogo", null, null, null));
        assertEquals(List.of(pratica.getId()), idsDaConsulta("Pratica", null, null, null)
                .stream().filter(ids::contains).toList());
        assertTrue(idsDaConsulta(null, "PACOTE_AULAS", null, null).contains(pacote.getId()));
        assertEquals(List.of(pratica.getId(), teorica.getId()), idsDaConsulta(null, null, "50", "90")
                .stream().filter(ids::contains).toList());
        assertEquals(List.of(pratica.getId()), idsDaConsulta("VitrineCatalogo", "AULA_PRATICA", "90", "90"));
        assertEquals(List.of(pratica.getId(), pacote.getId()), idsDaConsulta("VitrineCatalogo", null, "90", null));
        assertEquals(List.of(teorica.getId()), idsDaConsulta("VitrineCatalogo", null, null, "50"));
        assertTrue(idsDaConsulta("Oferta inexistente %_", null, null, null).isEmpty());

        assertEquals(categoria.getId(), catalogo.buscarPorId(pratica.getId()).categoriaHabilitacao().id());
        assertEquals(12, catalogo.buscarPorId(teorica.getId()).cargaHoraria());
        OfertaAulaDetalheDTO detalhe = catalogo.buscarPorId(pacote.getId());
        assertEquals(PACOTE_AULAS, detalhe.tipo());
        assertEquals(3, detalhe.quantidadeAulas());
        assertEquals(1, detalhe.itens().size());
        assertEquals(teorica.getId(), detalhe.itens().getFirst().idOferta());
        assertEquals(3, detalhe.itens().getFirst().quantidade());
    }

    @Test
    void rejeitaFiltrosInvalidosEOfertaInexistente() {
        assertThrows(BadRequestException.class, () -> catalogo.listar(null, "OUTRO", null, null));
        assertThrows(BadRequestException.class, () -> catalogo.listar(null, null, "abc", null));
        assertThrows(BadRequestException.class, () -> catalogo.listar(null, null, "-1", null));
        assertThrows(BadRequestException.class, () -> catalogo.listar(null, null, null, "-1"));
        assertThrows(BadRequestException.class, () -> catalogo.listar(null, null, "2", "1"));
        assertThrows(NotFoundException.class, () -> catalogo.buscarPorId(Long.MAX_VALUE));
    }

    private List<Long> idsDaConsulta(String nome, String tipo, String minimo, String maximo) {
        return catalogo.listar(nome, tipo, minimo, maximo).stream().map(OfertaAulaResumoDTO::id).toList();
    }
}
