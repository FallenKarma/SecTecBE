package it.sectec.platform.identity.controller;

import it.sectec.platform.identity.dto.UserDto;
import it.sectec.platform.identity.dto.ProvisionUserDto;
import it.sectec.platform.identity.service.UserProvisioningService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import it.sectec.platform.identity.dto.UserDto.Request;
import it.sectec.platform.identity.dto.UserDto.Response;
import it.sectec.platform.identity.entity.User;
import it.sectec.platform.identity.service.UserService;
import it.sectec.platform.shared.crud.CrudController;
import it.sectec.platform.shared.crud.CrudService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController extends CrudController<User, Request, Response> {
    private final UserProvisioningService provisioning;
    private final UserService utenti;
    public UserController(UserService service, UserProvisioningService provisioning) {
        super(service);
        this.utenti = service;
        this.provisioning = provisioning;
    }
    @Override
    protected UUID id(Response response) { return response.id(); }

    @PostMapping("/provision")
    public ResponseEntity<ProvisionUserDto.Response> provision(
            @Valid @RequestBody
            ProvisionUserDto.Request request) {
        var created = provisioning.create(request);
        var delivery = provisioning.sendWelcome(created.id(), created.temporaryPassword());
        return ResponseEntity.created(URI.create("/api/v1/users/" + created.id()))
                .cacheControl(CacheControl.noStore())
                .body(new ProvisionUserDto.Response(
                        created.id(), created.temporaryPassword(), delivery.emailSent()));
    }

    @PostMapping("/{id}/welcome-email")
    public ProvisionUserDto.Delivery retryEmail(
            @PathVariable UUID id,
            @Valid @RequestBody
            ProvisionUserDto.Retry request) {
        return provisioning.sendWelcome(id, request.temporaryPassword());
    }

    @GetMapping("/search")
    public CrudService.PageResponse<UserDto.Response> search(@RequestParam(required = false) String nome,
                                                             @RequestParam(required = false) String cognome,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "20") int size) {
        return utenti.search(nome, cognome, page, size);
    }
}

