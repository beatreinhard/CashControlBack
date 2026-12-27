package ch.reinhard.cashcontrol.modules.finanzen.adapter.out.fileimport;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Format einer Ausgabe in den Import-Dateien. Die Kategorie ist ein String und kein Enum,
 * damit ein unbekannter Wert nicht die ganze Datei ungültig macht. Der Zahlende ist nur ein Name.
 */
record AusgabeVorschlagJsonDto(
        LocalDate datum,
        String empfaenger,
        String kategorie,
        String zahlender,
        String text,
        BigDecimal betrag) {
}
