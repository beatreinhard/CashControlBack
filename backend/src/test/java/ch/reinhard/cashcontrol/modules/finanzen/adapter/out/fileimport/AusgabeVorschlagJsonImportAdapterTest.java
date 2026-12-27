package ch.reinhard.cashcontrol.modules.finanzen.adapter.out.fileimport;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeKategorieBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.fileimport.ImportDokument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AusgabeVorschlagJsonImportAdapterTest {

    private static final String GUELTIG = """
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
    Path verzeichnis;

    private AusgabeVorschlagJsonImportAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new AusgabeVorschlagJsonImportAdapter(verzeichnis, JsonMapper.builder().build());
    }

    @Test
    void gueltigeDatei_wirdAlsDokumentGeliefertUndBleibtLiegen() throws Exception {
        Files.writeString(verzeichnis.resolve("serafe.json"), GUELTIG);

        var dokumente = adapter.findeNeueDokumente(Duration.ZERO);

        assertThat(dokumente).hasSize(1);
        var dokument = dokumente.getFirst();
        assertThat(dokument.dateiname()).isEqualTo("serafe.json");
        assertThat(dokument.hash()).hasSize(64);
        var vorschlag = dokument.vorschlag();
        assertThat(vorschlag.getDatum()).isEqualTo(LocalDate.of(2026, 10, 26));
        assertThat(vorschlag.getEmpfaenger()).isEqualTo("SERAFE AG");
        assertThat(vorschlag.getKategorieFreitext()).isEqualTo("KOMMUNIKATION_MEDIEN");
        assertThat(vorschlag.getZahlenderFreitext()).isEqualTo("Hans");
        assertThat(vorschlag.getKategorie()).isEqualTo(AusgabeKategorieBo.KOMMUNIKATION_MEDIEN);
        // Die Person wählt der Benutzer im UI
        assertThat(vorschlag.getZahlender()).isNull();
        assertThat(vorschlag.getBetrag()).isEqualByComparingTo(new BigDecimal("321.60"));
        assertThat(vorschlag.getStatus()).isEqualTo(AusgabeVorschlagStatusBo.OFFEN);
        assertThat(vorschlag.getContentHash()).isEqualTo(dokument.hash());
        assertThat(vorschlag.getDateiname()).isEqualTo("serafe.json");
        // Verschoben wird erst durch markiereVerarbeitet, also nach dem Commit
        assertThat(verzeichnis.resolve("serafe.json")).exists();
    }

    @Test
    void markiereVerarbeitet_verschiebtNachVerarbeitet() throws Exception {
        Files.writeString(verzeichnis.resolve("serafe.json"), GUELTIG);
        var dokument = adapter.findeNeueDokumente(Duration.ZERO).getFirst();

        adapter.markiereVerarbeitet(dokument);

        assertThat(verzeichnis.resolve("serafe.json")).doesNotExist();
        assertThat(verzeichnis.resolve("verarbeitet/serafe.json")).exists();
    }

    @Test
    void gleicherInhaltUnterAnderemNamen_ergibtGleichenHash() throws Exception {
        Files.writeString(verzeichnis.resolve("a.json"), GUELTIG);
        Files.writeString(verzeichnis.resolve("b.json"), GUELTIG);

        var dokumente = adapter.findeNeueDokumente(Duration.ZERO);

        assertThat(dokumente).hasSize(2);
        assertThat(dokumente.get(0).hash()).isEqualTo(dokumente.get(1).hash());
    }

    @Test
    void ungueltigesJson_wirdNachFehlerVerschoben() throws Exception {
        Files.writeString(verzeichnis.resolve("kaputt.json"), "{ \"datum\": ");

        assertThat(adapter.findeNeueDokumente(Duration.ZERO)).isEmpty();
        assertThat(verzeichnis.resolve("fehler/kaputt.json")).exists();
    }

    @Test
    void unbekannteKategorie_bleibtLeerUndWirdAlsFreitextGeliefert() throws Exception {
        Files.writeString(verzeichnis.resolve("kategorie.json"), GUELTIG.replace("KOMMUNIKATION_MEDIEN", "Radio/TV"));

        var dokumente = adapter.findeNeueDokumente(Duration.ZERO);

        assertThat(dokumente).hasSize(1);
        assertThat(dokumente.getFirst().vorschlag().getKategorie()).isNull();
        assertThat(dokumente.getFirst().vorschlag().getKategorieFreitext()).isEqualTo("Radio/TV");
        assertThat(verzeichnis.resolve("fehler")).doesNotExist();
    }

    @Test
    void fehlendesVerzeichnis_wirftException() {
        var ohneVerzeichnis = new AusgabeVorschlagJsonImportAdapter(
                verzeichnis.resolve("gibts-nicht"), JsonMapper.builder().build());

        assertThatThrownBy(() -> ohneVerzeichnis.findeNeueDokumente(Duration.ZERO))
                .isInstanceOf(UncheckedIOException.class)
                .hasMessageContaining("gibts-nicht");
    }

    @Test
    void array_wirdNachFehlerVerschoben() throws Exception {
        Files.writeString(verzeichnis.resolve("liste.json"), "[" + GUELTIG + "]");

        assertThat(adapter.findeNeueDokumente(Duration.ZERO)).isEmpty();
        assertThat(verzeichnis.resolve("fehler/liste.json")).exists();
    }

    @Test
    void andereDateien_werdenIgnoriert() throws Exception {
        Files.writeString(verzeichnis.resolve("rechnung.pdf"), "pdf");

        assertThat(adapter.findeNeueDokumente(Duration.ZERO)).isEmpty();
        assertThat(verzeichnis.resolve("rechnung.pdf")).exists();
    }

    @Test
    void gleicherNameImArchiv_wirdNichtUeberschrieben() throws Exception {
        Files.createDirectories(verzeichnis.resolve("verarbeitet"));
        Files.writeString(verzeichnis.resolve("verarbeitet/serafe.json"), "alt");
        Files.writeString(verzeichnis.resolve("serafe.json"), GUELTIG);

        adapter.markiereVerarbeitet(adapter.findeNeueDokumente(Duration.ZERO).getFirst());

        assertThat(Files.readString(verzeichnis.resolve("verarbeitet/serafe.json"))).isEqualTo("alt");
        try (var dateien = Files.list(verzeichnis.resolve("verarbeitet"))) {
            assertThat(dateien.count()).isEqualTo(2);
        }
    }

    @Test
    void ebenGeaenderteDatei_bleibtMitMindestalterLiegen() throws Exception {
        var neu = Files.writeString(verzeichnis.resolve("neu.json"), "{ \"datum\": ");
        var alt = Files.writeString(verzeichnis.resolve("alt.json"), GUELTIG);
        Files.setLastModifiedTime(alt, FileTime.from(Instant.now().minus(Duration.ofMinutes(2))));

        var dokumente = adapter.findeNeueDokumente(Duration.ofMinutes(1));

        assertThat(dokumente).extracting(ImportDokument::dateiname).containsExactly("alt.json");
        assertThat(neu).exists();
        assertThat(verzeichnis.resolve("fehler")).doesNotExist();
    }
}
