package it.sectec.platform.inventory.entity;

import it.sectec.platform.catalog.entity.Articolo;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.util.UUID;

@Entity
@Table(name = "bolla_articolo", uniqueConstraints = {
        @UniqueConstraint(name = "uq_bolla_articolo", columnNames = {"id_bolla", "id_articolo"})
})
public class BollaArticolo {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_bolla", nullable = false)
    private Bolla bolla;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articolo", nullable = false)
    private Articolo articolo;

    @NotNull
    @Min(1)
    @Column(name = "quantita", nullable = false)
    private Integer quantita;

    protected BollaArticolo() {
    }

    public BollaArticolo(Bolla bolla, Articolo articolo, Integer quantita) {
        this.bolla = bolla;
        this.articolo = articolo;
        this.quantita = quantita;
    }

    public UUID getId() {
        return id;
    }

    public Bolla getBolla() {
        return bolla;
    }

    public void setBolla(Bolla bolla) {
        this.bolla = bolla;
    }

    public Articolo getArticolo() {
        return articolo;
    }

    public void setArticolo(Articolo articolo) {
        this.articolo = articolo;
    }

    public Integer getQuantita() {
        return quantita;
    }

    public void setQuantita(Integer quantita) {
        this.quantita = quantita;
    }
}

