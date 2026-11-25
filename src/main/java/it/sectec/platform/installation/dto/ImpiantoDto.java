package it.sectec.platform.installation.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class ImpiantoDto {
    private ImpiantoDto() {}
    public record AssociatedClient(UUID id, String nome, String cognome, String codiceFiscale, String indirizzo) {}
    public record ClientsRequest(@NotNull java.util.List<@NotNull UUID> clientiIds) {}
    public record MapPoint(UUID id, String nome, BigDecimal latitudine, BigDecimal longitudine, java.util.List<String> clienti) {}
    public record Request(
            @NotNull UUID tipoImpiantoId,
            @NotBlank @Size(max = 255) String indirizzo,
            @NotBlank @Size(max = 16) String cap,
            @NotBlank @Size(max = 150) String nome,
            String descrizione,
            String numeroSim,
            String codiceSim,
            @Digits(integer = 3, fraction = 6) BigDecimal longitudine,
            @Digits(integer = 3, fraction = 6) BigDecimal latitudine,
            @NotBlank @Size(max = 255) String comune,
            LocalDate dataInstallazione,
            java.util.List<@NotNull UUID> clientiIds,
            @Size(max = 500) java.util.List<@NotNull @jakarta.validation.Valid ArticleSelection> articoli) {}
    public record ArticleSelection(@NotNull UUID articoloId, @NotNull @jakarta.validation.constraints.Min(1) Integer quantita) {}
    public record AssociatedArticle(UUID articoloId, String codiceArticolo, String descrizione, Integer quantita) {}
    public record Response(UUID id,
            UUID tipoImpiantoId,
            String indirizzo,
            String cap,
            String nome,
            String descrizione,
            String numeroSim,
            String codiceSim,
            BigDecimal longitudine,
            BigDecimal latitudine,
            String comune,
            LocalDate dataInstallazione) {}
}

