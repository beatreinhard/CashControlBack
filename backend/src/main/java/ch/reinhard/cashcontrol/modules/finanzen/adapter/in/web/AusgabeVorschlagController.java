package ch.reinhard.cashcontrol.modules.finanzen.adapter.in.web;

import ch.reinhard.cashcontrol.modules.finanzen.application.port.in.AusgabeVorschlagImportPort;
import ch.reinhard.cashcontrol.openapi.api.AusgabeVorschlagControllerApi;
import ch.reinhard.cashcontrol.openapi.model.ImportResultatDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import static ch.reinhard.cashcontrol.modules.finanzen.adapter.in.web.AusgabeVorschlagWebMapper.toImportResultatDto;

@RequiredArgsConstructor
@RestController
public class AusgabeVorschlagController implements AusgabeVorschlagControllerApi {

    private final AusgabeVorschlagImportPort importPort;

    @Override
    public ResponseEntity<ImportResultatDto> importAusgabeVorschlag() {
        // Läuft bereits ein Import, wirft der Service eine ImportLaeuftBereitsException → 409 (DefaultExceptionHandler)
        return ResponseEntity.ok(toImportResultatDto(importPort.importieren()));
    }
}
