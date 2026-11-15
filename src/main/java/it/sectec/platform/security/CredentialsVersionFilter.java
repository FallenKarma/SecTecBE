package it.sectec.platform.security;

import it.sectec.platform.identity.repository.UserRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class CredentialsVersionFilter extends OncePerRequestFilter {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CredentialsVersionFilter.class);
    private final UserRepository users;
    public CredentialsVersionFilter(UserRepository users) { this.users = users; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AccountPrincipal principal) {
            var user = users.findById(principal.profile().id());
            if (user.isEmpty() || !"ACTIVE".equals(user.get().getStatus()) ||
                    user.get().getCredentialsVersion() != principal.credentialsVersion()) {
                log.info("Session revoked: reason={}", user.isEmpty() ? "ACCOUNT_REMOVED" :
                        !"ACTIVE".equals(user.get().getStatus()) ? "ACCOUNT_NOT_ACTIVE" : "CREDENTIALS_CHANGED");
                var session = request.getSession(false);
                if (session != null) session.invalidate();
                SecurityContextHolder.clearContext();
                ApiSecurityError.write(response, 401, "SESSION_REVOKED");
                return;
            }
        }
        // The database flag applies to every business API, even for administrators.
        if (auth != null && auth.getPrincipal() instanceof AccountPrincipal principal &&
                users.findById(principal.profile().id()).map(u -> u.isPasswordChangeRequired()).orElse(false)) {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            boolean allowed = ("GET".equals(request.getMethod()) &&
                    java.util.Set.of("/api/v1/auth/me", "/api/v1/auth/csrf").contains(path)) ||
                    ("POST".equals(request.getMethod()) && java.util.Set.of(
                            "/api/v1/auth/change-password", "/api/v1/auth/logout").contains(path));
            if (!allowed) {
                ApiSecurityError.write(response, 403, "PASSWORD_CHANGE_REQUIRED");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}

