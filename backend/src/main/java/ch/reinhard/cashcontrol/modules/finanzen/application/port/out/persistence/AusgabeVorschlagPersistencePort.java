package ch.reinhard.cashcontrol.modules.finanzen.application.port.out.persistence;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;

import java.util.List;
import java.util.Set;

public interface AusgabeVorschlagPersistencePort {

    AusgabeVorschlagBo getById(String id);

    /**
     * Wie {@link #getById}, sperrt den Vorschlag aber bis zum Ende der Transaktion. So führt ein
     * gleichzeitiges Genehmigen (z.B. Doppelklick) nicht zu zwei Ausgaben.
     */
    AusgabeVorschlagBo getByIdForUpdate(String id);
    List<AusgabeVorschlagBo> getAll(AusgabeVorschlagStatusBo status);
    boolean existiertContentHash(String contentHash);
    String createAusgabeVorschlag(AusgabeVorschlagBo source);
    void updateAusgabeVorschlag(AusgabeVorschlagBo source);

    /**
     * IDs der offenen Vorschläge, zu denen es eine Ausgabe oder einen anderen offenen Vorschlag
     * mit gleichem Datum, Betrag und Empfänger gibt.
     */
    Set<String> findMoeglicheDuplikate();

}
