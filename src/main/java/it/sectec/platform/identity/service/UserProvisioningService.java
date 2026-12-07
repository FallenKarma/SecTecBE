package it.sectec.platform.identity.service;

import it.sectec.platform.identity.dto.ProvisionUserDto.*;
import it.sectec.platform.identity.entity.*;
import it.sectec.platform.identity.repository.*;
import it.sectec.platform.shared.crud.CrudException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProvisioningService {
    private static final String ADMIN_WRITE = "hasRole('ADMIN') and hasAuthority('PERM_USER_WRITE')";
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(UserProvisioningService.class);
    private final SecureRandom random = new SecureRandom();
    private final UserRepository users;
    private final RoleRepository roles;
    private final UserRoleRepository assignments;
    private final PasswordEncoder encoder;
    private final JavaMailSender mail;
    private final String from;
    private final String frontend;

    public UserProvisioningService(UserRepository users, RoleRepository roles, UserRoleRepository assignments,
            PasswordEncoder encoder, JavaMailSender mail, @Value("${app.account.mail-from}") String from,
            @Value("${app.account.frontend-base-url}") String frontend) {
        this.users = users;
        this.roles = roles;
        this.assignments = assignments;
        this.encoder = encoder;
        this.mail = mail;
        this.from = from;
        this.frontend = frontend.replaceAll("/+$", "");
    }

    /** User and roles commit together before the controller attempts SMTP delivery. */
    @Transactional
    @PreAuthorize(ADMIN_WRITE + " and (#request.roleIds().isEmpty() or hasAuthority('PERM_USER_ROLE_WRITE'))")
    public Created create(Request request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.findByEmail(email).isPresent()) throw new CrudException(409, "EMAIL_ALREADY_EXISTS");
        var roleIds = new HashSet<>(request.roleIds());
        var selected = roles.findAllById(roleIds);
        if (selected.size() != roleIds.size()) throw new CrudException(400, "INVALID_REFERENCE");
        // 24 random bytes give 192 bits of entropy; URL-safe Base64 is easy to copy
        // and stays below bcrypt's 72-byte input limit. Only the hash is persisted.
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String password = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        var user = new User(email, encoder.encode(password), "ACTIVE", null,
                request.nome().trim(), request.cognome().trim());
        user.setPasswordChangeRequired(true);
        user.setTelefono(request.telefono());
        users.save(user);
        for (var role : selected) assignments.save(new UserRole(user, role, Instant.now()));
        users.flush();
        return new Created(user.getId(), password);
    }

    /**
     * The browser retains the secret only on the success screen. On retries we
     * verify it against the current hash, so stale or invented credentials cannot
     * be mailed. The row lock serializes delivery with credential changes.
     * SMTP failure is a delivery result and never rolls back the created account.
     */
    @Transactional
    @PreAuthorize(ADMIN_WRITE)
    public Delivery sendWelcome(UUID id, String password) {
        var user = users.findLockedById(id).orElseThrow(() -> new CrudException(404, "NOT_FOUND"));
        if (!user.isPasswordChangeRequired() || !"ACTIVE".equals(user.getStatus()) ||
                !encoder.matches(password, user.getHashedPassword())) {
            throw new CrudException(409, "TEMPORARY_PASSWORD_EXPIRED");
        }
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(user.getEmail());
        message.setSubject("SecTec - il tuo nuovo account");
        message.setText("Ciao " + user.getNome() + ",\n\nIl tuo account SecTec è attivo.\nEmail: " +
                user.getEmail() + "\nPassword temporanea: " + password + "\n\nAccedi: " + frontend +
                "/#login\nAl primo accesso dovrai scegliere una nuova password.\n");
        try {
            mail.send(message);
            return new Delivery(true);
        } catch (MailException ex) {
            // SMTP exception details can contain credentials or message content.
            log.warn("Welcome email failed: exceptionType={}", ex.getClass().getSimpleName());
            return new Delivery(false);
        }
    }

    /** Locks the account, verifies both credentials, and revokes all old sessions. */
    @Transactional
    @PreAuthorize("isAuthenticated()")
    public void changePassword(UUID id, ChangePassword request) {
        var user = users.findLockedById(id).orElseThrow(() -> new CrudException(404, "NOT_FOUND"));
        if (!"ACTIVE".equals(user.getStatus()) || !encoder.matches(request.currentPassword(), user.getHashedPassword()))
            throw new CrudException(400, "CURRENT_PASSWORD_INVALID");
        String password = request.newPassword();
        if (password.isBlank() || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72 ||
                encoder.matches(password, user.getHashedPassword())) throw new CrudException(400, "INVALID_PASSWORD");
        user.setHashedPassword(encoder.encode(password));
        user.setPasswordChangeRequired(false);
        user.invalidateCredentials();
    }
}
