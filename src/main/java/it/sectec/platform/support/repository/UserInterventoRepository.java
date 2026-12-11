package it.sectec.platform.support.repository;

import it.sectec.platform.support.entity.UserIntervento;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserInterventoRepository extends JpaRepository<UserIntervento, UUID> {
 boolean existsByInterventoIdAndUserId(UUID interventionId, UUID userId);
 @org.springframework.data.jpa.repository.Query("select a from UserIntervento a where a.intervento.dataProgrammazione >= :start and a.intervento.dataProgrammazione < :end and exists (select mine.id from UserIntervento mine where mine.intervento = a.intervento and mine.user.id = :userId)")
 org.springframework.data.domain.Page<UserIntervento> findDaily(UUID userId, java.time.Instant start, java.time.Instant end, org.springframework.data.domain.Pageable pageable);
}

