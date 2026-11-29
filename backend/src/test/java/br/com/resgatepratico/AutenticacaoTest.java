package br.com.resgatepratico;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import br.com.resgatepratico.model.Perfil;
import br.com.resgatepratico.model.Usuario;
import br.com.resgatepratico.repository.ItemRepository;
import br.com.resgatepratico.repository.MovimentacaoRepository;
import br.com.resgatepratico.repository.EmprestimoRepository;
import br.com.resgatepratico.repository.UsuarioRepository;

@SpringBootTest(properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
                + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
        "app.bootstrap.gerente.email=gerente@teste.com",
        "app.bootstrap.gerente.senha=senha-inicial"
})
@AutoConfigureMockMvc
class AutenticacaoTest {

    @MockitoBean private EmprestimoRepository emprestimoRepository;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @MockitoBean
    private ItemRepository itemRepository;

    @MockitoBean
    private MovimentacaoRepository movimentacaoRepository;

    private Usuario gerente;
    private Usuario funcionario;

    @BeforeEach
    void prepararUsuarios() {
        // Desconsidera a criação do gerente feita uma vez ao iniciar o contexto de teste.
        clearInvocations(usuarioRepository);
        gerente = new Usuario("Gerente", "gerente@teste.com",
                passwordEncoder.encode("senha-gerente"), Perfil.GERENTE);
        funcionario = new Usuario("Funcionário", "funcionario@teste.com",
                passwordEncoder.encode("senha-funcionario"), Perfil.FUNCIONARIO);

        when(usuarioRepository.findByEmail(anyString())).thenAnswer(chamada -> {
            String email = chamada.getArgument(0);
            if (email.equals(gerente.getEmail())) return Optional.of(gerente);
            if (email.equals(funcionario.getEmail())) return Optional.of(funcionario);
            return Optional.empty();
        });
    }

    @Test
    void healthContinuaPublicoEUsuariosExigemLogin() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mvc.perform(get("/api/usuarios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void gerentePodeListarECadastrarComSenhaProtegida() throws Exception {
        when(usuarioRepository.findAll(any(Sort.class))).thenReturn(List.of(gerente));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        mvc.perform(get("/api/usuarios").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("gerente@teste.com"))
                .andExpect(jsonPath("$[0].senhaHash").doesNotExist());

        CsrfToken token = buscarCsrf(sessao).token();
        mvc.perform(post("/api/usuarios")
                        .session(sessao)
                        .header(token.getHeaderName(), token.getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Novo usuário","email":"novo@teste.com", "senha":"segredo", "perfil":"FUNCIONARIO"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.perfil").value("FUNCIONARIO"))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        assertNotEquals("segredo", captor.getValue().getSenhaHash());
        assertTrue(passwordEncoder.matches("segredo", captor.getValue().getSenhaHash()));
    }

    @Test
    void funcionarioNaoPodeGerenciarUsuarios() throws Exception {
        MockHttpSession sessao = entrar("funcionario@teste.com", "senha-funcionario");
        mvc.perform(get("/api/usuarios").session(sessao))
                .andExpect(status().isForbidden());
    }

    @Test
    void sairEncerraASessao() throws Exception {
        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        mvc.perform(get("/api/auth/me").session(sessao))
                .andExpect(status().isOk());

        CsrfToken token = buscarCsrf(sessao).token();
        mvc.perform(post("/api/auth/logout")
                        .session(sessao)
                        .header(token.getHeaderName(), token.getToken()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/auth/me").session(sessao))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void senhaErradaNaoCriaSessao() throws Exception {
        TokenSessao acesso = buscarCsrf(null);
        mvc.perform(post("/api/auth/login")
                        .session(acesso.sessao())
                        .header(acesso.token().getHeaderName(), acesso.token().getToken())
                        .param("email", "gerente@teste.com")
                        .param("password", "senha-incorreta"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void gerentePodeTrocarASenhaEEntrarNovamente() throws Exception {
        conferirTrocaSenha(gerente, "senha-gerente");
    }

    @Test
    void funcionarioPodeTrocarASenhaEEntrarNovamente() throws Exception {
        conferirTrocaSenha(funcionario, "senha-funcionario");
    }

    @Test
    void senhaAtualIncorretaNaoAlteraContaNemEncerraSessao() throws Exception {
        String hashAnterior = gerente.getSenhaHash();
        MockHttpSession sessao = entrar(gerente.getEmail(), "senha-gerente");
        trocarSenha(sessao, """
                {"senhaAtual":"incorreta","novaSenha":"senha-nova","confirmacaoSenha":"senha-nova"}
                """).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Senha atual incorreta."));

        assertEquals(hashAnterior, gerente.getSenhaHash());
        verify(usuarioRepository, never()).save(any(Usuario.class));
        mvc.perform(get("/api/auth/me").session(sessao)).andExpect(status().isOk());
    }

    @Test
    void confirmacaoDiferenteNaoAlteraSenha() throws Exception {
        String hashAnterior = gerente.getSenhaHash();
        MockHttpSession sessao = entrar(gerente.getEmail(), "senha-gerente");
        trocarSenha(sessao, """
                {"senhaAtual":"senha-gerente","novaSenha":"senha-nova","confirmacaoSenha":"outra-senha"}
                """).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A confirmação não corresponde à nova senha."));
        assertEquals(hashAnterior, gerente.getSenhaHash());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void camposVaziosOuAusentesSaoRejeitados() throws Exception {
        MockHttpSession sessao = entrar(gerente.getEmail(), "senha-gerente");
        for (String corpo : List.of(
                "{}",
                """
                {"senhaAtual":" ","novaSenha":"senha-nova","confirmacaoSenha":"senha-nova"}
                """,
                """
                {"senhaAtual":"senha-gerente","novaSenha":" ","confirmacaoSenha":" "}
                """,
                """
                {"senhaAtual":"senha-gerente","novaSenha":"senha-nova","confirmacaoSenha":""}
                """)) {
            trocarSenha(sessao, corpo).andExpect(status().isBadRequest());
        }
        assertTrue(passwordEncoder.matches("senha-gerente", gerente.getSenhaHash()));
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void respeitaLimiteDeBytesDoBCryptInclusiveComAcentos() throws Exception {
        MockHttpSession sessao = entrar(gerente.getEmail(), "senha-gerente");
        for (String novaSenha : List.of("a".repeat(73), "é".repeat(37))) {
            trocarSenha(sessao, """
                    {"senhaAtual":"senha-gerente","novaSenha":"%s","confirmacaoSenha":"%s"}
                    """.formatted(novaSenha, novaSenha))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("A nova senha é muito longa. Escolha uma senha mais curta."));
        }
        trocarSenha(sessao, """
                {"senhaAtual":"%s","novaSenha":"senha-nova","confirmacaoSenha":"senha-nova"}
                """.formatted("a".repeat(73)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Senha atual incorreta."));
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void trocaDeSenhaExigeLogin() throws Exception {
        TokenSessao acesso = buscarCsrf(null);
        mvc.perform(post("/api/auth/senha").session(acesso.sessao())
                        .header(acesso.token().getHeaderName(), acesso.token().getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senhaAtual":"senha-gerente","novaSenha":"nova","confirmacaoSenha":"nova"}
                                """))
                .andExpect(status().isUnauthorized());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void trocaDeSenhaExigeCsrf() throws Exception {
        MockHttpSession sessao = entrar(gerente.getEmail(), "senha-gerente");
        mvc.perform(post("/api/auth/senha").session(sessao)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"senhaAtual":"senha-gerente","novaSenha":"nova","confirmacaoSenha":"nova"}
                                """))
                .andExpect(status().isForbidden());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void contaASerAlteradaVemDaSessaoMesmoSeCorpoIndicarOutra() throws Exception {
        String hashDoGerente = gerente.getSenhaHash();
        MockHttpSession sessao = entrar(funcionario.getEmail(), "senha-funcionario");
        trocarSenha(sessao, """
                {"senhaAtual":"senha-funcionario","novaSenha":"senha-nova","confirmacaoSenha":"senha-nova",
                 "id":1,"email":"gerente@teste.com","perfil":"GERENTE"}
                """).andExpect(status().isNoContent());

        assertEquals(hashDoGerente, gerente.getSenhaHash());
        assertTrue(passwordEncoder.matches("senha-nova", funcionario.getSenhaHash()));
        assertEquals(Perfil.FUNCIONARIO, funcionario.getPerfil());
        assertEquals("funcionario@teste.com", funcionario.getEmail());
        verify(usuarioRepository).save(funcionario);
    }

    @Test
    void novaSenhaPreservaEspacosEscolhidosPeloUsuario() throws Exception {
        MockHttpSession sessao = entrar(gerente.getEmail(), "senha-gerente");
        trocarSenha(sessao, """
                {"senhaAtual":"senha-gerente","novaSenha":" nova senha ","confirmacaoSenha":" nova senha "}
                """).andExpect(status().isNoContent());
        entrar(gerente.getEmail(), " nova senha ");
    }

    private void conferirTrocaSenha(Usuario usuario, String senhaAnterior) throws Exception {
        Usuario outraConta = usuario == gerente ? funcionario : gerente;
        String hashDaOutraConta = outraConta.getSenhaHash();
        String hashAnterior = usuario.getSenhaHash();
        MockHttpSession sessao = entrar(usuario.getEmail(), senhaAnterior);
        trocarSenha(sessao, """
                {"senhaAtual":"%s","novaSenha":"senha-nova","confirmacaoSenha":"senha-nova"}
                """.formatted(senhaAnterior))
                .andExpect(status().isNoContent())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(""));

        verify(usuarioRepository).save(usuario);
        assertNotEquals(hashAnterior, usuario.getSenhaHash());
        assertNotEquals("senha-nova", usuario.getSenhaHash());
        assertTrue(passwordEncoder.matches("senha-nova", usuario.getSenhaHash()));
        assertEquals(hashDaOutraConta, outraConta.getSenhaHash());
        mvc.perform(get("/api/auth/me").session(sessao)).andExpect(status().isUnauthorized());

        TokenSessao acesso = buscarCsrf(null);
        mvc.perform(post("/api/auth/login").session(acesso.sessao())
                        .header(acesso.token().getHeaderName(), acesso.token().getToken())
                        .param("email", usuario.getEmail()).param("password", senhaAnterior))
                .andExpect(status().isUnauthorized());
        entrar(usuario.getEmail(), "senha-nova");
    }

    private ResultActions trocarSenha(MockHttpSession sessao, String corpo) throws Exception {
        CsrfToken token = buscarCsrf(sessao).token();
        return mvc.perform(post("/api/auth/senha").session(sessao)
                .header(token.getHeaderName(), token.getToken())
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private TokenSessao buscarCsrf(MockHttpSession sessao) throws Exception {
        MvcResult resultado = sessao == null
                ? mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn()
                : mvc.perform(get("/api/auth/csrf").session(sessao)).andExpect(status().isOk()).andReturn();
        MockHttpSession sessaoAtual = (MockHttpSession) resultado.getRequest().getSession();
        CsrfToken token = (CsrfToken) resultado.getRequest().getAttribute(CsrfToken.class.getName());
        return new TokenSessao(token, sessaoAtual);
    }

    private MockHttpSession entrar(String email, String senha) throws Exception {
        TokenSessao acesso = buscarCsrf(null);
        MvcResult resultado = mvc.perform(post("/api/auth/login")
                        .session(acesso.sessao())
                        .header(acesso.token().getHeaderName(), acesso.token().getToken())
                        .param("email", email)
                        .param("password", senha))
                .andExpect(status().isNoContent())
                .andReturn();
        return (MockHttpSession) resultado.getRequest().getSession();
    }

    private record TokenSessao(CsrfToken token, MockHttpSession sessao) {
    }
}
