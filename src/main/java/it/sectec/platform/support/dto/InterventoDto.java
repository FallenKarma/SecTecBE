package it.sectec.platform.support.dto;

import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDate;
import java.math.BigDecimal;

public final class InterventoDto {
    private InterventoDto() {}
    public record Request(
            @NotNull UUID impiantoId,
            @NotNull UUID tipoInterventoId,
            UUID assistenzaId,
            @JsonProperty("data_programmazione") Instant dataProgrammazione,
            String note,
            String esito,
            Instant dataInizio,
            Instant dataFine) {}
    public record Response(UUID id,
            UUID impiantoId,
            UUID tipoInterventoId,
            UUID assistenzaId,
            @JsonProperty("data_programmazione") Instant dataProgrammazione,
            String note,
            String esito,
            Instant dataInizio,
            Instant dataFine) {}
}

