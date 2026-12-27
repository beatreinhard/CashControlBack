package ch.reinhard.cashcontrol.modules.finanzen.application.domain;

/**
 * Dem Vorschlag fehlen Pflichtfelder für die Verbuchung.
 */
public class VorschlagUnvollstaendigException extends RuntimeException {

    public VorschlagUnvollstaendigException() {
        super("Der Vorschlag ist unvollständig. Datum, Empfänger, Kategorie, Text und Betrag sind erforderlich");
    }
}
