package it.sectec.platform.support.repository;

import it.sectec.platform.support.entity.Intervento;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterventoRepository extends JpaRepository<Intervento, UUID> {
 @org.springframework.data.jpa.repository.Query("select i from Intervento i where i.dataProgrammazione >= :start and i.dataProgrammazione < :end and exists (select a.id from UserIntervento a where a.intervento = i and a.user.id = :userId)")
 org.springframework.data.domain.Page<Intervento> findDaily(UUID userId, java.time.Instant start, java.time.Instant end, org.springframework.data.domain.Pageable pageable);
 org.springframework.data.domain.Page<Intervento> findByImpiantoIdAndIdNotAndDataProgrammazioneBefore(UUID plantId, UUID excludedId, java.time.Instant before, org.springframework.data.domain.Pageable pageable);
}

