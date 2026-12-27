package ch.reinhard.cashcontrol.modules.finanzen.application.service;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeVorschlagServicePort;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AusgabeVorschlagService implements AusgabeVorschlagServicePort {

    @Override
    public List<AusgabeVorschlagBo> getAllAusgabeVorschlag() {
        // TODO Implement the logic to retrieve all AusgabeVorschlagBo
        return List.of();
    }
}
