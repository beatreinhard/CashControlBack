package ch.reinhard.cashcontrol.modules.finanzen.application.port.in;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;

import java.util.List;

public interface AusgabeVorschlagServicePort {
    List<AusgabeVorschlagBo> getAll(AusgabeVorschlagStatusBo status);
    AusgabeVorschlagBo getById(String id);
    void korrigieren(AusgabeVorschlagBo korrektur);

    /**
     * @return ID der neu erstellten Ausgabe
     */
    String genehmigen(String id);
    void ablehnen(String id);
}
