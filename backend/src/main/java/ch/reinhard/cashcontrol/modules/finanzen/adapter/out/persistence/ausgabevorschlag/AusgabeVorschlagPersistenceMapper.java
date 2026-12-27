package ch.reinhard.cashcontrol.modules.finanzen.adapter.out.persistence.ausgabevorschlag;

import ch.reinhard.cashcontrol.modules.finanzen.adapter.out.persistence.ausgabe.AusgabeKategorie;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeKategorieBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;
import lombok.experimental.UtilityClass;

import java.util.List;

import static ch.reinhard.cashcontrol.core.service.EnumMapper.convert;

@UtilityClass
public class AusgabeVorschlagPersistenceMapper {

    public static AusgabeVorschlagEntity toAusgabeVorschlag(AusgabeVorschlagBo source) {
        return new AusgabeVorschlagEntity(
                source.getId(),
                convert(source.getStatus(), AusgabeVorschlagStatus.class),
                source.getDatum(),
                source.getBetrag(),
                source.getZahlender(),
                source.getEmpfaenger(),
                source.getKategorie() == null ? null : convert(source.getKategorie(), AusgabeKategorie.class),
                source.getText(),
                source.getKategorieFreitext(),
                source.getZahlenderFreitext(),
                source.getDateiname(),
                source.getContentHash(),
                source.getImportiertAm(),
                source.getBearbeitetAm(),
                source.getAusgabeId());
    }

    public static AusgabeVorschlagBo toAusgabeVorschlagBo(AusgabeVorschlagEntity source) {
        return new AusgabeVorschlagBo()
                .setId(source.getId())
                .setStatus(convert(source.getStatus(), AusgabeVorschlagStatusBo.class))
                .setDatum(source.getDatum())
                .setBetrag(source.getBetrag())
                .setZahlender(source.getZahlender())
                .setEmpfaenger(source.getEmpfaenger())
                .setKategorie(toAusgabeKategorieBo(source.getKategorie()))
                .setText(source.getText())
                .setKategorieFreitext(source.getKategorieFreitext())
                .setZahlenderFreitext(source.getZahlenderFreitext())
                .setDateiname(source.getDateiname())
                .setContentHash(source.getContentHash())
                .setImportiertAm(source.getImportiertAm())
                .setBearbeitetAm(source.getBearbeitetAm())
                .setAusgabeId(source.getAusgabeId());
    }

    public static List<AusgabeVorschlagBo> toAusgabeVorschlagBoList(List<AusgabeVorschlagEntity> source) {
        return source.stream().map(AusgabeVorschlagPersistenceMapper::toAusgabeVorschlagBo).toList();
    }

    private static AusgabeKategorieBo toAusgabeKategorieBo(AusgabeKategorie source) {
        return source == null ? null : convert(source, AusgabeKategorieBo.class);
    }
}
