package ch.reinhard.cashcontrol.modules.finanzen.application.domain;

/**
 * Ergebnis eines Imports.
 *
 * @param importiert    neu gespeicherte Vorschläge
 * @param uebersprungen bereits früher importierte Dateien (gleicher Hash)
 * @param fehlerhaft    Dateien, die nicht gespeichert werden konnten. Ungültige Dateien,
 *                      die nach {@code fehler/} verschoben wurden, sind nicht enthalten.
 */
public record ImportResultatBo(int importiert, int uebersprungen, int fehlerhaft) {
}
