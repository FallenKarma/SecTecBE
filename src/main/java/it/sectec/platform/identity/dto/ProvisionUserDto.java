package it.sectec.platform.identity.dto;

import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;

public final class ProvisionUserDto {
    private ProvisionUserDto() {}
    public record Request(@NotBlank @Size(max = 100) String nome,
                          @NotBlank @Size(max = 100) String cognome,
                          @NotBlank @Email @Size(max = 254) String email,
                          @NotNull @Size(max = 100) List<@NotNull UUID> roleIds,
                          @Size(max = 50) String telefono) {}
    public record Created(UUID id, String temporaryPassword) {}
    public record Response(UUID id, String temporaryPassword, boolean emailSent) {}
    public record Retry(@NotBlank @Size(max = 72) String temporaryPassword) {}
    public record Delivery(boolean emailSent) {}
    public record ChangePassword(@NotBlank @Size(max = 1024) String currentPassword,
                                 @NotBlank @Size(min = 12, max = 72) String newPassword) {}
}
