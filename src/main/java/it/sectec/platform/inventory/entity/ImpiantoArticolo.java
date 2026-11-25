package it.sectec.platform.inventory.entity;

import it.sectec.platform.catalog.entity.Articolo;
import it.sectec.platform.installation.entity.Impianto;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@Entity
@Table(name = "impianto_articolo", uniqueConstraints = @UniqueConstraint(
        name = "uq_impianto_articolo", columnNames = {"id_impianto", "id_articolo"}))
public class ImpiantoArticolo {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articolo", nullable = false)
    private Articolo articolo;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_impianto", nullable = false)
    private Impianto impianto;

    @NotNull
    @Min(1)
    @Column(name = "quantita", nullable = false)
    private Integer quantita;

    @NotBlank
    @Size(max = 32)
    @Column(name = "stato", nullable = false, length = 32)
    private String stato;

    protected ImpiantoArticolo() {
    }

    public ImpiantoArticolo(Articolo articolo, Impianto impianto, Integer quantita, String stato) {
        this.articolo = articolo;
        this.impianto = impianto;
        this.stato = stato;
        this.quantita = quantita;
    }

    public UUID getId() {
        return id;
    }

    public Articolo getArticolo() {
        return articolo;
    }

    public void setArticolo(Articolo articolo) {
        this.articolo = articolo;
    }

    public Impianto getImpianto() {
        return impianto;
    }

    public void setImpianto(Impianto impianto) {
        this.impianto = impianto;
    }

    public String getStato() {
        return stato;
    }

    public void setStato(String stato) {
        this.stato = stato;
    }

    public Integer getQuantita() {
        return quantita;
    }

    public void setQuantita(Integer quantita) {
        this.quantita = quantita;
    }


}

