package br.com.resgatepratico.controller;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Profile("render")
@RestController
public class ErroRenderController implements ErrorController {
    @RequestMapping("/error")
    public ResponseEntity<ProblemDetail> erro(HttpServletRequest request) {
        Integer codigo = (Integer) request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = codigo == null ? HttpStatus.NOT_FOUND.value() : codigo;
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ProblemDetail.forStatus(status));
    }
}
