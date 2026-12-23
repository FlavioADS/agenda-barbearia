package br.com.flavioads.agendabarbearia.web;

import br.com.flavioads.agendabarbearia.service.AppointmentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(AppointmentService.ConflictException.class)
    public ResponseEntity<ApiDtos.ErrorResponse> conflict(AppointmentService.ConflictException e) {
        var c = e.getConflict();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiDtos.ErrorResponse(
                "Horário já ocupado por " + c.existing().getContact().getName() + ".",
                c.existing().getContact().getName(), c.nextFreeStart()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiDtos.ErrorResponse> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(new ApiDtos.ErrorResponse(e.getMessage(), null, null));
    }
}
