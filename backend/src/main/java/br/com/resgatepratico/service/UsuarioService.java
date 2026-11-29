package br.com.resgatepratico.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import br.com.resgatepratico.dto.CriarUsuarioRequest;
import br.com.resgatepratico.dto.AlterarSenhaRequest;
import br.com.resgatepratico.dto.UsuarioResumo;
import br.com.resgatepratico.dto.AtualizarUsuarioRequest;
import br.com.resgatepratico.model.Perfil;
import br.com.resgatepratico.model.Usuario;
import br.com.resgatepratico.repository.UsuarioRepository;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UsuarioResumo> listar() {
        return usuarioRepository.findAll(Sort.by("nome"))
                .stream()
                .map(UsuarioResumo::de)
                .toList();
    }

    @Transactional
    public UsuarioResumo criar(CriarUsuarioRequest dados) {
        String email = dados.email().trim().toLowerCase(Locale.ROOT);
        if (usuarioRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail já cadastrado.");
        }

        Usuario usuario = new Usuario(
                dados.nome().trim(),
                email,
                passwordEncoder.encode(dados.senha()),
                dados.perfil()
        );

        return UsuarioResumo.de(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioResumo atualizar(Long id, AtualizarUsuarioRequest dados, String emailAutenticado) {
        List<Usuario> contas = contasParaAdministrar(emailAutenticado);
        Usuario usuario = encontrar(contas, id);
        String email = dados.email().trim().toLowerCase(Locale.ROOT);
        if (usuario.getEmail().equals(emailAutenticado) && usuario.getPerfil() != dados.perfil()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Você não pode alterar o próprio perfil.");
        }
        if (contas.stream().anyMatch(u -> !u.getId().equals(id) && u.getEmail().equals(email))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail já cadastrado, inclusive em contas inativas.");
        }
        if (dados.perfil() != Perfil.GERENTE) protegerUltimoGerente(contas, usuario);
        usuario.atualizarCadastro(dados.nome().trim(), email, dados.perfil());
        return UsuarioResumo.de(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioResumo definirAtivo(Long id, boolean ativo, String emailAutenticado) {
        List<Usuario> contas = contasParaAdministrar(emailAutenticado);
        Usuario usuario = encontrar(contas, id);
        if (!ativo && usuario.getEmail().equals(emailAutenticado)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Você não pode desativar a própria conta.");
        }
        if (!ativo) protegerUltimoGerente(contas, usuario);
        usuario.definirAtivo(ativo);
        return UsuarioResumo.de(usuarioRepository.save(usuario));
    }

    private List<Usuario> contasParaAdministrar(String emailAutenticado) {
        List<Usuario> contas = usuarioRepository.listarParaAdministrar();
        // Confere novamente após obter os bloqueios, inclusive se a requisição aguardou outra edição.
        boolean gerente = contas.stream().anyMatch(u -> u.getEmail().equals(emailAutenticado)
                && u.isAtivo() && u.getPerfil() == Perfil.GERENTE);
        if (!gerente) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A administração exige um gerente ativo.");
        return contas;
    }

    private Usuario encontrar(List<Usuario> contas, Long id) {
        return contas.stream().filter(u -> u.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado."));
    }

    private void protegerUltimoGerente(List<Usuario> contas, Usuario usuario) {
        if (usuario.isAtivo() && usuario.getPerfil() == Perfil.GERENTE
                && contas.stream().filter(u -> u.isAtivo() && u.getPerfil() == Perfil.GERENTE).count() <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "É necessário manter pelo menos um gerente ativo.");
        }
    }

    @Transactional
    public void alterarSenha(String emailAutenticado, AlterarSenhaRequest dados) {
        Usuario usuario = usuarioRepository.findByEmail(emailAutenticado)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        // O BCrypt aceita senhas de até 72 bytes; acentos podem ocupar mais de um byte.
        if (dados.senhaAtual().getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(dados.senhaAtual(), usuario.getSenhaHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Senha atual incorreta.");
        }
        if (!dados.novaSenha().equals(dados.confirmacaoSenha())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A confirmação não corresponde à nova senha.");
        }
        if (dados.novaSenha().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A nova senha é muito longa. Escolha uma senha mais curta.");
        }

        usuario.alterarSenha(passwordEncoder.encode(dados.novaSenha()));
        usuarioRepository.save(usuario);
    }
}

