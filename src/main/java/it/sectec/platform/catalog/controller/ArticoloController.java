package it.sectec.platform.catalog.controller;

import it.sectec.platform.catalog.dto.ArticoloDto.Request;
import it.sectec.platform.catalog.dto.ArticoloDto.Response;
import it.sectec.platform.catalog.entity.Articolo;
import it.sectec.platform.catalog.service.ArticoloService;
import it.sectec.platform.shared.crud.CrudController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/articoli")
public class ArticoloController extends CrudController<Articolo, Request, Response> {
    private final ArticoloService articles;
    public ArticoloController(ArticoloService service) { super(service); this.articles = service; }
    @org.springframework.web.bind.annotation.GetMapping("/search")
    public it.sectec.platform.shared.crud.CrudService.PageResponse<Response> search(
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "") String codiceArticolo,
            @org.springframework.web.bind.annotation.RequestParam(required = false) UUID categoriaId,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size) {
        return articles.search(codiceArticolo, categoriaId, page, size);
    }
    @Override
    protected UUID id(Response response) { return response.id(); }
}

