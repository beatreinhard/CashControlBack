package ch.reinhard.cashcontrol.modules.finanzen.application.service;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;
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

    @Override
    @Transactional(readOnly = true)
    public List<AusgabeVorschlagBo> getAll(AusgabeVorschlagStatusBo status) {
        return persistencePort.getAll(status);
    }

    @Override
    @Transactional(readOnly = true)
    public AusgabeVorschlagBo getById(String id) {
        return persistencePort.getById(id);
    }
}
