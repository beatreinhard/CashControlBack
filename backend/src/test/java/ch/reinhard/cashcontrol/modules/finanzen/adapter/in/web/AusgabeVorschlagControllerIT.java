package ch.reinhard.cashcontrol.modules.finanzen.adapter.in.web;

import ch.reinhard.cashcontrol.PostgreSQLContainerInitializer;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.VorschlagNichtOffenException;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeVorschlagServicePort;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.persistence.AusgabeVorschlagPersistencePort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ContextConfiguration(initializers = PostgreSQLContainerInitializer.class)
class AusgabeVorschlagControllerIT {

    private static final String URL = "/api/v1/ausgabevorschlag";
    private static final String KORREKTUR = """
            {
              "datum": "2026-10-26",
              "empfaenger": "Apotheke",
              "kategorie": "UNFALL_KRANKHEIT",
              "zahlender": "it-p1",
              "text": "Medikamente",
              "betrag": 42.50
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AusgabeVorschlagPersistencePort persistencePort;

    @Autowired
    private AusgabeVorschlagServicePort servicePort;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        aufraeumen();
        jdbc.update("insert into cashcontrol.person (id, name, vorname, geburtsdatum) values ('it-p1', 'Muster', 'Hans', '1980-01-01')");
    }

    @AfterEach
    void aufraeumen() {
        jdbc.update("delete from cashcontrol.ausgabe_vorschlag");
        jdbc.update("delete from cashcontrol.kosten");
        jdbc.update("delete from cashcontrol.ausgabe");
        jdbc.update("delete from cashcontrol.person where id = 'it-p1'");
    }

    private String vorschlag(String hash, String empfaenger) {
        return persistencePort.createAusgabeVorschlag(new AusgabeVorschlagBo()
                .setStatus(AusgabeVorschlagStatusBo.OFFEN)
                .setDatum(LocalDate.of(2026, 10, 26))
                .setEmpfaenger(empfaenger)
                .setText("Medikamente")
                .setBetrag(new BigDecimal("42.50"))
                .setKategorieFreitext("Gesundheit")
                .setDateiname(hash + ".json")
                .setContentHash(hash)
                .setImportiertAm(LocalDateTime.now()));
    }

    private int anzahl(String tabelle) {
        return jdbc.queryForObject("select count(*) from cashcontrol." + tabelle, Integer.class);
    }

    private void korrigiere(String id) throws Exception {
        mockMvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content(KORREKTUR))
                .andExpect(status().isNoContent());
    }

    @Test
    void korrigierenUndGenehmigen_verbuchtAusgabeUndInformiertSteuern() throws Exception {
        var id = vorschlag("h1", "Apotheke");
        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].vollstaendig").value(false))
                .andExpect(jsonPath("$[0].moeglichesDuplikat").value(false))
                .andExpect(jsonPath("$[0].kategorieFreitext").value("Gesundheit"));

        mockMvc.perform(post(URL + "/" + id + "/genehmigen")).andExpect(status().isUnprocessableContent());
        assertThat(anzahl("ausgabe")).isZero();

        korrigiere(id);
        var ausgabeId = mockMvc.perform(post(URL + "/" + id + "/genehmigen"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(jdbc.queryForObject("select zahlender from cashcontrol.ausgabe where id = ?", String.class, ausgabeId))
                .isEqualTo("it-p1");
        // Das AusgabeCreatedEvent ist im Modul steuern angekommen
        assertThat(jdbc.queryForObject("select zahlender from cashcontrol.kosten where ausgabe_id = ?", String.class, ausgabeId))
                .isEqualTo("it-p1");
        mockMvc.perform(get(URL + "/" + id))
                .andExpect(jsonPath("$.status").value("GENEHMIGT"))
                .andExpect(jsonPath("$.ausgabeId").value(ausgabeId))
                .andExpect(jsonPath("$.kategorieFreitext").value("Gesundheit"))
                .andExpect(jsonPath("$.moeglichesDuplikat").value(false));
        mockMvc.perform(get(URL)).andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(post(URL + "/" + id + "/genehmigen")).andExpect(status().isConflict());
        mockMvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content(KORREKTUR))
                .andExpect(status().isConflict());
        assertThat(anzahl("ausgabe")).isEqualTo(1);
    }

    @Test
    void ablehnen_verbuchtNichts() throws Exception {
        var id = vorschlag("h1", "Apotheke");

        mockMvc.perform(post(URL + "/" + id + "/ablehnen")).andExpect(status().isNoContent());

        mockMvc.perform(get(URL).param("status", "ABGELEHNT")).andExpect(jsonPath("$.length()").value(1));
        assertThat(anzahl("ausgabe")).isZero();
    }

    @Test
    void unbekannteId_ergibt404() throws Exception {
        mockMvc.perform(get(URL + "/gibts-nicht")).andExpect(status().isNotFound());
        mockMvc.perform(post(URL + "/gibts-nicht/genehmigen")).andExpect(status().isNotFound());
    }

    @Test
    void zuLangerText_ergibt400() throws Exception {
        var id = vorschlag("h1", "Apotheke");

        mockMvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"text\": \"" + "x".repeat(256) + "\" }"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void moeglichesDuplikat_beiOffenemVorschlagUndBeiBestehenderAusgabe() throws Exception {
        var erster = vorschlag("h1", "Apotheke");
        var zweiter = vorschlag("h2", " APOTHEKE");
        var anderer = vorschlag("h3", "Migros");

        assertThat(servicePort.getById(erster).isMoeglichesDuplikat()).isTrue();
        assertThat(servicePort.getById(zweiter).isMoeglichesDuplikat()).isTrue();
        assertThat(servicePort.getById(anderer).isMoeglichesDuplikat()).isFalse();

        korrigiere(erster);
        servicePort.genehmigen(erster);

        // jetzt gegen die verbuchte Ausgabe
        assertThat(servicePort.getById(zweiter).isMoeglichesDuplikat()).isTrue();
    }

    @Test
    void gleichzeitigesGenehmigen_verbuchtNurEinmal() throws Exception {
        var id = vorschlag("h1", "Apotheke");
        korrigiere(id);
        Callable<Boolean> genehmigen = () -> {
            try {
                servicePort.genehmigen(id);
                return true;
            } catch (VorschlagNichtOffenException e) {
                return false;
            }
        };

        try (var executor = Executors.newFixedThreadPool(4)) {
            var resultate = executor.invokeAll(java.util.Collections.nCopies(4, genehmigen));
            int erfolgreich = 0;
            for (var resultat : resultate) {
                if (resultat.get()) {
                    erfolgreich++;
                }
            }
            assertThat(erfolgreich).isEqualTo(1);
        }
        assertThat(anzahl("ausgabe")).isEqualTo(1);
    }
}
