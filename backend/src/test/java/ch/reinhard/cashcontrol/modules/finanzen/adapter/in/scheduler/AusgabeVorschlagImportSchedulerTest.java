package ch.reinhard.cashcontrol.modules.finanzen.adapter.in.scheduler;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.ImportResultatBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.service.ImportLaeuftBereitsException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class AusgabeVorschlagImportSchedulerTest {

    @Test
    void importiertMitMindestalter() {
        List<Duration> aufrufe = new ArrayList<>();
        var scheduler = new AusgabeVorschlagImportScheduler(mindestalter -> {
            aufrufe.add(mindestalter);
            return new ImportResultatBo(0, 0, 0);
        }, Duration.ofMinutes(1));

        scheduler.importieren();

        assertThat(aufrufe).containsExactly(Duration.ofMinutes(1));
    }

    @Test
    void laufenderImport_istKeinFehler() {
        var scheduler = new AusgabeVorschlagImportScheduler(mindestalter -> {
            throw new ImportLaeuftBereitsException();
        }, Duration.ofMinutes(1));

        assertThatCode(scheduler::importieren).doesNotThrowAnyException();
    }
}
