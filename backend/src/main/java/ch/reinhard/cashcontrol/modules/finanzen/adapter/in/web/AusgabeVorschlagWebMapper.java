package ch.reinhard.cashcontrol.modules.finanzen.adapter.in.web;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeKategorieBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.ImportResultatBo;
import ch.reinhard.cashcontrol.openapi.model.*;
import lombok.experimental.UtilityClass;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import static ch.reinhard.cashcontrol.core.service.EnumMapper.convert;

@UtilityClass
class AusgabeVorschlagWebMapper {

    static List<AusgabeVorschlagDto> toAusgabeVorschlagDtoList(List<AusgabeVorschlagBo> source) {
        return source.stream().map(AusgabeVorschlagWebMapper::toAusgabeVorschlagDto).toList();
    }

    static AusgabeVorschlagDto toAusgabeVorschlagDto(AusgabeVorschlagBo source) {
        var target = new AusgabeVorschlagDto();
        target.setId(source.getId());
        target.setStatus(convert(source.getStatus(), AusgabeVorschlagStatusDto.class));
        target.setDatum(source.getDatum());
        target.setZahlender(source.getZahlender());
        target.setEmpfaenger(source.getEmpfaenger());
        target.setKategorie(source.getKategorie() == null
                ? null : convert(source.getKategorie(), AusgabeKategorieDto.class));
        target.setText(source.getText());
        target.setBetrag(source.getBetrag());
        target.setKategorieFreitext(source.getKategorieFreitext());
        target.setZahlenderFreitext(source.getZahlenderFreitext());
        target.setDateiname(source.getDateiname());
        target.setImportiertAm(toOffsetDateTime(source.getImportiertAm()));
        target.setBearbeitetAm(toOffsetDateTime(source.getBearbeitetAm()));
        target.setAusgabeId(source.getAusgabeId());
        target.setVollstaendig(source.isVollstaendig());
        target.setMoeglichesDuplikat(source.isMoeglichesDuplikat());
        return target;
    }

    static AusgabeVorschlagBo toAusgabeVorschlagBo(String id, AusgabeVorschlagKorrekturDto source) {
        return new AusgabeVorschlagBo()
                .setId(id)
                .setDatum(source.getDatum())
                .setZahlender(source.getZahlender())
                .setEmpfaenger(source.getEmpfaenger())
                .setKategorie(source.getKategorie() == null
                        ? null : convert(source.getKategorie(), AusgabeKategorieBo.class))
                .setText(source.getText())
                .setBetrag(source.getBetrag());
    }

    private static OffsetDateTime toOffsetDateTime(LocalDateTime source) {
        return source == null ? null : source.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    static ImportResultatDto toImportResultatDto(ImportResultatBo source) {
        var target = new ImportResultatDto();
        target.setImportiert(source.importiert());
        target.setUebersprungen(source.uebersprungen());
        target.setFehlerhaft(source.fehlerhaft());
        return target;
    }
}
