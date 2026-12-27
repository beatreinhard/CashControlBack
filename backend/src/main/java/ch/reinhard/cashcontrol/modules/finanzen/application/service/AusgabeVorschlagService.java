package ch.reinhard.cashcontrol.modules.finanzen.application.service;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeServicePort;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeVorschlagServicePort;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.persistence.AusgabeVorschlagPersistencePort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Service
public class AusgabeVorschlagService implements AusgabeVorschlagServicePort {

    private final AusgabeVorschlagPersistencePort persistencePort;
    private final AusgabeServicePort ausgabeServicePort;

    @Override
    @Transactional(readOnly = true)
    public List<AusgabeVorschlagBo> getAll(AusgabeVorschlagStatusBo status) {
        var vorschlaege = persistencePort.getAll(status);
        markiereMoeglicheDuplikate(vorschlaege);
        return vorschlaege;
    }

    @Override
    @Transactional(readOnly = true)
    public AusgabeVorschlagBo getById(String id) {
        var vorschlag = persistencePort.getById(id);
        markiereMoeglicheDuplikate(List.of(vorschlag));
        return vorschlag;
    }

    @Override
    @Transactional
    public void korrigieren(AusgabeVorschlagBo korrektur) {
        var vorschlag = persistencePort.getByIdForUpdate(korrektur.getId());
        vorschlag.korrigieren(korrektur);
        persistencePort.updateAusgabeVorschlag(vorschlag);
    }

    /**
     * Verbucht bewusst über den {@link AusgabeServicePort}: Nur so wird das AusgabeCreatedEvent
     * ausgelöst, auf das das Modul steuern reagiert.
     */
    @Override
    @Transactional
    public String genehmigen(String id) {
        var vorschlag = persistencePort.getByIdForUpdate(id);
        vorschlag.pruefeGenehmigbar();
        var ausgabeId = ausgabeServicePort.createAusgabe(vorschlag.toAusgabeBo());
        vorschlag.genehmigen(ausgabeId);
        persistencePort.updateAusgabeVorschlag(vorschlag);
        return ausgabeId;
    }

    @Override
    @Transactional
    public void ablehnen(String id) {
        var vorschlag = persistencePort.getByIdForUpdate(id);
        vorschlag.ablehnen();
        persistencePort.updateAusgabeVorschlag(vorschlag);
    }

    private void markiereMoeglicheDuplikate(List<AusgabeVorschlagBo> vorschlaege) {
        var duplikate = persistencePort.findMoeglicheDuplikate();
        vorschlaege.forEach(vorschlag -> vorschlag.setMoeglichesDuplikat(duplikate.contains(vorschlag.getId())));
    }
}
