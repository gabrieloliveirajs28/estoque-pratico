package br.com.resgatepratico.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import br.com.resgatepratico.dto.DevolucaoResponse;
import br.com.resgatepratico.dto.EmprestimoResumo;
import br.com.resgatepratico.dto.RegistrarDevolucaoRequest;
import br.com.resgatepratico.service.EmprestimoService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/emprestimos")
public class EmprestimoController {

    private final EmprestimoService servico;

    public EmprestimoController(EmprestimoService servico) {
        this.servico = servico;
    }

    @GetMapping
    public List<EmprestimoResumo> listar(Authentication autenticacao) {
        return servico.listar(autenticacao.getName());
    }

    @PostMapping("/{id}/devolucoes")
    @ResponseStatus(HttpStatus.CREATED)
    public DevolucaoResponse devolver(@PathVariable Long id, @Valid @RequestBody RegistrarDevolucaoRequest dados,
            Authentication autenticacao) {
        return servico.devolver(id, dados.quantidade(), autenticacao.getName());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail erroDeEmprestimo(ResponseStatusException falha) {
        return ProblemDetail.forStatusAndDetail(falha.getStatusCode(), falha.getReason());
    }
}
