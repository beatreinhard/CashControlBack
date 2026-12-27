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


    public void genehmigen() {
        // TODO Implement the logic to approve the Vorschlag
    }

    public void ablehnen() {
        // TODO Implement the logic to reject the Vorschlag
    }

    public boolean isVollstaendig() {
        return datum != null && text != null && kategorie != null && empfaenger != null && betrag != null;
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
