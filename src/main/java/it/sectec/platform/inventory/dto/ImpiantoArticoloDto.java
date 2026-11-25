package it.sectec.platform.inventory.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public final class ImpiantoArticoloDto {
    public ImpiantoArticoloDto() {}
    public record Request(
            @NotNull UUID articoloId,
            @NotNull UUID impiantoId,
            @NotNull @Min(1) Integer quantita,
            @NotBlank @Size(max = 32) String stato) {}
    public record Response(UUID id,
            UUID articoloId,
            UUID impiantoId,
            Integer quantita,
            String stato) {}
}

