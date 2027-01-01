package ch.reinhard.cashcontrol.modules.finanzen.application.service;

import ch.reinhard.cashcontrol.PostgreSQLContainerInitializer;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeKategorieBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.ImportResultatBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeVorschlagImportPort;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeVorschlagServicePort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ContextConfiguration(initializers = PostgreSQLContainerInitializer.class)
class AusgabeVorschlagImportIT {

    private static final String SERAFE = """
            {
              "datum": "2026-10-26",
              "empfaenger": "SERAFE AG",
              "kategorie": "KOMMUNIKATION_MEDIEN",
              "zahlender": "Hans",
              "text": "Radio- und Fernsehabgabe",
              "betrag": 321.60
            }
            """;

    @TempDir
    static Path verzeichnis;

    @DynamicPropertySource
    static void importVerzeichnis(DynamicPropertyRegistry registry) {
        registry.add("cashcontrol.import.verzeichnis", () -> verzeichnis.toString());
    }

    @Autowired
    private AusgabeVorschlagImportPort importPort;

    @Autowired
    private AusgabeVorschlagServicePort servicePort;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void aufraeumen() {
        jdbc.update("delete from cashcontrol.ausgabe_vorschlag");
        jdbc.update("delete from cashcontrol.person where id like 'import-it-%'");
    }

    @Test
    void datei_wirdGespeichertUndVerschoben() throws Exception {
        Files.writeString(verzeichnis.resolve("serafe.json"), SERAFE);

        assertThat(importPort.importieren(Duration.ZERO)).isEqualTo(new ImportResultatBo(1, 0, 0));

        var vorschlaege = servicePort.getAll(AusgabeVorschlagStatusBo.OFFEN);
        assertThat(vorschlaege).hasSize(1);
        var vorschlag = servicePort.getById(vorschlaege.getFirst().getId());
        assertThat(vorschlag.getKategorie()).isEqualTo(AusgabeKategorieBo.KOMMUNIKATION_MEDIEN);
        assertThat(vorschlag.getZahlender()).isNull();
        assertThat(vorschlag.getKategorieFreitext()).isEqualTo("KOMMUNIKATION_MEDIEN");
        assertThat(vorschlag.getZahlenderFreitext()).isEqualTo("Hans");
        assertThat(vorschlag.getBetrag()).isEqualByComparingTo("321.60");
        assertThat(vorschlag.getDateiname()).isEqualTo("serafe.json");
        assertThat(vorschlag.getImportiertAm()).isNotNull();
        assertThat(vorschlag.isVollstaendig()).isTrue();
        assertThat(verzeichnis.resolve("serafe.json")).doesNotExist();
        assertThat(servicePort.getAll(AusgabeVorschlagStatusBo.GENEHMIGT)).isEmpty();
    }

    @Test
    void zahlender_wirdBeiEindeutigemNamenVorerfasst() throws Exception {
        personErfassen("import-it-1", "Importtest", "Jürg");
        personErfassen("import-it-2", "Importtest", "Anna");

        var vorschlag = importiereMitZahlender("Herr Juerg Importtest");

        assertThat(vorschlag.getZahlender()).isEqualTo("import-it-1");
        assertThat(vorschlag.getZahlenderFreitext()).isEqualTo("Herr Juerg Importtest");
    }

    @Test
    void zahlender_bleibtBeiMehrerenTreffernLeer() throws Exception {
        personErfassen("import-it-1", "Importtest", "Jürg");
        personErfassen("import-it-2", "Importtest", "Jürg");

        assertThat(importiereMitZahlender("Jürg Importtest").getZahlender()).isNull();
    }

    private void personErfassen(String id, String name, String vorname) {
        jdbc.update("insert into cashcontrol.person (id, name, vorname, geburtsdatum) values (?, ?, ?, date '1980-01-01')",
                id, name, vorname);
    }

    private AusgabeVorschlagBo importiereMitZahlender(String zahlender) throws Exception {
        Files.writeString(verzeichnis.resolve("zahlender.json"), "{ \"zahlender\": \"" + zahlender + "\" }");
        assertThat(importPort.importieren(Duration.ZERO)).isEqualTo(new ImportResultatBo(1, 0, 0));
        return servicePort.getById(servicePort.getAll(AusgabeVorschlagStatusBo.OFFEN).getFirst().getId());
    }

    @Test
    void gleicherInhalt_wirdNurEinmalGespeichert() throws Exception {
        Files.writeString(verzeichnis.resolve("a.json"), SERAFE);
        Files.writeString(verzeichnis.resolve("b.json"), SERAFE);
        assertThat(importPort.importieren(Duration.ZERO)).isEqualTo(new ImportResultatBo(1, 1, 0));

        Files.writeString(verzeichnis.resolve("c.json"), SERAFE);
        assertThat(importPort.importieren(Duration.ZERO)).isEqualTo(new ImportResultatBo(0, 1, 0));

        assertThat(servicePort.getAll(AusgabeVorschlagStatusBo.OFFEN)).hasSize(1);
    }

    @Test
    void unvollstaendigerVorschlag_wirdGespeichert() throws Exception {
        Files.writeString(verzeichnis.resolve("leer.json"), "{ \"kategorie\": \"Unbekannt\" }");

        assertThat(importPort.importieren(Duration.ZERO)).isEqualTo(new ImportResultatBo(1, 0, 0));

        var vorschlag = servicePort.getAll(AusgabeVorschlagStatusBo.OFFEN).getFirst();
        assertThat(vorschlag.getKategorie()).isNull();
        assertThat(vorschlag.getKategorieFreitext()).isEqualTo("Unbekannt");
        assertThat(vorschlag.isVollstaendig()).isFalse();
    }
}
