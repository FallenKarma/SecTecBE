package it.sectec.platform.catalog.service;


import it.sectec.platform.catalog.entity.Articolo;
import it.sectec.platform.catalog.entity.Categoria;
import it.sectec.platform.catalog.repository.ArticoloRepository;
import it.sectec.platform.shared.crud.CrudService;
import it.sectec.platform.shared.crud.EntityReferences;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import it.sectec.platform.catalog.dto.ArticoloDto.*;

import java.util.UUID;

@Service
@Transactional
public class ArticoloService extends CrudService<Articolo, Request, Response> {
    private final ArticoloRepository articles;
    private final EntityReferences references;

    public ArticoloService(ArticoloRepository repository, EntityReferences references) {
        super(repository);
        this.articles = repository;
        this.references = references;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_ARTICOLO_READ')")
    public PageResponse<Response> search(String codice, UUID categoriaId, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || codice.length() > 64) throw new it.sectec.platform.shared.crud.CrudException(400, "INVALID_REQUEST");
        var result = articles.search(codice.trim(), categoriaId, org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by("codiceArticolo").and(org.springframework.data.domain.Sort.by("id"))));
        return new PageResponse<>(result.getContent().stream().map(this::response).toList(), page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_ARTICOLO_READ')")
    public PageResponse<Response> list(int page, int size) { return super.list(page, size); }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_ARTICOLO_READ')")
    public Response get(UUID id) { return super.get(id); }

    @Override
    @PreAuthorize("hasAuthority('PERM_ARTICOLO_WRITE')")
    public Response create(Request request) { return super.create(request); }

    @Override
    @PreAuthorize("hasAuthority('PERM_ARTICOLO_WRITE')")
    public Response update(UUID id, Request request) { return super.update(id, request); }

    @Override
    @PreAuthorize("hasAuthority('PERM_ARTICOLO_WRITE')")
    public void delete(UUID id) { super.delete(id); }

    @Override
    protected Articolo createEntity(Request request) {
        var entity = new Articolo(references.find(Categoria.class, request.categoriaId()),
                request.codiceArticolo(),
                request.descrizione(),
                request.marca(),
                request.modello(),
                request.costo(),
                request.disponibili());
        entity.setNote(request.note());
        return entity;
    }

    @Override
    protected void updateEntity(Articolo entity, Request request) {
        entity.setCategoria(references.find(Categoria.class, request.categoriaId()));
        entity.setCodiceArticolo(request.codiceArticolo());
        entity.setDescrizione(request.descrizione());
        entity.setMarca(request.marca());
        entity.setModello(request.modello());
        entity.setCosto(request.costo());
        entity.setDisponibili(request.disponibili());
        entity.setNote(request.note());
    }

    @Override
    protected Response response(Articolo entity) {
        return new Response(entity.getId(), entity.getCategoria() == null ? null : entity.getCategoria().getId(),
                entity.getCodiceArticolo(),
                entity.getDescrizione(),
                entity.getMarca(),
                entity.getModello(),
                entity.getCosto(),
                entity.getDisponibili(),
                entity.getNote());
    }
}

