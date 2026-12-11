package it.sectec.platform;

import java.util.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
@Transactional
class InterventionTimingTests {
    @Container @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17.11");
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired jakarta.persistence.EntityManager em;

    @org.springframework.test.context.bean.override.mockito.MockitoBean java.time.Clock clock;
    private final UUID technician = UUID.randomUUID();
    @org.junit.jupiter.api.BeforeEach void setupDay() {
        setTime("2026-10-29T12:00:00Z");
        jdbc.update("insert into app_user(id,email,hashed_password,status,nome,cognome) values (?,?,'hash','ACTIVE','Mario','Tecnico')", technician, technician + "@test.it");
    }
    private void setTime(String instant) {
        org.mockito.Mockito.when(clock.withZone(java.time.ZoneId.of("Europe/Rome"))).thenReturn(java.time.Clock.fixed(Instant.parse(instant), java.time.ZoneId.of("Europe/Rome")));
    }
    private void assign(UUID intervention) {
        jdbc.update("insert into user_intervento(id,id_intervento,id_user) values (?,?,?)", UUID.randomUUID(), intervention, technician);
    }
    private MockHttpServletRequestBuilder access(MockHttpServletRequestBuilder request, boolean admin) {
        var grants = new ArrayList<SimpleGrantedAuthority>();
        grants.add(new SimpleGrantedAuthority("PERM_INTERVENTO_WRITE"));
        grants.add(new SimpleGrantedAuthority("PERM_INTERVENTO_READ"));
        grants.add(new SimpleGrantedAuthority(admin ? "ROLE_ADMIN" : "ROLE_Tecnico"));
        if (admin) return request.with(user("operator").authorities(grants)).with(csrf());
        var profile = new it.sectec.platform.security.AccountPrincipal.Profile(technician, technician + "@test.it", "Mario", "Tecnico", Set.of("TECNICO"), Set.of("INTERVENTO_READ", "INTERVENTO_WRITE", "USER_INTERVENTO_READ", "USER_INTERVENTO_WRITE"), false);
        return request.with(user(new it.sectec.platform.security.AccountPrincipal(profile, "hash", "ACTIVE", 0))).with(csrf());
    }
    private Map<String, Object> body() {
        UUID type = UUID.randomUUID(), plant = UUID.randomUUID(), interventionType = UUID.randomUUID();
        jdbc.update("insert into tipo_impianto(id,nome) values (?, 'Allarme')", type);
        jdbc.update("insert into impianto(id,id_tipo_impianto,indirizzo,cap,nome,comune) values (?,?,'Via Roma','00100','Casa','Roma')", plant, type);
        jdbc.update("insert into tipo_intervento(id,nome) values (?, 'Controllo')", interventionType);
        return new HashMap<>(Map.of("impiantoId", plant, "tipoInterventoId", interventionType, "data_programmazione", "2026-10-28T23:30:45Z"));
    }
    private void update(UUID id, Map<String, Object> body, boolean admin, int status) throws Exception {
        mvc.perform(access(put("/api/v1/interventi/" + id), admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().is(status));
    }
    @Test void schedulingRequiresAdminAndExecutionTimesPersist() throws Exception {
        var body = body();
        mvc.perform(access(post("/api/v1/interventi"), false).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/interventi").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        var result = mvc.perform(access(post("/api/v1/interventi"), true).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data").doesNotExist()).andExpect(jsonPath("$.dataInizio").isEmpty())
                .andExpect(jsonPath("$.dataFine").isEmpty()).andReturn();
        UUID id = UUID.fromString(json.readTree(result.getResponse().getContentAsString()).get("id").asText());
        assign(id);
        body.put("dataInizio", "2026-10-29T00:00:00Z");
        body.put("dataFine", "2026-10-29T01:15:00Z");
        update(id, body, false, 200); // Echoing the unchanged schedule is allowed.
        body.put("data_programmazione", "2026-10-30T10:00:00Z");
        update(id, body, false, 403);
        body.remove("data_programmazione");
        update(id, body, false, 200); // Omitting it preserves the existing schedule.
        em.flush(); em.clear();
        assertThat(jdbc.queryForObject("select data_programmazione from intervento where id=?", java.sql.Timestamp.class, id).toInstant()).isEqualTo(Instant.parse("2026-10-28T23:30:45Z"));
        assertThat(jdbc.queryForObject("select data_inizio from intervento where id=?", java.sql.Timestamp.class, id).toInstant()).isEqualTo(Instant.parse("2026-10-29T00:00:00Z"));
        assertThat(jdbc.queryForObject("select data_fine from intervento where id=?", java.sql.Timestamp.class, id).toInstant()).isEqualTo(Instant.parse("2026-10-29T01:15:00Z"));
        mvc.perform(access(get("/api/v1/interventi/" + id), false)).andExpect(status().isOk())
                .andExpect(jsonPath("$.dataInizio").value(body.get("dataInizio")))
                .andExpect(jsonPath("$.dataFine").value(body.get("dataFine")));
        body.put("data_programmazione", "2026-10-30T10:00:00Z");
        update(id, body, true, 200);
        body.put("dataFine", "2026-10-28T00:00:00Z");
        update(id, body, true, 400);
    }
    @Test void creationRequiresScheduleAndRejectsIncompleteEnd() throws Exception {
        var body = body();
        body.remove("data_programmazione");
        mvc.perform(access(post("/api/v1/interventi"), true).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        body.put("data_programmazione", "2026-10-29T10:00:00Z");
        body.put("dataFine", "2026-10-29T11:00:00Z");
        mvc.perform(access(post("/api/v1/interventi"), true).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
    }

    @Test void internalNotesAreAdminOnlyAndSurviveTechnicianUpdates() throws Exception {
        var body = body();
        String secret = "Nota riservata\nSeconda riga " + "testo lungo ".repeat(100);
        body.put("noteInterne", secret);
        mvc.perform(access(post("/api/v1/interventi"), false).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        var result = mvc.perform(access(post("/api/v1/interventi"), true).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.noteInterne").value(secret)).andReturn();
        UUID id = UUID.fromString(json.readTree(result.getResponse().getContentAsString()).get("id").asText());
        assign(id);
        assertInternalNotes(id, secret);
        mvc.perform(access(get("/api/v1/interventi"), true)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].noteInterne").value(secret));
        for (String path : List.of("/api/v1/interventi/" + id, "/api/v1/interventi")) {
            String response = mvc.perform(access(get(path), false)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(response).doesNotContain("noteInterne", "Nota riservata");
            mvc.perform(get(path).with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        }
        for (String attempted : List.of("Modifica non autorizzata", "", secret)) {
            body.put("noteInterne", attempted);
            update(id, body, false, 403);
        }
        for (boolean omitted : List.of(true, false)) {
            if (omitted) body.remove("noteInterne"); else body.put("noteInterne", null);
            body.put("note", "Nota ordinaria aggiornata");
            String response = mvc.perform(access(put("/api/v1/interventi/" + id), false)
                    .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(response).doesNotContain("noteInterne", "Nota riservata");
            assertInternalNotes(id, secret);
        }
        body.put("noteInterne", "Aggiornamento riservato\nAltra riga");
        update(id, body, true, 200);
        assertInternalNotes(id, (String) body.get("noteInterne"));
        body.put("noteInterne", null);
        update(id, body, true, 200);
        assertInternalNotes(id, null);
    }

    @Autowired it.sectec.platform.support.service.InterventionAccess interventionAccess;
    @Test void calendarDayHandlesBothDaylightSavingTransitions() {
        setTime("2026-03-29T12:00:00Z");
        var start = interventionAccess.start();
        assertThat(start).isEqualTo(Instant.parse("2026-03-28T23:00:00Z"));
        assertThat(java.time.Duration.between(start, interventionAccess.end(start)).toHours()).isEqualTo(23);
        setTime("2026-10-25T12:00:00Z");
        start = interventionAccess.start();
        assertThat(start).isEqualTo(Instant.parse("2026-10-24T22:00:00Z"));
        assertThat(java.time.Duration.between(start, interventionAccess.end(start)).toHours()).isEqualTo(25);
    }

    @Test void dailyAccessHistoryAndMidnight() throws Exception {
        var body = body();
        UUID plant = (UUID) body.get("impiantoId");
        UUID kind = (UUID) body.get("tipoInterventoId");
        UUID today = UUID.randomUUID(), past = UUID.randomUUID(), future = UUID.randomUUID(), other = UUID.randomUUID();
        for (var entry : Map.of(today, "2026-10-29T08:00:00Z", past, "2026-10-28T08:00:00Z", future, "2026-10-29T23:00:00Z", other, "2026-10-29T09:00:00Z").entrySet()) {
            jdbc.update("insert into intervento(id,id_impianto,id_tipo_intervento,data_programmazione,note_interne) values (?,?,?,?::timestamptz,'secret')", entry.getKey(), plant, kind, entry.getValue());
        }
        assign(today); assign(past); assign(future);
        // Multiple assignees must not duplicate the intervention in a page.
        UUID second = UUID.randomUUID();
        jdbc.update("insert into app_user(id,email,hashed_password,status,nome,cognome) values (?,?,'hash','ACTIVE','Altro','Tecnico')", second, second + "@test.it");
        jdbc.update("insert into user_intervento(id,id_intervento,id_user) values (?,?,?)", UUID.randomUUID(), today, second);
        mvc.perform(access(get("/api/v1/interventi?size=1"), false)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].id").value(today.toString()));
        for (UUID denied : List.of(past, future, other)) {
            mvc.perform(access(get("/api/v1/interventi/" + denied), false)).andExpect(status().isForbidden());
            update(denied, body, false, 403);
            mvc.perform(access(get("/api/v1/interventi/" + denied + "/storico"), false)).andExpect(status().isForbidden());
        }
        mvc.perform(access(get("/api/v1/interventi/" + today + "/storico"), false)).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].id").value(past.toString())).andExpect(jsonPath("$.content[0].noteInterne").doesNotExist());
        mvc.perform(access(post("/api/v1/user-interventi"), false).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("interventoId", other, "userId", technician)))).andExpect(status().isForbidden());
        mvc.perform(access(get("/api/v1/user-interventi"), false)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
        UUID assignment = jdbc.queryForObject("select id from user_intervento where id_intervento=? and id_user=?", UUID.class, today, technician);
        mvc.perform(access(delete("/api/v1/user-interventi/" + assignment), false)).andExpect(status().isForbidden());
        mvc.perform(access(put("/api/v1/user-interventi/" + assignment), false).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("interventoId", other, "userId", technician)))).andExpect(status().isForbidden());
        mvc.perform(access(delete("/api/v1/interventi/" + today), false)).andExpect(status().isForbidden());
        var unrelated = body();
        update(today, unrelated, false, 403);
        UUID unrelatedPast = UUID.randomUUID();
        jdbc.update("insert into intervento(id,id_impianto,id_tipo_intervento,data_programmazione) values (?,?,?,?::timestamptz)", unrelatedPast, unrelated.get("impiantoId"), unrelated.get("tipoInterventoId"), "2026-10-28T08:00:00Z");
        mvc.perform(access(get("/api/v1/interventi/" + today + "/storico"), false)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        body.remove("data_programmazione");
        setTime("2026-10-29T22:59:59Z"); update(today, body, false, 200);
        setTime("2026-10-29T23:00:00Z"); update(today, body, false, 403);
        mvc.perform(access(get("/api/v1/interventi"), false)).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(future.toString()));
        mvc.perform(access(get("/api/v1/interventi/" + today + "/storico"), false)).andExpect(status().isForbidden());
        setTime("2026-10-30T23:00:00Z");
        mvc.perform(access(get("/api/v1/interventi"), false)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    private void assertInternalNotes(UUID id, String expected) throws Exception {
        em.flush(); em.clear();
        assertThat(jdbc.queryForObject("select note_interne from intervento where id=?", String.class, id)).isEqualTo(expected);
        var result = mvc.perform(access(get("/api/v1/interventi/" + id), true)).andExpect(status().isOk());
        if (expected == null) result.andExpect(jsonPath("$.noteInterne").doesNotExist());
        else result.andExpect(jsonPath("$.noteInterne").value(expected));
    }
    @Test void migrationPreservesExistingSchedule() throws Exception {
        String schema = "timing_migration";
        var source = new org.springframework.jdbc.datasource.DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var sql = new JdbcTemplate(source);
        try {
            org.flywaydb.core.Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).target("14").load().migrate();
            UUID type = UUID.randomUUID(), plant = UUID.randomUUID(), kind = UUID.randomUUID(), id = UUID.randomUUID();
            sql.update("insert into timing_migration.tipo_impianto(id,nome) values (?, 'Tipo')", type);
            sql.update("insert into timing_migration.impianto(id,id_tipo_impianto,indirizzo,cap,nome,comune) values (?,?,'Via Roma','00100','Casa','Roma')", plant, type);
            sql.update("insert into timing_migration.tipo_intervento(id,nome) values (?, 'Tipo')", kind);
            sql.update("insert into timing_migration.intervento(id,id_impianto,id_tipo_intervento,data) values (?,?,?,?::timestamptz)", id, plant, kind, "2026-01-02T03:04:05Z");
            org.flywaydb.core.Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).load().migrate();
            assertThat(sql.queryForObject("select data_programmazione from timing_migration.intervento where id=?", java.sql.Timestamp.class, id).toInstant()).isEqualTo(Instant.parse("2026-01-02T03:04:05Z"));
            assertThat(sql.queryForObject("select count(*) from timing_migration.intervento where data_inizio is null and data_fine is null", Integer.class)).isEqualTo(1);
        } finally { sql.execute("drop schema if exists timing_migration cascade"); }
    }
}
