package br.unitins.dto;

import java.math.BigDecimal;

import br.unitins.model.OfertaAula;

public record OfertaAulaResumoDTO(
        Long id,
        String nome,
        String descricao,
        BigDecimal preco,
        TipoOfertaAula tipo
) {
    public static OfertaAulaResumoDTO fromEntity(OfertaAula oferta) {
        return new OfertaAulaResumoDTO(oferta.getId(), oferta.getNome(), oferta.getDescricao(),
                oferta.getPreco(), TipoOfertaAula.fromEntity(oferta));
    }
}
