package ch.reinhard.cashcontrol.modules.finanzen.application.port.out.persistence;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;

import java.util.List;

public interface AusgabeVorschlagPersistencePort {

    AusgabeVorschlagBo getById(String id);
    List<AusgabeVorschlagBo> getAll(AusgabeVorschlagStatusBo status);
    boolean existiertContentHash(String contentHash);
    String createAusgabeVorschlag(AusgabeVorschlagBo source);

}
