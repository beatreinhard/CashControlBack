package ch.reinhard.cashcontrol.modules.finanzen.application.port.in;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.ImportResultatBo;

import java.time.Duration;

public interface AusgabeVorschlagImportPort {
    /**
     * @param mindestalter Jünger geänderte Dokumente bleiben bis zum nächsten Lauf liegen, weil sie
     *                     vielleicht noch geschrieben werden. {@link Duration#ZERO} liest alle ein.
     */
    ImportResultatBo importieren(Duration mindestalter);
}
