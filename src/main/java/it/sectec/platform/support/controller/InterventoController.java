package it.sectec.platform.support.controller;

import it.sectec.platform.support.dto.InterventoDto.*;
import it.sectec.platform.support.entity.Intervento;
import it.sectec.platform.support.service.InterventoService;
import it.sectec.platform.shared.crud.CrudController;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/interventi")
public class InterventoController extends CrudController<Intervento, Request, Response> {
    private final InterventoService interventions;
    public InterventoController(InterventoService service) { super(service); this.interventions = service; }
    @GetMapping("/{id}/storico")
    public it.sectec.platform.shared.crud.CrudService.PageResponse<Response> history(@PathVariable UUID id, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return interventions.history(id, page, size);
    }
    @Override
    protected UUID id(Response response) { return response.id(); }
}

