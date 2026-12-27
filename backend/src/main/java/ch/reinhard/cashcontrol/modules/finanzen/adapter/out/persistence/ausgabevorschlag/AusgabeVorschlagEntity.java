package ch.reinhard.cashcontrol.modules.finanzen.adapter.out.persistence.ausgabevorschlag;

import ch.reinhard.cashcontrol.modules.finanzen.adapter.out.persistence.ausgabe.AusgabeKategorie;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Die fachlichen Felder sind bewusst nullable: Ein Vorschlag darf unvollständig sein.
 */
@Entity
@Table(name = "ausgabe_vorschlag", schema = "cashcontrol")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class AusgabeVorschlagEntity {
    @NotNull
    @Id
    private String id;

    @NotNull
    @Enumerated(EnumType.STRING)
    private AusgabeVorschlagStatus status;

    private LocalDate datum;

    private BigDecimal betrag;

    private String zahlender;

    private String empfaenger;

    @Enumerated(EnumType.STRING)
    private AusgabeKategorie kategorie;

    private String text;

    private String kategorieFreitext;

    private String zahlenderFreitext;

    @NotNull
    private String dateiname;

    @NotNull
    private String contentHash;

    @NotNull
    private LocalDateTime importiertAm;

    private LocalDateTime bearbeitetAm;

    private String ausgabeId;

    /** Herkunft (Freitexte, Datei, Hash, Importzeitpunkt) ändert sich nach dem Import nicht mehr. */
    public void update(AusgabeVorschlagEntity source) {
        this.status = source.status;
        this.datum = source.datum;
        this.betrag = source.betrag;
        this.zahlender = source.zahlender;
        this.empfaenger = source.empfaenger;
        this.kategorie = source.kategorie;
        this.text = source.text;
        this.bearbeitetAm = source.bearbeitetAm;
        this.ausgabeId = source.ausgabeId;
    }
}
