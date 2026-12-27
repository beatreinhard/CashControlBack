package ch.reinhard.cashcontrol.core.exception;

import ch.reinhard.cashcontrol.modules.finanzen.application.domain.VorschlagNichtOffenException;
import ch.reinhard.cashcontrol.modules.finanzen.application.domain.VorschlagUnvollstaendigException;
import ch.reinhard.cashcontrol.modules.finanzen.application.service.ImportLaeuftBereitsException;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@ControllerAdvice
public class DefaultExceptionHandler extends ResponseEntityExceptionHandler {
    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Object> handleEntityNotFoundException(EntityNotFoundException ex) {
        return new ResponseEntity<>(ex.getMessage(), HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(VorschlagNichtOffenException.class)
    public ResponseEntity<Object> handleVorschlagNichtOffenException(VorschlagNichtOffenException ex) {
        return new ResponseEntity<>(ex.getMessage(), HttpStatus.CONFLICT);
    }

    @ExceptionHandler(VorschlagUnvollstaendigException.class)
    public ResponseEntity<Object> handleVorschlagUnvollstaendigException(VorschlagUnvollstaendigException ex) {
        return new ResponseEntity<>(ex.getMessage(), HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @ExceptionHandler(ImportLaeuftBereitsException.class)
    public ResponseEntity<Object> handleImportLaeuftBereitsException(ImportLaeuftBereitsException ex) {
        return new ResponseEntity<>(ex.getMessage(), HttpStatus.CONFLICT);
    }
}
