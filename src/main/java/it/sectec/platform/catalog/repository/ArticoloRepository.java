package it.sectec.platform.catalog.repository;

import it.sectec.platform.catalog.entity.Articolo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ArticoloRepository extends JpaRepository<Articolo, UUID> {
    @org.springframework.data.jpa.repository.Query("select a from Articolo a where (:categoriaId is null or a.categoria.id = :categoriaId) and locate(lower(:codice), lower(a.codiceArticolo)) > 0")
    org.springframework.data.domain.Page<Articolo> search(String codice, UUID categoriaId, org.springframework.data.domain.Pageable pageable);
}

