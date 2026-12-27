package ch.reinhard.cashcontrol.modules.finanzen.adapter.in.web;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.ImportResultatBo;
import ch.reinhard.cashcontrol.openapi.model.ImportResultatDto;
import lombok.experimental.UtilityClass;

@UtilityClass
class AusgabeVorschlagWebMapper {

    static ImportResultatDto toImportResultatDto(ImportResultatBo source) {
        var target = new ImportResultatDto();
        target.setImportiert(source.importiert());
        target.setUebersprungen(source.uebersprungen());
        target.setFehlerhaft(source.fehlerhaft());
        return target;
    }
}
