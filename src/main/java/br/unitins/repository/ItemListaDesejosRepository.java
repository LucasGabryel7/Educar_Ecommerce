package br.unitins.repository;

import java.math.BigDecimal;
import java.util.List;

import br.unitins.dto.OfertaAulaResumoDTO;
import br.unitins.dto.TipoOfertaAula;
import br.unitins.model.ItemListaDesejos;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.Tuple;

@ApplicationScoped
public class ItemListaDesejosRepository implements PanacheRepository<ItemListaDesejos> {
    private static final String POR_USUARIO_E_OFERTA = "usuario.id = ?1 and ofertaAula.id = ?2";

    public List<OfertaAulaResumoDTO> listarPorUsuario(Long idUsuario) {
        return getEntityManager().createQuery("""
                select oferta.id as id, oferta.nome as nome, oferta.descricao as descricao,
                       oferta.preco as preco, type(oferta) as classe
                from ItemListaDesejos item
                join item.ofertaAula oferta
                where item.usuario.id = :idUsuario
                order by item.dataCriacao desc, item.id desc
                """, Tuple.class)
                .setParameter("idUsuario", idUsuario)
                .getResultList().stream()
                .map(r -> new OfertaAulaResumoDTO(r.get("id", Long.class), r.get("nome", String.class),
                        r.get("descricao", String.class), r.get("preco", BigDecimal.class),
                        TipoOfertaAula.fromEntityClass(r.get("classe", Class.class))))
                .toList();
    }

    public boolean existe(Long idUsuario, Long idOferta) {
        return count(POR_USUARIO_E_OFERTA, idUsuario, idOferta) > 0;
    }

    public void remover(Long idUsuario, Long idOferta) {
        delete(POR_USUARIO_E_OFERTA, idUsuario, idOferta);
    }
}
