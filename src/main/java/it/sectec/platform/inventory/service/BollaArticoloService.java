package it.sectec.platform.inventory.service;

import it.sectec.platform.catalog.entity.Articolo;
import it.sectec.platform.inventory.dto.BollaArticoloDto.Request;
import it.sectec.platform.inventory.dto.BollaArticoloDto.Response;
import it.sectec.platform.inventory.entity.Bolla;
import it.sectec.platform.inventory.entity.BollaArticolo;
import it.sectec.platform.inventory.repository.BollaArticoloRepository;
import it.sectec.platform.shared.crud.CrudService;
import it.sectec.platform.shared.crud.EntityReferences;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class BollaArticoloService extends CrudService<BollaArticolo, Request, Response> {
    private final EntityReferences references;

    public BollaArticoloService(BollaArticoloRepository repository, EntityReferences references) {
        super(repository);
        this.references = references;
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_BOLLA_ARTICOLO_READ')")
    public PageResponse<Response> list(int page, int size) { return super.list(page, size); }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_BOLLA_ARTICOLO_READ')")
    public Response get(UUID id) { return super.get(id); }

    @Override
    @PreAuthorize("hasAuthority('PERM_BOLLA_ARTICOLO_WRITE')")
    public Response create(Request request) { return super.create(request); }

    @Override
    @PreAuthorize("hasAuthority('PERM_BOLLA_ARTICOLO_WRITE')")
    public Response update(UUID id, Request request) { return super.update(id, request); }

    @Override
    @PreAuthorize("hasAuthority('PERM_BOLLA_ARTICOLO_WRITE')")
    public void delete(UUID id) { super.delete(id); }

    @Override
    protected BollaArticolo createEntity(Request request) {
        return new BollaArticolo(references.find(Bolla.class, request.bollaId()),
                references.find(Articolo.class, request.articoloId()),
                request.quantita());
    }

    @Override
    protected void updateEntity(BollaArticolo entity, Request request) {
        entity.setBolla(references.find(Bolla.class, request.bollaId()));
        entity.setArticolo(references.find(Articolo.class, request.articoloId()));
        entity.setQuantita(request.quantita());
    }

    @Override
    protected Response response(BollaArticolo entity) {
        return new Response(entity.getId(), entity.getBolla() == null ? null : entity.getBolla().getId(),
                entity.getArticolo() == null ? null : entity.getArticolo().getId(),
                entity.getQuantita());
    }
}

