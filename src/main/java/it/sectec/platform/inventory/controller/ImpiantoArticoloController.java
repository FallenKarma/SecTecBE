package it.sectec.platform.inventory.controller;

import it.sectec.platform.inventory.dto.ImpiantoArticoloDto.Request;
import it.sectec.platform.inventory.dto.ImpiantoArticoloDto.Response;
import it.sectec.platform.inventory.entity.ImpiantoArticolo;
import it.sectec.platform.inventory.service.ImpiantoArticoloService;
import it.sectec.platform.shared.crud.CrudController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/impianti-articoli")
public class ImpiantoArticoloController extends CrudController<ImpiantoArticolo, Request, Response> {
    public ImpiantoArticoloController(ImpiantoArticoloService service) { super(service); }
    @Override
    protected UUID id(Response response) { return response.id(); }
}

