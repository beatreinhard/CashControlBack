package ch.reinhard.cashcontrol.modules.finanzen.adapter.out.persistence.ausgabevorschlag;

import ch.reinhard.cashcontrol.core.persistence.IdGenerator;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.out.persistence.AusgabeVorschlagPersistencePort;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

import static ch.reinhard.cashcontrol.core.service.EnumMapper.convert;
import static ch.reinhard.cashcontrol.modules.finanzen.adapter.out.persistence.ausgabevorschlag.AusgabeVorschlagPersistenceMapper.*;

@Component
@RequiredArgsConstructor
public class AusgabeVorschlagPersistenceAdapter implements AusgabeVorschlagPersistencePort {

    private final AusgabeVorschlagJpaRepository repository;

    @Override
    public AusgabeVorschlagBo getById(String id) {
        return toAusgabeVorschlagBo(repository.findById(id).orElseThrow(() -> nichtGefunden(id)));
    }

    @Override
    public AusgabeVorschlagBo getByIdForUpdate(String id) {
        return toAusgabeVorschlagBo(repository.findByIdForUpdate(id).orElseThrow(() -> nichtGefunden(id)));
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

    @Override
    public void updateAusgabeVorschlag(AusgabeVorschlagBo source) {
        var entity = repository.findById(source.getId()).orElseThrow(() -> nichtGefunden(source.getId()));
        entity.update(toAusgabeVorschlag(source));
        repository.save(entity);
    }

    @Override
    public Set<String> findMoeglicheDuplikate() {
        return repository.findMoeglicheDuplikate();
    }

    private static EntityNotFoundException nichtGefunden(String id) {
        return new EntityNotFoundException("Ausgabe-Vorschlag nicht gefunden mit ID=" + id);
    }
}
