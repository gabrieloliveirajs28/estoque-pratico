package br.com.resgatepratico.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import br.com.resgatepratico.dto.MovimentacaoEstoqueRequest;
import br.com.resgatepratico.dto.MovimentacaoEstoqueResponse;
import br.com.resgatepratico.dto.MovimentacaoResumo;
import br.com.resgatepratico.service.MovimentacaoService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/movimentacoes")
public class MovimentacaoController {

    private final MovimentacaoService movimentacaoService;

    public MovimentacaoController(MovimentacaoService movimentacaoService) {
        this.movimentacaoService = movimentacaoService;
    }

    @GetMapping
    public List<MovimentacaoResumo> listar() {
        return movimentacaoService.listar();
    }

    @PostMapping("/entrada")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimentacaoEstoqueResponse registrarEntrada(@Valid @RequestBody MovimentacaoEstoqueRequest dados,
            Authentication autenticacao) {
        return movimentacaoService.registrarEntrada(dados, autenticacao.getName());
    }

    @PostMapping("/saida")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimentacaoEstoqueResponse registrarSaida(@Valid @RequestBody MovimentacaoEstoqueRequest dados,
            Authentication autenticacao) {
        return movimentacaoService.registrarSaida(dados, autenticacao.getName());
    }

    @GetMapping("/saidas")
    public List<MovimentacaoResumo> listarSaidas(Authentication autenticacao) {
        return movimentacaoService.listarSaidas(autenticacao.getName());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail erroDeMovimentacao(ResponseStatusException falha) {
        String mensagem = falha.getReason() == null ? "Entre novamente no sistema." : falha.getReason();
        return ProblemDetail.forStatusAndDetail(falha.getStatusCode(), mensagem);
    }
}
