package it.sectec.platform;

import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
@Transactional
class ArticleContractTests {
    @Container @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17.11");
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired jakarta.persistence.EntityManager entityManager;
    UUID category, article, plant, link;

    @BeforeEach
    void fixtures() {
        category = UUID.randomUUID(); article = UUID.randomUUID();
        plant = UUID.randomUUID(); link = UUID.randomUUID();
        UUID type = UUID.randomUUID();
        jdbc.update("insert into categoria(id,nome) values (?, 'Sensori')", category);
        jdbc.update("insert into articolo(id,id_categoria,codice_articolo,descrizione,marca,modello,disponibili) values (?,?,'S1','Sensore','Marca','Modello',5)", article, category);
        jdbc.update("insert into tipo_impianto(id,nome) values (?, 'Allarme')", type);
        jdbc.update("insert into impianto(id,id_tipo_impianto,indirizzo,cap,nome,comune) values (?,?,'Via Roma','00100','Casa','Roma')", plant, type);
        jdbc.update("insert into impianto_articolo(id,id_articolo,id_impianto,quantita,stato) values (?,?,?,2,'INSTALLATO')", link, article, plant);
    }

    private MockHttpServletRequestBuilder permit(MockHttpServletRequestBuilder request, String permission) {
        return request.with(user("test").authorities(new SimpleGrantedAuthority("PERM_" + permission), new SimpleGrantedAuthority("ROLE_ADMIN"))).with(csrf());
    }
    private org.springframework.test.web.servlet.request.RequestPostProcessor installationAccess(boolean admin) {
        var grants = new java.util.ArrayList<SimpleGrantedAuthority>();
        for (var name : java.util.List.of("IMPIANTO_WRITE", "IMPIANTO_READ", "ARTICOLO_READ", "IMPIANTO_ARTICOLO_READ", "IMPIANTO_ARTICOLO_WRITE")) grants.add(new SimpleGrantedAuthority("PERM_" + name));
        if (admin) grants.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        return user("installation").authorities(grants);
    }
    private Map<String, Object> installationBody() {
        return new HashMap<>(Map.of("tipoImpiantoId", jdbc.queryForObject("select id_tipo_impianto from impianto where id=?", UUID.class, plant),
                "nome", "Aggiornato", "indirizzo", "Via Roma", "cap", "00100", "comune", "Roma"));
    }
    @Test void installationArticlesAreAtomicAndOptional() throws Exception {
        var body = installationBody();
        body.put("articoli", java.util.List.of(Map.of("articoloId", article, "quantita", 7)));
        mvc.perform(put("/api/v1/impianti/" + plant).with(installationAccess(true)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/impianti/" + plant + "/articoli").with(installationAccess(true)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].quantita").value(7)).andExpect(jsonPath("$[0].codiceArticolo").value("S1"));
        body.remove("articoli");
        mvc.perform(put("/api/v1/impianti/" + plant).with(installationAccess(true)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select quantita from impianto_articolo where id=?", Integer.class, link)).isEqualTo(7);
        body.put("articoli", java.util.List.of());
        mvc.perform(put("/api/v1/impianti/" + plant).with(installationAccess(true)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from impianto_articolo where id_impianto=?", Integer.class, plant)).isZero();
        body.put("articoli", java.util.List.of(Map.of("articoloId", article, "quantita", 3)));
        mvc.perform(post("/api/v1/impianti").with(installationAccess(true)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("select count(*) from impianto_articolo where id_articolo=?", Integer.class, article)).isEqualTo(1);
    }
    @Test void installationArticleValidationAndAuthorization() throws Exception {
        var body = installationBody();
        body.put("articoli", java.util.List.of(Map.of("articoloId", article, "quantita", 4)));
        for (var request : java.util.List.of(post("/api/v1/impianti"), put("/api/v1/impianti/" + plant))) {
            mvc.perform(request.with(installationAccess(false)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        }
        mvc.perform(delete("/api/v1/impianti-articoli/" + link).with(installationAccess(false)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/impianti/" + plant).with(installationAccess(true)).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/impianti/" + plant).with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        for (var items : java.util.List.of(
                java.util.List.of(Map.of("articoloId", article, "quantita", 0)),
                java.util.List.of(Map.of("articoloId", article, "quantita", 1.5)),
                java.util.List.of(Map.of("articoloId", article, "quantita", 1), Map.of("articoloId", article, "quantita", 2)),
                java.util.List.of(Map.of("articoloId", UUID.randomUUID(), "quantita", 1)))) {
            body.put("articoli", items);
            mvc.perform(post("/api/v1/impianti").with(installationAccess(true)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        }
    }
    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void invalidArticlesRollBackInstallationAndAssociations() throws Exception {
        var type = jdbc.queryForObject("select id_tipo_impianto from impianto where id=?", UUID.class, plant);
        try {
            var body = installationBody();
            body.put("articoli", java.util.List.of(Map.of("articoloId", article, "quantita", 9), Map.of("articoloId", UUID.randomUUID(), "quantita", 1)));
            long count = jdbc.queryForObject("select count(*) from impianto", Long.class);
            mvc.perform(post("/api/v1/impianti").with(installationAccess(true)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
            assertThat(jdbc.queryForObject("select count(*) from impianto", Long.class)).isEqualTo(count);
            mvc.perform(put("/api/v1/impianti/" + plant).with(installationAccess(true)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
            assertThat(jdbc.queryForObject("select nome from impianto where id=?", String.class, plant)).isEqualTo("Casa");
            assertThat(jdbc.queryForObject("select quantita from impianto_articolo where id=?", Integer.class, link)).isEqualTo(2);
        } finally {
            jdbc.update("delete from impianto_articolo where id_impianto=?", plant);
            jdbc.update("delete from impianto where id=?", plant);
            jdbc.update("delete from tipo_impianto where id=?", type);
            jdbc.update("delete from articolo where id=?", article);
            jdbc.update("delete from categoria where id=?", category);
        }
    }
    @Test void articleSearchCombinesCodeAndCategory() throws Exception {
        mvc.perform(permit(get("/api/v1/articoli/search").param("codiceArticolo", "s1").param("categoriaId", category.toString()), "ARTICOLO_READ"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].codiceArticolo").value("S1"));
        mvc.perform(permit(get("/api/v1/articoli/search").param("categoriaId", UUID.randomUUID().toString()), "ARTICOLO_READ"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(permit(get("/api/v1/articoli/search").param("codiceArticolo", "%"), "ARTICOLO_READ"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/articoli/search").with(user("reader"))).andExpect(status().isForbidden());
    }

    private Map<String, Object> catalog(int stock) {
        return new HashMap<>(Map.of("categoriaId", category, "codiceArticolo", "S2", "descrizione", "Sensore",
                "marca", "Marca", "modello", "Modello", "disponibili", stock));
    }
    private Map<String, Object> association(int quantity) {
        return new HashMap<>(Map.of("articoloId", article, "impiantoId", plant, "quantita", quantity, "stato", "INSTALLATO"));
    }

    @Test void articleNotesAreOptionalAndPersistAcrossReloads() throws Exception {
        mvc.perform(permit(get("/api/v1/articoli/" + article), "ARTICOLO_READ"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.note").isEmpty());
        var body = catalog(0);
        String notes = "Prima riga\nSeconda riga: è un sensore. " + "Testo lungo ".repeat(100);
        body.put("note", notes);
        var result = mvc.perform(permit(post("/api/v1/articoli"), "ARTICOLO_WRITE")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.note").value(notes)).andReturn();
        UUID id = UUID.fromString(json.readTree(result.getResponse().getContentAsString()).get("id").asText());
        assertStoredNotes(id, notes);
        body.put("note", "Note aggiornate\nAltra riga");
        mvc.perform(permit(put("/api/v1/articoli/" + id), "ARTICOLO_WRITE")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.note").value(body.get("note")));
        assertStoredNotes(id, (String) body.get("note"));
        body.put("note", null);
        mvc.perform(permit(put("/api/v1/articoli/" + id), "ARTICOLO_WRITE")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk());
        assertStoredNotes(id, null);
        body.remove("note");
        body.put("codiceArticolo", "S3");
        mvc.perform(permit(post("/api/v1/articoli"), "ARTICOLO_WRITE")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.note").isEmpty());
    }

    private void assertStoredNotes(UUID id, String expected) throws Exception {
        entityManager.flush();
        entityManager.clear();
        assertThat(jdbc.queryForObject("select note from articolo where id=?", String.class, id)).isEqualTo(expected);
        var response = mvc.perform(permit(get("/api/v1/articoli/" + id), "ARTICOLO_READ"))
                .andExpect(status().isOk());
        if (expected == null) response.andExpect(jsonPath("$.note").isEmpty());
        else response.andExpect(jsonPath("$.note").value(expected));
    }

    // Zero is valid; absence, negatives and fractional stock must be rejected at the API boundary.
    @Test void stockValidationAndManualUpdate() throws Exception {
        for (Object invalid : new Object[]{-1, 1.5, "missing"}) {
            var body = catalog(0);
            if (invalid.equals("missing")) body.remove("disponibili"); else body.put("disponibili", invalid);
            mvc.perform(permit(post("/api/v1/articoli"), "ARTICOLO_WRITE").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        }
        mvc.perform(permit(put("/api/v1/articoli/" + article), "ARTICOLO_WRITE").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(catalog(0)))).andExpect(status().isOk()).andExpect(jsonPath("$.disponibili").value(0));
    }

    @Test void quantityUpdatePersistsWithoutChangingStock() throws Exception {
        mvc.perform(permit(put("/api/v1/impianti-articoli/" + link), "IMPIANTO_ARTICOLO_WRITE").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(association(3)))).andExpect(status().isOk()).andExpect(jsonPath("$.quantita").value(3));
        mvc.perform(permit(get("/api/v1/impianti-articoli/" + link), "IMPIANTO_ARTICOLO_READ"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantita").value(3));
        assertThat(jdbc.queryForObject("select disponibili from articolo where id=?", Integer.class, article)).isEqualTo(5);
    }

    @Test void associationRequiresInstallationAndPositiveIntegerQuantity() throws Exception {
        for (String field : new String[]{"impiantoId", "quantita"}) {
            var body = association(1); body.remove(field);
            mvc.perform(permit(post("/api/v1/impianti-articoli"), "IMPIANTO_ARTICOLO_WRITE").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        }
        for (Number quantity : new Number[]{0, -1, 1.5}) {
            var body = association(1); body.put("quantita", quantity);
            mvc.perform(permit(post("/api/v1/impianti-articoli"), "IMPIANTO_ARTICOLO_WRITE").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        }
    }

    @Test void duplicateInstallationArticleReturnsConflict() throws Exception {
        mvc.perform(permit(post("/api/v1/impianti-articoli"), "IMPIANTO_ARTICOLO_WRITE").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(association(1)))).andExpect(status().isConflict());
    }

    @Test void catalogAndInstallationPermissionsAreIndependent() throws Exception {
        mvc.perform(permit(get("/api/v1/articoli"), "ARTICOLO_READ")).andExpect(status().isOk());
        mvc.perform(permit(get("/api/v1/impianti-articoli"), "ARTICOLO_READ")).andExpect(status().isForbidden());
        mvc.perform(permit(get("/api/v1/articoli"), "IMPIANTO_ARTICOLO_READ")).andExpect(status().isForbidden());
        mvc.perform(permit(get("/api/v1/articoli"), "TIPO_ARTICOLO_READ")).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from information_schema.columns where table_name='assistenza' and column_name='id_articolo'", Integer.class)).isZero();
    }
}
