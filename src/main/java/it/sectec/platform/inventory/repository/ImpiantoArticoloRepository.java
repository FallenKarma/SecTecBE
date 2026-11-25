package it.sectec.platform.inventory.repository;

import it.sectec.platform.inventory.entity.ImpiantoArticolo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ImpiantoArticoloRepository extends JpaRepository<ImpiantoArticolo, UUID> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "articolo")
    java.util.List<ImpiantoArticolo> findAllByImpiantoIdOrderById(UUID impiantoId);
}

