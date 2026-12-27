package ch.reinhard.cashcontrol.modules.finanzen.application.service;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.ImportResultatBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeVorschlagImportPort;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.fileimport.AusgabeVorschlagQuellePort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@RequiredArgsConstructor
@Service
public class AusgabeVorschlagImportService implements AusgabeVorschlagImportPort {

    private final AusgabeVorschlagQuellePort quellePort;
    private final ImportDokumentVerarbeiter verarbeiter; // andere Bean, damit @Transactional über den Proxy greift
    private final AtomicBoolean importLaeuft = new AtomicBoolean(false);

    /**
     * Bewusst ohne {@code @Transactional}: Jede Datei läuft in einer eigenen Transaktion
     * ({@link ImportDokumentVerarbeiter#verarbeite}) und wird erst nach deren Commit verschoben.
     *
     * @throws ImportLaeuftBereitsException wenn bereits ein Import läuft
     */
    @Override
    public ImportResultatBo importieren(Duration mindestalter) {
        if (!importLaeuft.compareAndSet(false, true)) {
            throw new ImportLaeuftBereitsException();
        }
        try {
            int importiert = 0;
            int uebersprungen = 0;
            int fehlerhaft = 0;
            for (var dokument : quellePort.findeNeueDokumente(mindestalter)) {
                try {
                    boolean neu = verarbeiter.verarbeite(dokument); // Commit ist hier bereits erfolgt
                    quellePort.markiereVerarbeitet(dokument);
                    if (neu) {
                        importiert++;
                    } else {
                        uebersprungen++;
                    }
                } catch (RuntimeException e) {
                    // Rollback ist erfolgt, die Datei bleibt liegen und wird beim nächsten Lauf erneut versucht
                    log.error("Datei {} konnte nicht gespeichert werden", dokument.dateiname(), e);
                    fehlerhaft++;
                }
            }
            log.info("Import Ausgabe-Vorschläge abgeschlossen: importiert={}, übersprungen={}, fehlerhaft={}",
                    importiert, uebersprungen, fehlerhaft);
            return new ImportResultatBo(importiert, uebersprungen, fehlerhaft);
        } finally {
            importLaeuft.set(false);
        }
    }
}
