package it.sectec.platform.support.service;

import it.sectec.platform.support.entity.Intervento;
import it.sectec.platform.installation.entity.Impianto;
import it.sectec.platform.support.entity.TipoIntervento;
import it.sectec.platform.support.entity.Assistenza;
import it.sectec.platform.support.dto.InterventoDto.*;
import it.sectec.platform.support.repository.InterventoRepository;
import it.sectec.platform.shared.crud.*;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;

@Service
@Transactional
public class InterventoService extends CrudService<Intervento, Request, Response> {
    private final EntityReferences references;
    private final InterventoRepository interventions;
    private final InterventionAccess access;

    public InterventoService(InterventoRepository repository, EntityReferences references, InterventionAccess access) {
        super(repository);
        this.references = references;
        this.interventions = repository;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_INTERVENTO_READ')")
    public PageResponse<Response> list(int page, int size) { if (access.admin()) return super.list(page, size);
        if (page < 0 || size < 1 || size > 100) throw new CrudException(400, "INVALID_PAGINATION");
        var start = access.start();
        var result = interventions.findDaily(access.userId(), start, access.end(start), org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by("id")));
        return new PageResponse<>(result.getContent().stream().map(this::response).toList(), page, size, result.getTotalElements(), result.getTotalPages()); }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_INTERVENTO_READ')")
    public Response get(UUID id) { var entity = interventions.findById(id).orElseThrow(() -> new CrudException(404, "NOT_FOUND")); access.require(entity); return response(entity); }

    @Override
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('PERM_INTERVENTO_WRITE')")
    public Response create(Request request) { return super.create(request); }

    @Override
    @PreAuthorize("hasAuthority('PERM_INTERVENTO_WRITE')")
    public Response update(UUID id, Request request) { return super.update(id, request); }

    @Override
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('PERM_INTERVENTO_WRITE')")
    public void delete(UUID id) { super.delete(id); }

    @Override
    protected Intervento createEntity(Request request) {
        if (request.dataProgrammazione() == null) throw new CrudException(400, "INVALID_REQUEST");
        validateTimes(request);
        var assistance = references.find(Assistenza.class, request.assistenzaId());
        if (assistance != null && (assistance.getImpianto() == null ||
                !assistance.getImpianto().getId().equals(request.impiantoId()))) {
            throw new CrudException(400, "INCONSISTENT_ASSISTANCE");
        }
        var entity = new Intervento(references.find(Impianto.class, request.impiantoId()),
                references.find(TipoIntervento.class, request.tipoInterventoId()),
                references.find(Assistenza.class, request.assistenzaId()),
                request.dataProgrammazione(),
                request.note(),
                request.esito());
        entity.setDataInizio(request.dataInizio());
        entity.setDataFine(request.dataFine());
        entity.setNoteInterne(request.noteInterne());
        return entity;
    }

    @Override
    protected void updateEntity(Intervento entity, Request request) {
        access.require(entity);
        boolean admin = isAdmin();
        if (!admin && !entity.getImpianto().getId().equals(request.impiantoId())) throw new org.springframework.security.access.AccessDeniedException("FORBIDDEN");
        if (!admin && request.noteInterne() != null) {
            throw new org.springframework.security.access.AccessDeniedException("FORBIDDEN");
        }
        if (!admin && request.dataProgrammazione() != null && !request.dataProgrammazione().equals(entity.getDataProgrammazione())) {
            throw new org.springframework.security.access.AccessDeniedException("FORBIDDEN");
        }
        validateTimes(request);
        var assistance = references.find(Assistenza.class, request.assistenzaId());
        if (assistance != null && (assistance.getImpianto() == null ||
                !assistance.getImpianto().getId().equals(request.impiantoId()))) {
            throw new CrudException(400, "INCONSISTENT_ASSISTANCE");
        }
        entity.setImpianto(references.find(Impianto.class, request.impiantoId()));
        entity.setTipoIntervento(references.find(TipoIntervento.class, request.tipoInterventoId()));
        entity.setAssistenza(references.find(Assistenza.class, request.assistenzaId()));
        if (request.dataProgrammazione() != null) entity.setDataProgrammazione(request.dataProgrammazione());
        entity.setDataInizio(request.dataInizio());
        entity.setDataFine(request.dataFine());
        entity.setNote(request.note());
        entity.setEsito(request.esito());
        if (admin) entity.setNoteInterne(request.noteInterne());
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('PERM_INTERVENTO_READ')")
    public PageResponse<Response> history(UUID id, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new CrudException(400, "INVALID_PAGINATION");
        var current = interventions.findById(id).orElseThrow(() -> new CrudException(404, "NOT_FOUND"));
        access.require(current);
        var result = interventions.findByImpiantoIdAndIdNotAndDataProgrammazioneBefore(current.getImpianto().getId(), id, access.start(), org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by("dataProgrammazione").descending().and(org.springframework.data.domain.Sort.by("id"))));
        return new PageResponse<>(result.getContent().stream().map(this::response).toList(), page, size, result.getTotalElements(), result.getTotalPages());
    }

    private boolean isAdmin() { return access.admin(); }

    private void validateTimes(Request request) {
        if (request.dataFine() != null && (request.dataInizio() == null || request.dataFine().isBefore(request.dataInizio()))) {
            throw new CrudException(400, "INVALID_INTERVENTION_TIMES");
        }
    }

    @Override
    protected Response response(Intervento entity) {
        return new Response(entity.getId(), entity.getImpianto() == null ? null : entity.getImpianto().getId(),
                entity.getTipoIntervento() == null ? null : entity.getTipoIntervento().getId(),
                entity.getAssistenza() == null ? null : entity.getAssistenza().getId(),
                entity.getDataProgrammazione(),
                entity.getNote(),
                entity.getEsito(),
                entity.getDataInizio(),
                entity.getDataFine(),
                isAdmin() ? entity.getNoteInterne() : null);
    }
}

