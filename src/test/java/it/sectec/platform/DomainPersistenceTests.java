// Persistenza JPA e vincoli PostgreSQL sulle entità di dominio.
// Flush e clear obbligano le letture a verificare il database; le transazioni isolano i test.

package it.sectec.platform;

import it.sectec.platform.catalog.entity.Categoria;
import it.sectec.platform.catalog.entity.DocumentoArticolo;
import it.sectec.platform.catalog.entity.ImmagineArticolo;
import it.sectec.platform.catalog.entity.Articolo;
import it.sectec.platform.customer.entity.Cliente;
import it.sectec.platform.identity.entity.User;
import it.sectec.platform.installation.entity.ClienteImpianto;
import it.sectec.platform.installation.entity.Impianto;
import it.sectec.platform.installation.entity.TipoImpianto;
import it.sectec.platform.inventory.entity.ImpiantoArticolo;
import it.sectec.platform.inventory.entity.Bolla;
import it.sectec.platform.inventory.entity.BollaArticolo;
import it.sectec.platform.inventory.entity.Fornitore;
import it.sectec.platform.storage.entity.FileAsset;
import it.sectec.platform.support.entity.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@Transactional
class DomainPersistenceTests {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17.11");

    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;

    // Confronta i permessi dei ruoli standard con quelli previsti e riesegue i seed V6-V8.
    // La seconda esecuzione deve conservare le assegnazioni senza duplicarle o creare utenti.
    @Test
    void standardRolesGrantAgreedPermissionsAndSeedsAreIdempotent() throws Exception {
        assertThat(jdbc.queryForList("select name from role where name in ('Admin','Tecnico','Cliente')", String.class))
                .containsExactlyInAnyOrder("Admin", "Tecnico", "Cliente");
        assertThat(jdbc.queryForList("""
                select p.name from role_permission rp join role r on r.id=rp.id_role
                join permission p on p.id=rp.id_permission where r.name='Tecnico'
                """, String.class)).containsExactlyInAnyOrder(
                        "CLIENTE_READ", "CLIENTE_WRITE", "IMPIANTO_READ", "IMPIANTO_WRITE",
                        "INTERVENTO_READ", "INTERVENTO_WRITE", "ASSISTENZA_READ", "ASSISTENZA_WRITE","ARTICOLO_READ",
                "TIPO_INTERVENTO_READ", "CLIENTE_IMPIANTO_READ", "CLIENTE_IMPIANTO_WRITE", "IMPIANTO_ARTICOLO_READ");
        assertThat(jdbc.queryForList("""
                select p.name from role_permission rp join role r on r.id=rp.id_role
                join permission p on p.id=rp.id_permission where r.name='Admin'
                """, String.class)).containsExactlyInAnyOrderElementsOf(
                        jdbc.queryForList("select name from permission", String.class));
        assertThat(jdbc.queryForList("""
                select p.name from role_permission rp join role r on r.id=rp.id_role
                join permission p on p.id=rp.id_permission where r.name='Cliente'
                """, String.class)).containsExactlyInAnyOrder(
                        "CATEGORIA_READ", "ARTICOLO_READ", "IMMAGINE_ARTICOLO_READ",
                        "TIPO_INTERVENTO_READ", "TIPO_IMPIANTO_READ", "TIPO_ASSISTENZA_READ");
        assertThat(jdbc.queryForList("""
                select name from permission where name in
                ('BOLLA_READ','BOLLA_WRITE','BOLLA_ARTICOLO_READ','BOLLA_ARTICOLO_WRITE')
                """, String.class)).hasSize(4);
        var before = jdbc.queryForList("select id, id_role, id_permission from role_permission order by id");
        for (String file : java.util.List.of("V6__ensure_delivery_permissions.sql", "V7__seed_standard_roles.sql",
                "V8__grant_admin_and_customer_permissions.sql")) {
            var resource = new org.springframework.core.io.ClassPathResource("db/migration/" + file);
            jdbc.execute(resource.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        }
        assertThat(jdbc.queryForList("select id, id_role, id_permission from role_permission order by id"))
                .isEqualTo(before);
        assertThat(jdbc.queryForObject("select count(*) from user_role", Integer.class)).isZero();
    }

    private <T> T save(T entity) {
        em.persist(entity);
        return entity;
    }

    // Confronta il metamodel JPA con tutte le tabelle del dominio attese.
    // Rileva entità mancanti o mappate su tabelle non previste.
    @Test
    void allDiagramTablesAreMapped() {
        assertThat(em.getMetamodel().getEntities().stream()
                .map(e -> e.getJavaType().getAnnotation(Table.class).name()))
                .containsExactlyInAnyOrder("app_user", "role", "permission", "user_role", "role_permission",
                        "cliente", "cliente_impianto", "impianto", "tipo_impianto", "categoria", "articolo",
                        "impianto_articolo", "assistenza", "tipo_assistenza", "intervento", "tipo_intervento", "user_intervento",
                        "file_asset", "immagine_articolo", "documento_articolo", "fornitore", "bolla", "bolla_articolo");
    }

    // Salva un grafo completo e svuota il contesto JPA prima di rileggerlo dal database.
    // Verifica relazioni, campi opzionali e precisione di coordinate e importi persistiti.
    @Test
    void completeGraphRoundTripsWithAssociationsAndPreciseValues() {
        var user = save(new User("operator@example.test", "test-hash", "ACTIVE", null, "Mario", "Rossi"));
        var cliente = save(new Cliente(user, null, null, null, null, null, null, "Mario", "Rossi", null, null));
        var otherCliente = save(new Cliente(null, null, null, null, null, null, null, "Anna", "Verdi", null, null));
        var tipoImpianto = save(new TipoImpianto("Allarme"));
        var impianto = save(new Impianto(tipoImpianto, "Via Roma 1", "00100", "Casa", null, null, null,
                new BigDecimal("12.123456"), new BigDecimal("41.123456"), "Roma", null));
        var clienteImpianto = save(new ClienteImpianto(cliente, impianto));
        save(new ClienteImpianto(otherCliente, impianto));
        var categoria = save(new Categoria("Sensori", null));
        var tipoArticolo = save(new Articolo(categoria, "SENSOR-1", "Sensore", "Marca", "Modello", new BigDecimal("19.95"), 5));
        var articolo = save(new ImpiantoArticolo(tipoArticolo, impianto, 2, "INSTALLATO"));
        var tipoAssistenza = save(new TipoAssistenza("Annuale"));
        var assistenza = save(new Assistenza(impianto, tipoAssistenza, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), null));
        var tipoIntervento = save(new TipoIntervento("Manutenzione"));
        var intervento = save(new Intervento(impianto, tipoIntervento, assistenza, Instant.parse("2026-10-25T10:00:00Z"), null, null));
        var fuoriCopertura = save(new Intervento(impianto, tipoIntervento, null, Instant.now(), null, null));
        var assegnazione = save(new UserIntervento(intervento, user));
        var secondoOperatore = save(new User("second@example.test", "test-hash", "ACTIVE", null, "Luca", "Bianchi"));
        save(new UserIntervento(intervento, secondoOperatore));
        var asset = save(new FileAsset("LOCAL", "assets", "manuals/manual.pdf", "manual.pdf", "application/pdf",
                100L, "a".repeat(64), "PRIVATE", Instant.parse("2026-10-25T09:00:00Z")));
        var immagine = save(new ImmagineArticolo(asset, "Immagine illustrativa", 0, tipoArticolo));
        var documento = save(new DocumentoArticolo(asset, "1", tipoArticolo));
        var fornitore = save(new Fornitore("Fornitore Srl", "Via Milano 1", null, null, null, null, null));
        var bolla = save(new Bolla(fornitore, "DDT-1", LocalDate.of(2026, 10, 25), null, "ARRIVO"));
        var bollaSenzaFornitore = save(new Bolla(null, "DDT-2", LocalDate.of(2026, 10, 25), null, "USCITA"));
        var riga = save(new BollaArticolo(bolla, tipoArticolo, 3));
        em.flush();
        em.clear();

        assertThat(em.find(ClienteImpianto.class, clienteImpianto.getId()).getCliente().getUser().getId()).isEqualTo(user.getId());
        assertThat(em.find(Impianto.class, impianto.getId()).getTipoImpianto().getNome()).isEqualTo("Allarme");
        assertThat(em.find(Impianto.class, impianto.getId()).getLongitudine()).isEqualByComparingTo("12.123456");
        assertThat(em.find(UserIntervento.class, assegnazione.getId()).getIntervento().getTipoIntervento().getNome()).isEqualTo("Manutenzione");
        assertThat(em.find(Intervento.class, intervento.getId()).getAssistenza().getTipoAssistenza().getNome()).isEqualTo("Annuale");
        assertThat(em.find(Assistenza.class, assistenza.getId()).getImpianto().getId()).isEqualTo(impianto.getId());
        assertThat(em.find(Articolo.class, tipoArticolo.getId()).getDisponibili()).isEqualTo(5);
        assertThat(em.find(ImpiantoArticolo.class, articolo.getId()).getQuantita()).isEqualTo(2);
        assertThat(em.find(Intervento.class, fuoriCopertura.getId()).getAssistenza()).isNull();
        assertThat(em.find(DocumentoArticolo.class, documento.getId()).getFileAsset().getSha256()).isEqualTo("a".repeat(64));
        assertThat(em.find(ImmagineArticolo.class, immagine.getId()).getArticolo().getCategoria().getNome()).isEqualTo("Sensori");
        assertThat(em.find(BollaArticolo.class, riga.getId()).getBolla().getFornitore().getId()).isEqualTo(fornitore.getId());
        assertThat(em.find(BollaArticolo.class, riga.getId()).getArticolo().getCosto()).isEqualByComparingTo("19.95");
        assertThat(em.find(Bolla.class, bollaSenzaFornitore.getId()).getFornitore()).isNull();
        assertThat(em.createQuery("select count(c) from ClienteImpianto c", Long.class).getSingleResult()).isEqualTo(2);
        assertThat(em.createQuery("select count(u) from UserIntervento u", Long.class).getSingleResult()).isEqualTo(2);
    }

    // Inserisce due volte la stessa coppia cliente-impianto con UUID di collegamento distinti.
    // Il vincolo database deve impedire associazioni duplicate anche fuori dal servizio.
    @Test
    void databaseRejectsDuplicateClientInstallationLink() {
        var cliente = save(new Cliente(null, null, null, null, null, null, null, "Mario", "Rossi", null, null));
        var tipo = save(new TipoImpianto("Allarme"));
        var impianto = save(new Impianto(tipo, "Via Roma 1", "00100", "Casa", null, null, null, null, null, "Roma", null));
        save(new ClienteImpianto(cliente, impianto));
        em.flush();
        assertThatThrownBy(() -> jdbc.update("insert into cliente_impianto (id,id_cliente,id_impianto) values (?,?,?)",
                UUID.randomUUID(), cliente.getId(), impianto.getId())).isInstanceOf(DataIntegrityViolationException.class);
    }

    // Inserisce direttamente una bolla con direzione non ammessa.
    // Il vincolo PostgreSQL deve rifiutare il valore indipendentemente dalla validazione Java.
    @Test
    void databaseRejectsInvalidDeliveryDirection() {
        assertThatThrownBy(() -> jdbc.update("insert into bolla (id,numero_bolla,data_bolla,direzione) values (?, 'X', current_date, 'INVALID')",
                UUID.randomUUID())).isInstanceOf(DataIntegrityViolationException.class);
    }

    // Prova a cancellare una categoria ancora referenziata da un tipo articolo.
    // La chiave esterna deve impedire la perdita del riferimento.
    @Test
    void databasePreventsDeletingReferencedCategory() {
        var categoria = save(new Categoria("Sensori", null));
        save(new Articolo(categoria, "S1", "Sensore", "Marca", "Modello", null, 0));
        em.flush();
        assertThatThrownBy(() -> jdbc.update("delete from categoria where id = ?", categoria.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
