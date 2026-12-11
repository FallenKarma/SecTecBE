package it.sectec.platform.support.service;

import it.sectec.platform.support.entity.UserIntervento;
import it.sectec.platform.support.entity.Intervento;
import it.sectec.platform.identity.entity.User;
import it.sectec.platform.support.dto.UserInterventoDto.*;
import it.sectec.platform.support.repository.UserInterventoRepository;
import it.sectec.platform.shared.crud.*;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;

@Service
@Transactional
public class UserInterventoService extends CrudService<UserIntervento, Request, Response> {
    private final EntityReferences references;
    private final UserInterventoRepository assignments;
    private final InterventionAccess access;

    public UserInterventoService(UserInterventoRepository repository, EntityReferences references, InterventionAccess access) {
        super(repository);
        this.references = references;
        this.assignments = repository;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_USER_INTERVENTO_READ')")
    public PageResponse<Response> list(int page, int size) { if (access.admin()) return super.list(page, size);
        if (page < 0 || size < 1 || size > 100) throw new CrudException(400, "INVALID_PAGINATION");
        var start = access.start();
        var result = assignments.findDaily(access.userId(), start, access.end(start), org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by("id")));
        return new PageResponse<>(result.getContent().stream().map(this::response).toList(), page, size, result.getTotalElements(), result.getTotalPages()); }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_USER_INTERVENTO_READ')")
    public Response get(UUID id) { var entity = assignments.findById(id).orElseThrow(() -> new CrudException(404, "NOT_FOUND")); access.require(entity.getIntervento()); return response(entity); }

    @Override
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('PERM_USER_INTERVENTO_WRITE')")
    public Response create(Request request) { return super.create(request); }

    @Override
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('PERM_USER_INTERVENTO_WRITE')")
    public Response update(UUID id, Request request) { return super.update(id, request); }

    @Override
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('PERM_USER_INTERVENTO_WRITE')")
    public void delete(UUID id) { super.delete(id); }

    @Override
    protected UserIntervento createEntity(Request request) {
        return new UserIntervento(references.find(Intervento.class, request.interventoId()),
                references.find(User.class, request.userId()));
    }

    @Override
    protected void updateEntity(UserIntervento entity, Request request) {
        entity.setIntervento(references.find(Intervento.class, request.interventoId()));
        entity.setUser(references.find(User.class, request.userId()));
    }

    @Override
    protected Response response(UserIntervento entity) {
        return new Response(entity.getId(), entity.getIntervento() == null ? null : entity.getIntervento().getId(),
                entity.getUser() == null ? null : entity.getUser().getId());
    }
}

