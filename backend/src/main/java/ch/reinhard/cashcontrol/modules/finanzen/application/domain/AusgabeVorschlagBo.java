package ch.reinhard.cashcontrol.modules.finanzen.application.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@Accessors(chain = true)
@NoArgsConstructor
@AllArgsConstructor
public class AusgabeVorschlagBo {
    private String id;
    private LocalDate datum;
    private String zahlender; // ID der Person
    private String text;
    private AusgabeKategorieBo kategorie;
    private String empfaenger;
    private BigDecimal betrag;

    private String kategorieFreitext; // Originalwert aus der Datei
    private String zahlenderFreitext; // Originalwert aus der Datei

    private String ausgabeId; // This field will hold the ID of the created AusgabeBo after approval
    private AusgabeVorschlagStatusBo status;  // This field will hold the status of the Vorschlag (e.g., OFFEN, GENEHMIGT, ABGELEHNT)
    private String contentHash; // This field will hold the hash of the content for integrity check
    private String dateiname; // Name der importierten Datei, für die Nachvollziehbarkeit
    private LocalDateTime importiertAm; // This field will hold the timestamp when the Vorschlag was imported
    private LocalDateTime bearbeitetAm; // Zeitpunkt der letzten Korrektur, Genehmigung oder Ablehnung


    private boolean moeglichesDuplikat; // wird beim Lesen berechnet, nicht gespeichert

    /** Übernimmt die fachlichen Felder. Leere Felder sind erlaubt, der Vorschlag bleibt dann unvollständig. */
    public void korrigieren(AusgabeVorschlagBo korrektur) {
        pruefeOffen();
        this.datum = korrektur.datum;
        this.zahlender = korrektur.zahlender;
        this.empfaenger = korrektur.empfaenger;
        this.kategorie = korrektur.kategorie;
        this.text = korrektur.text;
        this.betrag = korrektur.betrag;
        this.bearbeitetAm = LocalDateTime.now();
    }

    public void genehmigen(String ausgabeId) {
        pruefeGenehmigbar();
        this.ausgabeId = ausgabeId;
        this.status = AusgabeVorschlagStatusBo.GENEHMIGT;
        this.bearbeitetAm = LocalDateTime.now();
    }

    public void ablehnen() {
        pruefeOffen();
        this.status = AusgabeVorschlagStatusBo.ABGELEHNT;
        this.bearbeitetAm = LocalDateTime.now();
    }

    /**
     * @throws VorschlagNichtOffenException     wenn der Vorschlag bereits genehmigt oder abgelehnt ist
     * @throws VorschlagUnvollstaendigException wenn Pflichtfelder fehlen
     */
    public void pruefeGenehmigbar() {
        pruefeOffen();
        pruefeVollstaendig();
    }

    /** Ein leerer Text ist wie bei der manuellen Erfassung erlaubt, ein fehlender ({@code null}) nicht. */
    public boolean isVollstaendig() {
        return datum != null && text != null && kategorie != null
                && empfaenger != null && !empfaenger.isBlank() && betrag != null;
    }

    private void pruefeOffen() {
        if (status != AusgabeVorschlagStatusBo.OFFEN) {
            throw new VorschlagNichtOffenException(status);
        }
    }

    private void pruefeVollstaendig() {
        if (!isVollstaendig()) {
            throw new VorschlagUnvollstaendigException();
        }
    }

    public AusgabeBo toAusgabeBo() {
        return new AusgabeBo()
                .setDatum(this.datum)
                .setZahlender(this.zahlender)
                .setText(this.text)
                .setKategorie(this.kategorie)
                .setEmpfaenger(this.empfaenger)
                .setBetrag(this.betrag);
    }
}
