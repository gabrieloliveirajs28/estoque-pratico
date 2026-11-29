package br.com.resgatepratico.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.resgatepratico.dto.CriarUsuarioRequest;
import br.com.resgatepratico.dto.UsuarioResumo;
import br.com.resgatepratico.service.UsuarioService;
import br.com.resgatepratico.config.UsuarioAutenticado;
import br.com.resgatepratico.dto.AtualizarUsuarioRequest;
import br.com.resgatepratico.dto.SituacaoUsuarioRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    public List<UsuarioResumo> listar() {
        return usuarioService.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResumo criar(@Valid @RequestBody CriarUsuarioRequest dados) {
        return usuarioService.criar(dados);
    }

    @PutMapping("/{id}")
    public UsuarioResumo atualizar(@PathVariable Long id, @Valid @RequestBody AtualizarUsuarioRequest dados,
            Authentication autenticacao, HttpServletRequest requisicao, HttpServletResponse resposta) {
        UsuarioResumo salvo = usuarioService.atualizar(id, dados, autenticacao.getName());
        if (autenticacao.getPrincipal() instanceof UsuarioAutenticado acesso && id.equals(acesso.getId())
                && !salvo.email().equals(autenticacao.getName())) {
            new SecurityContextLogoutHandler().logout(requisicao, resposta, autenticacao);
        }
        return salvo;
    }

    @PutMapping("/{id}/situacao")
    public UsuarioResumo definirAtivo(@PathVariable Long id, @Valid @RequestBody SituacaoUsuarioRequest dados,
            Authentication autenticacao) {
        return usuarioService.definirAtivo(id, dados.ativo(), autenticacao.getName());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail erroDeUsuario(ResponseStatusException falha) {
        return ProblemDetail.forStatusAndDetail(falha.getStatusCode(), falha.getReason());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail conflitoDeCadastro() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Não foi possível salvar a conta. Confira se o e-mail já está em uso.");
    }
}
