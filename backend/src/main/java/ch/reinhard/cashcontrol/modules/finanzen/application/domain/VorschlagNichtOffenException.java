package ch.reinhard.cashcontrol.modules.finanzen.application.domain;

/**
 * Korrigieren, Genehmigen und Ablehnen sind nur im Status {@code OFFEN} erlaubt.
 */
public class VorschlagNichtOffenException extends RuntimeException {

    public VorschlagNichtOffenException(AusgabeVorschlagStatusBo status) {
        super("Der Vorschlag ist nicht mehr offen (Status " + status + ")");
    }
}
