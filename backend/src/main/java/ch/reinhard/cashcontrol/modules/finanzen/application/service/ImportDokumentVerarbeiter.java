package ch.reinhard.cashcontrol.modules.finanzen.application.service;

import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.fileimport.ImportDokument;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.persistence.AusgabeVorschlagPersistencePort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Speichert ein einzelnes Import-Dokument in einer eigenen Transaktion.
 * <p>
 * Eigene Bean, weil {@code @Transactional} über einen Proxy wirkt: Ein Aufruf aus derselben
 * Klasse ({@code this.verarbeite(...)}) würde am Proxy vorbeigehen und ohne Transaktion laufen.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class ImportDokumentVerarbeiter {

    private final AusgabeVorschlagPersistencePort persistencePort;

    /**
     * @return {@code true}, wenn der Vorschlag neu gespeichert wurde, {@code false} bei einem Duplikat
     */
    @Transactional
    public boolean verarbeite(ImportDokument dokument) {
        if (persistencePort.existiertContentHash(dokument.hash())) {
            log.info("Datei {} wurde bereits importiert (Hash {})", dokument.dateiname(), dokument.hash());
            return false;
        }
        // Der Unique-Constraint auf content_hash verhindert Duplikate bei parallelen Läufen
        var id = persistencePort.createAusgabeVorschlag(dokument.vorschlag());
        log.debug("Vorschlag {} aus Datei {} gespeichert", id, dokument.dateiname());
        return true;
    }
}
