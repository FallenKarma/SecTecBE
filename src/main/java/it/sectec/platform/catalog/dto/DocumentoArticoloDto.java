package it.sectec.platform.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class DocumentoArticoloDto {
    private DocumentoArticoloDto() {}
    public record Request(
            @NotNull UUID fileAssetId,
            @NotBlank @Size(max = 50) String version,
            @NotNull UUID articoloId) {}
    public record Response(UUID id,
            UUID fileAssetId,
            String version,
            UUID articoloId) {}
}

