package br.unitins.model;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "item_lista_desejos",
        uniqueConstraints = @UniqueConstraint(name = "uk_lista_desejos_usuario_oferta",
                columnNames = {"usuario_id", "oferta_aula_id"}),
        indexes = @Index(name = "idx_lista_desejos_oferta", columnList = "oferta_aula_id"))
public class ItemListaDesejos extends DefaultEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "oferta_aula_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private OfertaAula ofertaAula;

    protected ItemListaDesejos() {
    }

    public ItemListaDesejos(Usuario usuario, OfertaAula ofertaAula) {
        this.usuario = usuario;
        this.ofertaAula = ofertaAula;
    }
}
