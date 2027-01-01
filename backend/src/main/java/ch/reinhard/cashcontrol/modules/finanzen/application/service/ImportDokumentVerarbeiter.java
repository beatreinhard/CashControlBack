package ch.reinhard.cashcontrol.modules.finanzen.application.service;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.PersonBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.fileimport.ImportDokument;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.persistence.AusgabeVorschlagPersistencePort;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.persistence.PersonPersistencePort;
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
    private final PersonPersistencePort personPersistencePort;

    /**
     * @return {@code true}, wenn der Vorschlag neu gespeichert wurde, {@code false} bei einem Duplikat
     */
    @Transactional
    public boolean verarbeite(ImportDokument dokument) {
        if (persistencePort.existiertContentHash(dokument.hash())) {
            log.info("Datei {} wurde bereits importiert (Hash {})", dokument.dateiname(), dokument.hash());
            return false;
        }
        var vorschlag = dokument.vorschlag();
        vorschlag.setZahlender(findePersonId(vorschlag.getZahlenderFreitext()));
        // Der Unique-Constraint auf content_hash verhindert Duplikate bei parallelen Läufen
        var id = persistencePort.createAusgabeVorschlag(vorschlag);
        log.debug("Vorschlag {} aus Datei {} gespeichert", id, dokument.dateiname());
        return true;
    }

    /**
     * @return ID der Person oder {@code null}, wenn keine oder mehrere Personen so heissen.
     * Dann wählt der Benutzer die Person im UI.
     */
    private String findePersonId(String freitext) {
        if (freitext == null || freitext.isBlank()) {
            return null;
        }
        var treffer = personPersistencePort.getAllPerson().stream()
                .filter(person -> person.heisst(freitext))
                .map(PersonBo::getId)
                .toList();
        return treffer.size() == 1 ? treffer.getFirst() : null;
    }
}
