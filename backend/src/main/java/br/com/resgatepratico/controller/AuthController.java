package br.com.resgatepratico.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import br.com.resgatepratico.dto.UsuarioResumo;
import br.com.resgatepratico.dto.AlterarSenhaRequest;
import br.com.resgatepratico.repository.UsuarioRepository;
import br.com.resgatepratico.service.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UsuarioRepository usuarioRepository;
    private final UsuarioService usuarioService;

    public AuthController(UsuarioRepository usuarioRepository, UsuarioService usuarioService) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioService = usuarioService;
    }

    @GetMapping("/csrf")
    public CsrfToken csrf(CsrfToken token) {
        return token;
    }

    @GetMapping("/me")
    public UsuarioResumo usuarioAtual(Authentication autenticacao) {
        return usuarioRepository.findByEmail(autenticacao.getName())
                .map(UsuarioResumo::de)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    @PostMapping("/senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void alterarSenha(@Valid @RequestBody AlterarSenhaRequest dados,
            Authentication autenticacao, HttpServletRequest requisicao, HttpServletResponse resposta) {
        usuarioService.alterarSenha(autenticacao.getName(), dados);
        new SecurityContextLogoutHandler().logout(requisicao, resposta, autenticacao);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail erroDeAutenticacao(ResponseStatusException falha) {
        String mensagem = falha.getReason() == null ? "Entre novamente no sistema." : falha.getReason();
        return ProblemDetail.forStatusAndDetail(falha.getStatusCode(), mensagem);
    }
}
