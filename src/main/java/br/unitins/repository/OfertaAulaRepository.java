package br.unitins.repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import br.unitins.model.OfertaAula;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class OfertaAulaRepository implements PanacheRepository<OfertaAula> {
    // Nome e preço ficam na raiz da hierarquia JOINED. FOR SHARE permite compras simultâneas
    // e impede alterações de preço e exclusões até o fim da transação.
    public List<OfertaAula> buscarParaPedido(List<Long> ids) {
        List<?> bloqueadas = getEntityManager().createNativeQuery("""
                select id from oferta_aula where id in (:ids) order by id for share
                """).setParameter("ids", ids).getResultList();
        return bloqueadas.isEmpty() ? List.of() : list("id in ?1", bloqueadas);
    }

    public void bloquearParaExclusao(Long id) {
        getEntityManager().createNativeQuery("select id from oferta_aula where id = :id for update")
                .setParameter("id", id).getResultList();
    }


    public List<OfertaAula> buscar(String nome, Class<? extends OfertaAula> tipo,
            BigDecimal precoMin, BigDecimal precoMax) {
        List<String> filtros = new ArrayList<>();
        Map<String, Object> parametros = new HashMap<>();

        if (nome != null && !nome.isBlank()) {
            filtros.add("locate(lower(:nome), lower(oferta.nome)) > 0");
            parametros.put("nome", nome.strip());
        }
        if (tipo != null) {
            filtros.add("type(oferta) = :tipo");
            parametros.put("tipo", tipo);
        }
        if (precoMin != null) {
            filtros.add("oferta.preco >= :precoMin");
            parametros.put("precoMin", precoMin);
        }
        if (precoMax != null) {
            filtros.add("oferta.preco <= :precoMax");
            parametros.put("precoMax", precoMax);
        }

        if (filtros.isEmpty()) {
            return listAll(Sort.by("id"));
        }
        return list("from OfertaAula oferta where " + String.join(" and ", filtros)
                + " order by oferta.id", parametros);
    }
}
