package it.sectec.platform.inventory.repository;

import it.sectec.platform.inventory.entity.BollaArticolo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BollaArticoloRepository extends JpaRepository<BollaArticolo, UUID> {}

