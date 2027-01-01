package ch.reinhard.cashcontrol.modules.finanzen.application.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PersonBoTest {

    private final PersonBo person = new PersonBo().setVorname("Jürg").setName("Müller-Muster");

    @ParameterizedTest
    @ValueSource(strings = {
            "Jürg Müller-Muster",
            "Müller-Muster Jürg",
            "Müller-Muster, Jürg",
            "  JÜRG   MÜLLER MUSTER ",
            "Juerg Mueller-Muster",
            "Ju\u0308rg Mu\u0308ller-Muster", // zerlegte Umlaute, wie sie in PDF-Texten vorkommen
            "Herr Jürg Müller-Muster",
            "Hr. Jürg Müller-Muster"
    })
    void heisst_erkenntSchreibweisen(String freitext) {
        assertThat(person.heisst(freitext)).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
            "",
            " ",
            "Herr",
            "Jürg",
            "Müller-Muster",
            "J. Müller-Muster",
            "Jürg Müller",
            "Jürg und Anna Müller-Muster",
            "Anna Müller-Muster"
    })
    void heisst_verlangtVorUndNachname(String freitext) {
        assertThat(person.heisst(freitext)).isFalse();
    }

    @Test
    void heisst_ohneVollstaendigenNamen_passtNie() {
        assertThat(new PersonBo().setName("Muster").heisst("Muster")).isFalse();
        assertThat(new PersonBo().setName("Muster").setVorname(" ").heisst("Muster")).isFalse();
    }
}
