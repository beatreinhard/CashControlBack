package ch.reinhard.cashcontrol.modules.finanzen.application.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AusgabeVorschlagBoTest {

    private static AusgabeVorschlagBo vollstaendig() {
        return new AusgabeVorschlagBo()
                .setStatus(AusgabeVorschlagStatusBo.OFFEN)
                .setDatum(LocalDate.of(2026, 10, 26))
                .setEmpfaenger("SERAFE AG")
                .setKategorie(AusgabeKategorieBo.KOMMUNIKATION_MEDIEN)
                .setText("")
                .setBetrag(new BigDecimal("321.60"));
    }

    @Test
    void genehmigen_setztStatusUndAusgabeId() {
        var vorschlag = vollstaendig();

        vorschlag.genehmigen("a1");

        assertThat(vorschlag.getStatus()).isEqualTo(AusgabeVorschlagStatusBo.GENEHMIGT);
        assertThat(vorschlag.getAusgabeId()).isEqualTo("a1");
        assertThat(vorschlag.getBearbeitetAm()).isNotNull();
    }

    @Test
    void genehmigen_unvollstaendig_wirftException() {
        assertThatThrownBy(() -> vollstaendig().setKategorie(null).genehmigen("a1"))
                .isInstanceOf(VorschlagUnvollstaendigException.class);
        assertThatThrownBy(() -> vollstaendig().setEmpfaenger(" ").genehmigen("a1"))
                .isInstanceOf(VorschlagUnvollstaendigException.class);
    }

    @Test
    void ablehnen_gehtAuchUnvollstaendig() {
        var vorschlag = vollstaendig().setBetrag(null);

        vorschlag.ablehnen();

        assertThat(vorschlag.getStatus()).isEqualTo(AusgabeVorschlagStatusBo.ABGELEHNT);
    }

    @ParameterizedTest
    @EnumSource(value = AusgabeVorschlagStatusBo.class, names = {"GENEHMIGT", "ABGELEHNT"})
    void nichtMehrOffen_laesstKeineAenderungZu(AusgabeVorschlagStatusBo status) {
        var vorschlag = vollstaendig().setStatus(status);

        assertThatThrownBy(() -> vorschlag.genehmigen("a1")).isInstanceOf(VorschlagNichtOffenException.class);
        assertThatThrownBy(vorschlag::ablehnen).isInstanceOf(VorschlagNichtOffenException.class);
        assertThatThrownBy(() -> vorschlag.korrigieren(vollstaendig())).isInstanceOf(VorschlagNichtOffenException.class);
        assertThat(vorschlag.getStatus()).isEqualTo(status);
    }
}
