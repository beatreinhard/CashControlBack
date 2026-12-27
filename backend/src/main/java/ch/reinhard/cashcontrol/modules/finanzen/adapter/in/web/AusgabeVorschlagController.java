package ch.reinhard.cashcontrol.modules.finanzen.adapter.in.web;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.AusgabeVorschlagStatusBo;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeVorschlagImportPort;
import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeVorschlagServicePort;
import ch.reinhard.cashcontrol.openapi.api.AusgabeVorschlagControllerApi;
import ch.reinhard.cashcontrol.openapi.model.AusgabeVorschlagDto;
import ch.reinhard.cashcontrol.openapi.model.AusgabeVorschlagKorrekturDto;
import ch.reinhard.cashcontrol.openapi.model.AusgabeVorschlagStatusDto;
import ch.reinhard.cashcontrol.openapi.model.ImportResultatDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

import static ch.reinhard.cashcontrol.core.service.EnumMapper.convert;
import static ch.reinhard.cashcontrol.modules.finanzen.adapter.in.web.AusgabeVorschlagWebMapper.*;

/**
 * Fachliche Fehler (nicht gefunden, nicht mehr offen, unvollständig, Import läuft bereits)
 * übersetzt der DefaultExceptionHandler in den passenden HTTP-Status.
 */
@RequiredArgsConstructor
@RestController
public class AusgabeVorschlagController implements AusgabeVorschlagControllerApi {

    private final AusgabeVorschlagImportPort importPort;
    private final AusgabeVorschlagServicePort servicePort;

    @Override
    public ResponseEntity<List<AusgabeVorschlagDto>> getAllAusgabeVorschlag(AusgabeVorschlagStatusDto status) {
        var vorschlaege = servicePort.getAll(convert(status, AusgabeVorschlagStatusBo.class));
        return ResponseEntity.ok(toAusgabeVorschlagDtoList(vorschlaege));
    }

    @Override
    public ResponseEntity<AusgabeVorschlagDto> getAusgabeVorschlagById(String id) {
        return ResponseEntity.ok(toAusgabeVorschlagDto(servicePort.getById(id)));
    }

    @Override
    public ResponseEntity<Void> updateAusgabeVorschlag(String id, AusgabeVorschlagKorrekturDto korrekturDto) {
        servicePort.korrigieren(toAusgabeVorschlagBo(id, korrekturDto));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<String> genehmigenAusgabeVorschlag(String id) {
        return ResponseEntity.ok(servicePort.genehmigen(id));
    }

    @Override
    public ResponseEntity<Void> ablehnenAusgabeVorschlag(String id) {
        servicePort.ablehnen(id);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<ImportResultatDto> importAusgabeVorschlag() {
        // Der Benutzer löst den Import bewusst aus, darum auch ganz neue Dateien einlesen
        return ResponseEntity.ok(toImportResultatDto(importPort.importieren(Duration.ZERO)));
    }
}
