package ch.reinhard.cashcontrol.modules.finanzen.adapter.out.fileimport;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Format einer Ausgabe in den Import-Dateien. Kategorie und Zahlender sind Freitext.
 */
record AusgabeVorschlagJsonDto(
        LocalDate datum,
        String empfaenger,
        String kategorie,
        String zahlender,
        String text,
        BigDecimal betrag) {
}
