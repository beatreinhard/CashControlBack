package ch.reinhard.cashcontrol.modules.finanzen.application.service;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.ImportResultatBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.fileimport.AusgabeVorschlagQuellePort;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.fileimport.ImportDokument;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AusgabeVorschlagImportServiceTest {

    private static ImportDokument dokument(String dateiname) {
        return new ImportDokument(dateiname, "hash-" + dateiname, new AusgabeVorschlagBo().setDateiname(dateiname));
    }

    @Test
    void gespeicherteDokumente_werdenAlsVerarbeitetMarkiert() {
        var quelle = new FakeQuelle(List.of(dokument("a.json"), dokument("b.json")));
        var service = new AusgabeVorschlagImportService(quelle, new SpeichertImmer());

        var resultat = service.importieren(Duration.ZERO);

        assertThat(quelle.verarbeitet).containsExactly("a.json", "b.json");
        assertThat(resultat).isEqualTo(new ImportResultatBo(2, 0, 0));
    }

    @Test
    void fehlerBeimSpeichern_dateiBleibtLiegenUndAndereLaufenWeiter() {
        var quelle = new FakeQuelle(List.of(dokument("kaputt.json"), dokument("ok.json")));
        var verarbeiter = new ImportDokumentVerarbeiter(null, null) {
            @Override
            public boolean verarbeite(ImportDokument dokument) {
                if (dokument.dateiname().equals("kaputt.json")) {
                    throw new IllegalStateException("DB nicht erreichbar");
                }
                return true;
            }
        };
        var service = new AusgabeVorschlagImportService(quelle, verarbeiter);

        var resultat = service.importieren(Duration.ZERO);

        assertThat(quelle.verarbeitet).containsExactly("ok.json");
        assertThat(resultat).isEqualTo(new ImportResultatBo(1, 0, 1));
    }

    @Test
    void bereitsImportierteDatei_zaehltAlsUebersprungenUndWirdVerschoben() {
        var quelle = new FakeQuelle(List.of(dokument("a.json")));
        var verarbeiter = new ImportDokumentVerarbeiter(null, null) {
            @Override
            public boolean verarbeite(ImportDokument dokument) {
                return false;
            }
        };
        var service = new AusgabeVorschlagImportService(quelle, verarbeiter);

        var resultat = service.importieren(Duration.ZERO);

        assertThat(quelle.verarbeitet).containsExactly("a.json");
        assertThat(resultat).isEqualTo(new ImportResultatBo(0, 1, 0));
    }

    @Test
    void zweiterImportWaehrendLaufendemImport_wirftImportLaeuftBereitsException() {
        var quelle = new FakeQuelle(List.of(dokument("a.json")));
        var service = new AusgabeVorschlagImportService(quelle, new SpeichertImmer());
        List<Throwable> fehler = new ArrayList<>();
        quelle.beimLesen = q -> {
            try {
                service.importieren(Duration.ZERO);
            } catch (ImportLaeuftBereitsException e) {
                fehler.add(e);
            }
        };

        service.importieren(Duration.ZERO);

        assertThat(fehler).hasSize(1);
    }

    @Test
    void nachAbgeschlossenemImport_istNeuerImportMoeglich() {
        var quelle = new FakeQuelle(List.of());
        var service = new AusgabeVorschlagImportService(quelle, new SpeichertImmer());

        service.importieren(Duration.ZERO);
        service.importieren(Duration.ZERO);
    }

    @Test
    void nachFehlerInDerQuelle_wirdDieSperreFreigegeben() {
        var quelle = new FakeQuelle(List.of());
        quelle.beimLesen = q -> {
            throw new IllegalStateException("Quelle kaputt");
        };
        var service = new AusgabeVorschlagImportService(quelle, new SpeichertImmer());

        assertThatThrownBy(() -> service.importieren(Duration.ZERO)).isInstanceOf(IllegalStateException.class);
        quelle.beimLesen = q -> { };
        service.importieren(Duration.ZERO);
    }

    private static final class SpeichertImmer extends ImportDokumentVerarbeiter {
        SpeichertImmer() {
            super(null, null);
        }

        @Override
        public boolean verarbeite(ImportDokument dokument) {
            return true;
        }
    }

    private static final class FakeQuelle implements AusgabeVorschlagQuellePort {
        private final List<ImportDokument> dokumente;
        private final List<String> verarbeitet = new ArrayList<>();
        private Consumer<FakeQuelle> beimLesen = q -> { };

        FakeQuelle(List<ImportDokument> dokumente) {
            this.dokumente = dokumente;
        }

        @Override
        public List<ImportDokument> findeNeueDokumente(Duration mindestalter) {
            beimLesen.accept(this);
            return dokumente;
        }

        @Override
        public void markiereVerarbeitet(ImportDokument dokument) {
            verarbeitet.add(dokument.dateiname());
        }
    }
}
