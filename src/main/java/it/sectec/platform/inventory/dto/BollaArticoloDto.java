package it.sectec.platform.inventory.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public final class BollaArticoloDto {
    private BollaArticoloDto() {}
    public record Request(
            @NotNull UUID bollaId,
            @NotNull UUID articoloId,
            @NotNull @Min(1) Integer quantita) {}
    public record Response(UUID id,
            UUID bollaId,
            UUID articoloId,
            Integer quantita) {}
}

