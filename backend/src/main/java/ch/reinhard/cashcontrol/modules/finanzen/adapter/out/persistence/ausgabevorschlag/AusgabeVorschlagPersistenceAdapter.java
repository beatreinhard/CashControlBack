package ch.reinhard.cashcontrol.modules.finanzen.adapter.out.persistence.ausgabevorschlag;

import ch.reinhard.cashcontrol.core.persistence.IdGenerator;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.persistence.AusgabeVorschlagPersistencePort;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

import static ch.reinhard.cashcontrol.core.service.EnumMapper.convert;
import static ch.reinhard.cashcontrol.modules.finanzen.adapter.out.persistence.ausgabevorschlag.AusgabeVorschlagPersistenceMapper.*;

@Component
@RequiredArgsConstructor
public class AusgabeVorschlagPersistenceAdapter implements AusgabeVorschlagPersistencePort {

    private final AusgabeVorschlagJpaRepository repository;

    @Override
    public AusgabeVorschlagBo getById(String id) {
        var entity = repository
                .findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Ausgabe-Vorschlag nicht gefunden mit ID=" + id));
        return toAusgabeVorschlagBo(entity);
    }

    @Override
    public List<AusgabeVorschlagBo> getAll(AusgabeVorschlagStatusBo status) {
        return toAusgabeVorschlagBoList(
                repository.findByStatusOrderByImportiertAm(convert(status, AusgabeVorschlagStatus.class)));
    }

    @Override
    public boolean existiertContentHash(String contentHash) {
        return repository.existsByContentHash(contentHash);
    }

    @Override
    public String createAusgabeVorschlag(AusgabeVorschlagBo source) {
        var entity = toAusgabeVorschlag(source);
        entity.setId(IdGenerator.generateId());
        return repository.save(entity).getId();
    }
}
