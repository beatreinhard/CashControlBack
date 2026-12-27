package ch.reinhard.cashcontrol.modules.finanzen.adapter.in.scheduler;

import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeVorschlagImportPort;
import ch.reinhard.cashcontrol.modules.finanzen.application.service.ImportLaeuftBereitsException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Liest das Import-Verzeichnis regelmässig ein. Mit {@code cashcontrol.import.aktiv=false}
 * abschaltbar, der manuelle Import über die REST-API funktioniert dann weiterhin.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "cashcontrol.import.aktiv", havingValue = "true")
public class AusgabeVorschlagImportScheduler {

    private final AusgabeVorschlagImportPort importPort;
    private final Duration mindestalter;

    public AusgabeVorschlagImportScheduler(
            AusgabeVorschlagImportPort importPort,
            @Value("${cashcontrol.import.mindestalter}") Duration mindestalter) {
        this.importPort = importPort;
        this.mindestalter = mindestalter;
    }

    @Scheduled(cron = "${cashcontrol.import.cron}")
    public void importieren() {
        try {
            importPort.importieren(mindestalter);
        } catch (ImportLaeuftBereitsException e) {
            log.info("Geplanter Import übersprungen: {}", e.getMessage());
        }
        // Andere Exceptions loggt Spring, der nächste Lauf findet trotzdem statt
    }
}
