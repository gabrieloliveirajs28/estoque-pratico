package br.com.resgatepratico.controller;

import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import br.com.resgatepratico.dto.DashboardResumo;
import br.com.resgatepratico.service.DashboardService;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public DashboardResumo consultar(Authentication autenticacao) {
        return dashboardService.consultar(autenticacao.getName());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail erroDeConsulta(ResponseStatusException falha) {
        return ProblemDetail.forStatusAndDetail(falha.getStatusCode(), "Entre novamente no sistema.");
    }
}
