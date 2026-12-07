// Provisioning amministrativo, password temporanee e primo accesso.
// SMTP è simulato salvo il test dedicato, che usa un container Mailpit temporaneo.

package it.sectec.platform;

import com.jayway.jsonpath.JsonPath;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class UserProvisioningTests {
    @Container @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17.11");
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @MockitoBean JavaMailSender mail;
    String email;

    @BeforeEach void setup() { email = UUID.randomUUID() + "@example.test"; }

    @Test void phoneIsOptionalAndPersistsThroughCreationAndUpdates() throws Exception {
        for (boolean provision : List.of(true, false)) {
            email = UUID.randomUUID() + "@example.test";
            var payload = new HashMap<String, Object>(input(List.of()));
            payload.put("status", "ACTIVE");
            payload.put("password", "Initial-password-123");
            if (provision) {
                payload.remove("status");
                payload.remove("password");
            } else payload.remove("roleIds");
            String path = provision ? "/api/v1/users/provision" : "/api/v1/users";
            payload.put("telefono", "1".repeat(51));
            mvc.perform(admin(body(post(path), payload))).andExpect(status().isBadRequest());
            payload.put("telefono", "+39 06 0012-3456");
            String result = mvc.perform(admin(body(post(path), payload))).andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            UUID id = UUID.fromString(JsonPath.read(result, "$.id"));
            assertPhone(id, "+39 06 0012-3456");
            String hash = jdbc.queryForObject("select hashed_password from app_user where id=?", String.class, id);
            Long version = jdbc.queryForObject("select credentials_version from app_user where id=?", Long.class, id);
            var update = new HashMap<String, Object>(Map.of("nome", "Anna", "cognome", "Rossi", "email", email, "status", "ACTIVE"));
            update.put("telefono", "1".repeat(51));
            mvc.perform(admin(body(put("/api/v1/users/" + id), update))).andExpect(status().isBadRequest());
            assertPhone(id, "+39 06 0012-3456");
            for (String phone : new String[]{"0039 02 0098 7654", "1".repeat(50), null}) {
                update.put("telefono", phone);
                mvc.perform(admin(body(put("/api/v1/users/" + id), update))).andExpect(status().isOk());
                assertPhone(id, phone);
            }
            assertThat(jdbc.queryForObject("select hashed_password from app_user where id=?", String.class, id)).isEqualTo(hash);
            assertThat(jdbc.queryForObject("select credentials_version from app_user where id=?", Long.class, id)).isEqualTo(version);
            payload.remove("telefono");
            payload.put("email", UUID.randomUUID() + "@example.test");
            result = mvc.perform(admin(body(post(path), payload))).andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            assertPhone(UUID.fromString(JsonPath.read(result, "$.id")), null);
        }
    }

    private void assertPhone(UUID id, String expected) throws Exception {
        assertThat(jdbc.queryForObject("select telefono from app_user where id=?", String.class, id)).isEqualTo(expected);
        var result = mvc.perform(admin(get("/api/v1/users/" + id))).andExpect(status().isOk());
        if (expected == null) result.andExpect(jsonPath("$.telefono").isEmpty());
        else result.andExpect(jsonPath("$.telefono").value(expected));
    }
    MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder req) {
        return req.with(user("admin").authorities(new SimpleGrantedAuthority("ROLE_ADMIN"),
                new SimpleGrantedAuthority("PERM_USER_WRITE"), new SimpleGrantedAuthority("PERM_USER_READ"),
                new SimpleGrantedAuthority("PERM_USER_ROLE_WRITE"))).with(csrf());
    }
    MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder req, Object body) {
        return req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }
    Map<String, Object> input(List<UUID> roles) {
        return Map.of("nome", " Anna ", "cognome", " Rossi ", "email", email, "roleIds", roles);
    }
    String create(List<UUID> roles) throws Exception {
        return mvc.perform(admin(body(post("/api/v1/users/provision"), input(roles))))
                .andExpect(status().isCreated()).andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse().getContentAsString();
    }
    MockHttpSession login(String password, boolean required) throws Exception {
        var result = mvc.perform(body(post("/api/v1/auth/login").with(csrf()),
                Map.of("email", email, "password", password)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.passwordChangeRequired").value(required)).andReturn();
        return (MockHttpSession) result.getRequest().getSession();
    }

    // Crea un account con più ruoli, incluso un ruolo ripetuto, e intercetta l’email.
    // Una connessione separata deve vedere già il commit; la password temporanea non deve comparire nelle letture successive.
    @Test void createsActiveAccountWithMultipleRolesAndMailsOnlyAfterCommit() throws Exception {
        var roleIds = jdbc.queryForList("select id from role order by name limit 2", UUID.class);
        assertThat(roleIds).hasSize(2);
        doAnswer(invocation -> {
            // A separate connection must already see the committed user when SMTP runs.
            try (var connection = jdbc.getDataSource().getConnection();
                 var statement = connection.prepareStatement("select count(*) from app_user where email=?")) {
                statement.setString(1, email);
                try (var result = statement.executeQuery()) { result.next(); assertThat(result.getInt(1)).isEqualTo(1); }
            }
            return null;
        }).when(mail).send(any(SimpleMailMessage.class));
        var duplicated = new ArrayList<>(roleIds); duplicated.add(roleIds.getFirst());
        String result = create(duplicated);
        String id = JsonPath.read(result, "$.id"), password = JsonPath.read(result, "$.temporaryPassword");
        assertThat(password).matches("[A-Za-z0-9_-]{32}");
        assertThat((Boolean) JsonPath.read(result, "$.emailSent")).isTrue();
        var account = jdbc.queryForMap("select * from app_user where id=?", UUID.fromString(id));
        assertThat(account.get("status")).isEqualTo("ACTIVE");
        assertThat(account.get("nome")).isEqualTo("Anna");
        assertThat(account.get("email_verified_at")).isNull();
        assertThat(account.get("password_change_required")).isEqualTo(true);
        assertThat(encoder.matches(password, (String) account.get("hashed_password"))).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from user_role where id_user=?", Integer.class, UUID.fromString(id))).isEqualTo(2);
        var captor = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(captor.capture());
        assertThat(captor.getValue().getTo()).containsExactly(email);
        assertThat(captor.getValue().getText()).contains(password, "primo accesso");
        mvc.perform(admin(get("/api/v1/users/" + id))).andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist()).andExpect(jsonPath("$.hashedPassword").doesNotExist());
    }

    // Simula un errore SMTP dopo la creazione e ripete soltanto l’invio dell’email.
    // L’account resta valido e il reinvio accetta esclusivamente la password temporanea ancora corretta.
    @Test void smtpFailureKeepsAccountAndRetryUsesSamePassword() throws Exception {
        doThrow(new MailSendException("test failure")).when(mail).send(any(SimpleMailMessage.class));
        String result = create(List.of());
        String id = JsonPath.read(result, "$.id"), password = JsonPath.read(result, "$.temporaryPassword");
        assertThat((Boolean) JsonPath.read(result, "$.emailSent")).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from app_user where email=?", Integer.class, email)).isEqualTo(1);
        doNothing().when(mail).send(any(SimpleMailMessage.class));
        mvc.perform(admin(body(post("/api/v1/users/" + id + "/welcome-email"), Map.of("temporaryPassword", password))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.emailSent").value(true));
        mvc.perform(admin(body(post("/api/v1/users/" + id + "/welcome-email"), Map.of("temporaryPassword", "wrong"))))
                .andExpect(status().isConflict());
        verify(mail, times(2)).send(any(SimpleMailMessage.class));
        login(password, true);
    }

    // Accede con password temporanea da due sessioni e prova le API gestionali.
    // Dopo il cambio obbligatorio le vecchie sessioni, la vecchia password e il reinvio precedente non devono funzionare.
    @Test void mandatoryChangeBlocksBusinessApisAndRevokesEveryOldSession() throws Exception {
        String result = create(jdbc.queryForList("select id from role where name='Admin'", UUID.class));
        String id = JsonPath.read(result, "$.id"), password = JsonPath.read(result, "$.temporaryPassword");
        var first = login(password, true); var second = login(password, true);
        mvc.perform(get("/api/v1/users").session(first)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mvc.perform(get("/api/v1/auth/me").session(first)).andExpect(status().isOk());
        mvc.perform(body(post("/api/v1/auth/change-password").session(first),
                Map.of("currentPassword", password, "newPassword", "New-password-123456"))).andExpect(status().isForbidden());
        for (var pair : List.of(Map.of("currentPassword", "wrong", "newPassword", "New-password-123456"),
                Map.of("currentPassword", password, "newPassword", password),
                Map.of("currentPassword", password, "newPassword", "é".repeat(40)))) {
            mvc.perform(body(post("/api/v1/auth/change-password").session(first).with(csrf()), pair))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(body(post("/api/v1/auth/change-password").session(first).with(csrf()),
                Map.of("currentPassword", password, "newPassword", "New-password-123456"))).andExpect(status().isNoContent());
        assertThat(first.isInvalid()).isTrue();
        mvc.perform(get("/api/v1/auth/me").session(second)).andExpect(status().isUnauthorized());
        mvc.perform(body(post("/api/v1/auth/login").with(csrf()), Map.of("email", email, "password", password)))
                .andExpect(status().isUnauthorized());
        var fresh = login("New-password-123456", false);
        mvc.perform(get("/api/v1/users").session(fresh)).andExpect(status().isOk());
        mvc.perform(admin(body(post("/api/v1/users/" + id + "/welcome-email"), Map.of("temporaryPassword", password))))
                .andExpect(status().isConflict());
    }

    // Prova provisioning anonimo, permessi incompleti, CSRF assente, ruoli errati e dati duplicati.
    // Le richieste rifiutate non devono creare account o inviare email aggiuntive.
    @Test void rejectsUnauthorizedCsrfInvalidRolesDuplicatesAndMalformedInput() throws Exception {
        mvc.perform(body(post("/api/v1/users/provision").with(csrf()), input(List.of())))
                .andExpect(status().isUnauthorized());
        for (String authority : List.of("ROLE_ADMIN", "PERM_USER_WRITE")) {
            mvc.perform(body(post("/api/v1/users/provision").with(csrf())
                    .with(user("restricted").authorities(new SimpleGrantedAuthority(authority))), input(List.of())))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(body(post("/api/v1/users/provision").with(user("admin").roles("ADMIN")), input(List.of())))
                .andExpect(status().isForbidden());
        mvc.perform(admin(body(post("/api/v1/users/provision"), input(List.of(UUID.randomUUID())))))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from app_user where email=?", Integer.class, email)).isZero();
        var invalid = new HashMap<>(input(List.of())); invalid.put("nome", "   ");
        mvc.perform(admin(body(post("/api/v1/users/provision"), invalid))).andExpect(status().isBadRequest());
        invalid.put("nome", "Anna"); invalid.put("email", "not-an-email");
        mvc.perform(admin(body(post("/api/v1/users/provision"), invalid))).andExpect(status().isBadRequest());
        create(List.of());
        email = email.toUpperCase(Locale.ROOT);
        mvc.perform(admin(body(post("/api/v1/users/provision"), input(List.of())))).andExpect(status().isConflict());
        verify(mail, times(1)).send(any(SimpleMailMessage.class));
    }

    // Distingue i permessi per creare un utente, assegnare ruoli e reinviare le credenziali.
    // Anche il vecchio endpoint di creazione deve richiedere il ruolo ADMIN.
    @Test void assignmentAndRetryRequireExplicitPermissionsAndLegacyCreationRequiresAdmin() throws Exception {
        var adminRole = jdbc.queryForList("select id from role where name='Admin'", UUID.class);
        mvc.perform(body(post("/api/v1/users/provision").with(csrf()).with(user("limited").authorities(
                new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("PERM_USER_WRITE"))), input(adminRole)))
                .andExpect(status().isForbidden());
        String result = create(List.of());
        String id = JsonPath.read(result, "$.id"), password = JsonPath.read(result, "$.temporaryPassword");
        for (String authority : List.of("ROLE_ADMIN", "PERM_USER_WRITE")) {
            mvc.perform(body(post("/api/v1/users/" + id + "/welcome-email").with(csrf())
                    .with(user("limited").authorities(new SimpleGrantedAuthority(authority))),
                    Map.of("temporaryPassword", password))).andExpect(status().isForbidden());
        }
        mvc.perform(body(post("/api/v1/users").with(csrf()).with(user("writer").authorities(
                new SimpleGrantedAuthority("PERM_USER_WRITE"))), Map.of("nome", "Anna", "cognome", "Rossi",
                "email", "legacy@example.test", "password", "Legacy-password-123", "status", "ACTIVE")))
                .andExpect(status().isForbidden());
        verify(mail, times(1)).send(any(SimpleMailMessage.class));
    }

    // Invia una vera email SMTP a un Mailpit isolato e la recupera via HTTP.
    // Verifica destinatario e credenziali nel messaggio, senza dipendere da una casella esterna.
    @Test void realSmtpDeliveryCanBeReadInMailpit() throws Exception {
        // An isolated SMTP sink proves MIME encoding and delivery without contacting
        // real recipients or depending on the developer's local Mailpit instance.
        try (var smtp = new org.testcontainers.containers.GenericContainer<>("axllent/mailpit:v1")
                .withExposedPorts(1025, 8025)) {
            smtp.start();
            var realMail = new org.springframework.mail.javamail.JavaMailSenderImpl();
            realMail.setHost(smtp.getHost());
            realMail.setPort(smtp.getMappedPort(1025));
            realMail.setDefaultEncoding("UTF-8");
            doAnswer(invocation -> { realMail.send((SimpleMailMessage) invocation.getArgument(0)); return null; })
                    .when(mail).send(any(SimpleMailMessage.class));
            String result = create(List.of());
            assertThat((Boolean) JsonPath.read(result, "$.emailSent")).isTrue();
            String password = JsonPath.read(result, "$.temporaryPassword");
            try (var http = java.net.http.HttpClient.newHttpClient()) {
                var request = java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://" + smtp.getHost() +
                        ":" + smtp.getMappedPort(8025) + "/api/v1/message/latest")).GET().build();
                var received = http.send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
                assertThat(received.statusCode()).isEqualTo(200);
                assertThat(received.body()).contains(password, email, "il tuo nuovo account", "primo accesso");
            }
        }
    }
}
