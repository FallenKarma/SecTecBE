package it.sectec.platform.support.service;

import it.sectec.platform.security.AccountPrincipal;
import it.sectec.platform.support.entity.Intervento;
import it.sectec.platform.support.repository.UserInterventoRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class InterventionAccess {
    public static final ZoneId ZONE = ZoneId.of("Europe/Rome");
    private final UserInterventoRepository assignments;
    private final Clock clock;

    public InterventionAccess(UserInterventoRepository assignments, Clock clock) {
        this.assignments = assignments;
        this.clock = clock;
    }

    public boolean admin() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    public UUID userId() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AccountPrincipal principal) {
            return principal.profile().id();
        }
        throw new AccessDeniedException("FORBIDDEN");
    }

    public Instant start() {
        return LocalDate.now(clock.withZone(ZONE)).atStartOfDay(ZONE).toInstant();
    }

    // Calendar days may contain 23 or 25 hours when daylight saving changes.
    public Instant end(Instant start) {
        return start.atZone(ZONE).plusDays(1).toInstant();
    }

    public void require(Intervento intervention) {
        if (admin()) return;
        var start = start();
        if (intervention.getDataProgrammazione().isBefore(start)
                || !intervention.getDataProgrammazione().isBefore(end(start))
                || !assignments.existsByInterventoIdAndUserId(intervention.getId(), userId())) {
            throw new AccessDeniedException("FORBIDDEN");
        }
    }
}
