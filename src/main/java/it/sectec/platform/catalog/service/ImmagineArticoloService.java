package it.sectec.platform.catalog.service;

import it.sectec.platform.catalog.dto.ImmagineArticoloDto.Request;
import it.sectec.platform.catalog.dto.ImmagineArticoloDto.Response;
import it.sectec.platform.catalog.entity.Articolo;
import it.sectec.platform.catalog.entity.ImmagineArticolo;
import it.sectec.platform.catalog.repository.ImmagineArticoloRepository;
import it.sectec.platform.shared.crud.CrudService;
import it.sectec.platform.shared.crud.EntityReferences;
import it.sectec.platform.storage.entity.FileAsset;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class ImmagineArticoloService extends CrudService<ImmagineArticolo, Request, Response> {
    private final EntityReferences references;

    public ImmagineArticoloService(ImmagineArticoloRepository repository, EntityReferences references) {
        super(repository);
        this.references = references;
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_IMMAGINE_ARTICOLO_READ')")
    public PageResponse<Response> list(int page, int size) { return super.list(page, size); }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_IMMAGINE_ARTICOLO_READ')")
    public Response get(UUID id) { return super.get(id); }

    @Override
    @PreAuthorize("hasAuthority('PERM_IMMAGINE_ARTICOLO_WRITE')")
    public Response create(Request request) { return super.create(request); }

    @Override
    @PreAuthorize("hasAuthority('PERM_IMMAGINE_ARTICOLO_WRITE')")
    public Response update(UUID id, Request request) { return super.update(id, request); }

    @Override
    @PreAuthorize("hasAuthority('PERM_IMMAGINE_ARTICOLO_WRITE')")
    public void delete(UUID id) { super.delete(id); }

    @Override
    protected ImmagineArticolo createEntity(Request request) {
        return new ImmagineArticolo(references.find(FileAsset.class, request.fileAssetId()),
                request.altText(),
                request.sortOrder(),
                references.find(Articolo.class, request.articoloId()));
    }

    @Override
    protected void updateEntity(ImmagineArticolo entity, Request request) {
        entity.setFileAsset(references.find(FileAsset.class, request.fileAssetId()));
        entity.setAltText(request.altText());
        entity.setSortOrder(request.sortOrder());
        entity.setArticolo(references.find(Articolo.class, request.articoloId()));
    }

    @Override
    protected Response response(ImmagineArticolo entity) {
        return new Response(entity.getId(), entity.getFileAsset() == null ? null : entity.getFileAsset().getId(),
                entity.getAltText(),
                entity.getSortOrder(),
                entity.getArticolo() == null ? null : entity.getArticolo().getId());
    }
}

