package it.sectec.platform.support.entity;

import it.sectec.platform.installation.entity.Impianto;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "intervento")
public class Intervento {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_impianto", nullable = false)
    private Impianto impianto;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tipo_intervento", nullable = false)
    private TipoIntervento tipoIntervento;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "id_assistenza", nullable = true)
    private Assistenza assistenza;

    @NotNull
    @Column(name = "data_programmazione", nullable = false)
    private Instant dataProgrammazione;

    @Column(name = "note", nullable = true, columnDefinition = "text")
    private String note;

    @Column(name = "note_interne", columnDefinition = "text")
    private String noteInterne;

    public String getNoteInterne() { return noteInterne; }
    public void setNoteInterne(String value) { noteInterne = value; }

    @Column(name = "esito", nullable = true, columnDefinition = "text")
    private String esito;

    @Column(name = "data_inizio")
    private Instant dataInizio;
    @Column(name = "data_fine")
    private Instant dataFine;

    public Instant getDataInizio() { return dataInizio; }
    public void setDataInizio(Instant value) { dataInizio = value; }
    public Instant getDataFine() { return dataFine; }
    public void setDataFine(Instant value) { dataFine = value; }

    protected Intervento() {
    }

    public Intervento(Impianto impianto, TipoIntervento tipoIntervento, Assistenza assistenza, Instant dataProgrammazione, String note, String esito) {
        this.impianto = impianto;
        this.tipoIntervento = tipoIntervento;
        this.assistenza = assistenza;
        this.dataProgrammazione = dataProgrammazione;
        this.note = note;
        this.esito = esito;
    }

    public UUID getId() {
        return id;
    }

    public Impianto getImpianto() {
        return impianto;
    }

    public void setImpianto(Impianto impianto) {
        this.impianto = impianto;
    }

    public TipoIntervento getTipoIntervento() {
        return tipoIntervento;
    }

    public void setTipoIntervento(TipoIntervento tipoIntervento) {
        this.tipoIntervento = tipoIntervento;
    }

    public Assistenza getAssistenza() {
        return assistenza;
    }

    public void setAssistenza(Assistenza assistenza) {
        this.assistenza = assistenza;
    }

    public Instant getDataProgrammazione() {
        return dataProgrammazione;
    }

    public void setDataProgrammazione(Instant dataProgrammazione) {
        this.dataProgrammazione = dataProgrammazione;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getEsito() {
        return esito;
    }

    public void setEsito(String esito) {
        this.esito = esito;
    }
}

