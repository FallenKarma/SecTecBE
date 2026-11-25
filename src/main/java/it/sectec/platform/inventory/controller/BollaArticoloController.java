package it.sectec.platform.inventory.controller;

import it.sectec.platform.inventory.dto.BollaArticoloDto.Request;
import it.sectec.platform.inventory.dto.BollaArticoloDto.Response;
import it.sectec.platform.inventory.entity.BollaArticolo;
import it.sectec.platform.inventory.service.BollaArticoloService;
import it.sectec.platform.shared.crud.CrudController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/bolle-articoli")
public class BollaArticoloController extends CrudController<BollaArticolo, Request, Response> {
    public BollaArticoloController(BollaArticoloService service) { super(service); }
    @Override
    protected UUID id(Response response) { return response.id(); }
}

