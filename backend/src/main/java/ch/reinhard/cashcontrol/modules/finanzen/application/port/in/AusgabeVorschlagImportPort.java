package ch.reinhard.cashcontrol.modules.finanzen.application.port.in;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.ImportResultatBo;

public interface AusgabeVorschlagImportPort {
    ImportResultatBo importieren();
}
