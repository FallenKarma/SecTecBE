package it.sectec.platform.inventory.service;

import it.sectec.platform.catalog.entity.Articolo;
import it.sectec.platform.installation.entity.Impianto;
import it.sectec.platform.inventory.entity.ImpiantoArticolo;
import it.sectec.platform.inventory.repository.ImpiantoArticoloRepository;
import it.sectec.platform.shared.crud.CrudService;
import it.sectec.platform.shared.crud.EntityReferences;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import it.sectec.platform.inventory.dto.ImpiantoArticoloDto.*;

import java.util.UUID;

@Service
@Transactional
public class ImpiantoArticoloService extends CrudService<ImpiantoArticolo, Request, Response> {
    private final EntityReferences references;

    public ImpiantoArticoloService(ImpiantoArticoloRepository repository, EntityReferences references) {
        super(repository);
        this.references = references;
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_IMPIANTO_ARTICOLO_READ')")
    public PageResponse<Response> list(int page, int size) { return super.list(page, size); }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_IMPIANTO_ARTICOLO_READ')")
    public Response get(UUID id) { return super.get(id); }

    @Override
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('PERM_IMPIANTO_ARTICOLO_WRITE')")
    public Response create(Request request) { return super.create(request); }

    @Override
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('PERM_IMPIANTO_ARTICOLO_WRITE')")
    public Response update(UUID id, Request request) { return super.update(id, request); }

    @Override
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('PERM_IMPIANTO_ARTICOLO_WRITE')")
    public void delete(UUID id) { super.delete(id); }

    @Override
    protected ImpiantoArticolo createEntity(Request request) {
        return new ImpiantoArticolo(references.find(Articolo.class, request.articoloId()),
                references.find(Impianto.class, request.impiantoId()),
                request.quantita(), request.stato());
    }

    @Override
    protected void updateEntity(ImpiantoArticolo entity, Request request) {
        entity.setArticolo(references.find(Articolo.class, request.articoloId()));
        entity.setImpianto(references.find(Impianto.class, request.impiantoId()));
        entity.setQuantita(request.quantita());
        entity.setStato(request.stato());
    }

    @Override
    protected Response response(ImpiantoArticolo entity) {
        return new Response(entity.getId(), entity.getArticolo() == null ? null : entity.getArticolo().getId(),
                entity.getImpianto() == null ? null : entity.getImpianto().getId(),
                entity.getQuantita() ,entity.getStato());
    }
}

