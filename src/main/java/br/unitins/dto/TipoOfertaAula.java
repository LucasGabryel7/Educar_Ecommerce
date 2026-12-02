package br.unitins.dto;

import br.unitins.model.AulaPratica;
import br.unitins.model.AulaTeorica;
import br.unitins.model.OfertaAula;
import br.unitins.model.PacoteAulas;

public enum TipoOfertaAula {
    AULA_PRATICA(AulaPratica.class),
    AULA_TEORICA(AulaTeorica.class),
    PACOTE_AULAS(PacoteAulas.class);

    private final Class<? extends OfertaAula> entidade;

    TipoOfertaAula(Class<? extends OfertaAula> entidade) {
        this.entidade = entidade;
    }

    public Class<? extends OfertaAula> entidade() {
        return entidade;
    }

    public static TipoOfertaAula fromEntity(OfertaAula oferta) {
        return switch (oferta) {
            case AulaPratica aula -> AULA_PRATICA;
            case AulaTeorica aula -> AULA_TEORICA;
            case PacoteAulas pacote -> PACOTE_AULAS;
            default -> throw new IllegalArgumentException("Tipo de oferta desconhecido.");
        };
    }
}
