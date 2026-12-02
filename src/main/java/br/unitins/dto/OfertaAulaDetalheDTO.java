package br.unitins.dto;

import java.math.BigDecimal;
import java.util.List;

import br.unitins.model.AulaPratica;
import br.unitins.model.AulaTeorica;
import br.unitins.model.OfertaAula;
import br.unitins.model.PacoteAulas;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OfertaAulaDetalheDTO(
        Long id,
        String nome,
        String descricao,
        BigDecimal preco,
        TipoOfertaAula tipo,
        CategoriaHabilitacaoResponseDTO categoriaHabilitacao,
        Integer cargaHoraria,
        Integer quantidadeAulas,
        List<ItemPacoteAulaResponseDTO> itens
) {
    public static OfertaAulaDetalheDTO fromEntity(OfertaAula oferta) {
        OfertaAulaResumoDTO resumo = OfertaAulaResumoDTO.fromEntity(oferta);
        CategoriaHabilitacaoResponseDTO categoria = null;
        Integer cargaHoraria = null;
        Integer quantidadeAulas = null;
        List<ItemPacoteAulaResponseDTO> itens = null;

        switch (oferta) {
            case AulaPratica aula ->
                categoria = CategoriaHabilitacaoResponseDTO.fromEntity(aula.getCategoriaHabilitacao());
            case AulaTeorica aula -> cargaHoraria = aula.getCargaHoraria();
            case PacoteAulas pacote -> {
                PacoteAulasResponseDTO detalhePacote = PacoteAulasResponseDTO.fromEntity(pacote);
                quantidadeAulas = detalhePacote.quantidadeAulas();
                itens = detalhePacote.itens();
            }
            default -> throw new IllegalArgumentException("Tipo de oferta desconhecido.");
        }

        return new OfertaAulaDetalheDTO(resumo.id(), resumo.nome(), resumo.descricao(), resumo.preco(),
                resumo.tipo(), categoria, cargaHoraria, quantidadeAulas, itens);
    }
}
