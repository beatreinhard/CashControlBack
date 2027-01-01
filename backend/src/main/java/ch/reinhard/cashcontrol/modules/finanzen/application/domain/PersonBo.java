package ch.reinhard.cashcontrol.modules.finanzen.application.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Locale;

@Getter
@Setter
@Accessors(chain = true)
@NoArgsConstructor
@AllArgsConstructor
public class PersonBo {
    private String id;
    private String name;
    private String vorname;
    private LocalDate geburtsdatum;
    private String ahvnummer;

    /**
     * Prüft, ob ein frei geschriebener Name (z.B. von einem Beleg) diese Person bezeichnet.
     * Vor- und Nachname müssen beide vollständig vorkommen, die Reihenfolge ist egal.
     * Gross-/Kleinschreibung, Satzzeichen, Umlaut-Schreibweise und eine Anrede spielen keine Rolle.
     */
    public boolean heisst(String freitext) {
        var gesucht = normalisiere(freitext).replaceFirst("^(herrn?|frau|hr|fr) ", "");
        var normVorname = normalisiere(vorname);
        var normName = normalisiere(name);
        if (normVorname.isEmpty() || normName.isEmpty()) {
            return false;
        }
        return gesucht.equals(normVorname + " " + normName) || gesucht.equals(normName + " " + normVorname);
    }

    private static String normalisiere(String wert) {
        if (wert == null) {
            return "";
        }
        // Zuerst NFC, damit auch zerlegte Umlaute (u + Trema) als ein Zeichen ersetzt werden
        var umlauteErsetzt = Normalizer.normalize(wert, Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT)
                .replace("ä", "ae")
                .replace("ö", "oe")
                .replace("ü", "ue")
                .replace("ß", "ss");
        return Normalizer.normalize(umlauteErsetzt, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "") // übrige Akzente, z.B. é -> e
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .strip();
    }
}
