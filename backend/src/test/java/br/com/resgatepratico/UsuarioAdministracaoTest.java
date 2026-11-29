package br.com.resgatepratico;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import br.com.resgatepratico.model.*;
import br.com.resgatepratico.repository.*;

@SpringBootTest(properties = {
    "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
        + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
    "app.bootstrap.gerente.email=gerente@teste.com", "app.bootstrap.gerente.senha=senha-inicial"
})
@AutoConfigureMockMvc
class UsuarioAdministracaoTest {
    @Autowired MockMvc mvc;
    @Autowired PasswordEncoder senhas;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean ItemRepository itens;
    @MockitoBean MovimentacaoRepository movimentos;
    @MockitoBean EmprestimoRepository emprestimos;
    Usuario gerente, funcionario;
    List<Usuario> contas;

    @BeforeEach void preparar() {
        gerente = new Usuario("Gerente", "gerente@teste.com", senhas.encode("senha-fixture"), Perfil.GERENTE);
        funcionario = new Usuario("Operador", "operador@teste.com", senhas.encode("senha-fixture"), Perfil.FUNCIONARIO);
        ReflectionTestUtils.setField(gerente,"id",1L);
        ReflectionTestUtils.setField(funcionario,"id",2L);
        contas = new ArrayList<>(List.of(gerente,funcionario));
        when(usuarios.findByEmail(anyString())).thenAnswer(c -> contas.stream().filter(u -> u.getEmail().equals(c.getArgument(0))).findFirst());
        when(usuarios.listarParaAdministrar()).thenAnswer(c -> contas);
        when(usuarios.findAll(any(Sort.class))).thenAnswer(c -> contas);
        when(usuarios.save(any(Usuario.class))).thenAnswer(c -> c.getArgument(0));
        clearInvocations(usuarios);
    }

    @Test void editarNomePreservaSenhaEstadoEVersao() throws Exception {
        var acesso=entrar(gerente);
        String hash=funcionario.getSenhaHash();
        alterar(acesso,"/api/usuarios/2", """
            {"nome":" Operador atualizado ","email":"OPERADOR@TESTE.COM","perfil":"FUNCIONARIO","senha":"nao-alterar","ativo":false}
            """).andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Operador atualizado"))
            .andExpect(jsonPath("$.ativo").value(true)).andExpect(jsonPath("$.senhaHash").doesNotExist())
            .andExpect(jsonPath("$.versaoAcesso").doesNotExist());
        assertEquals(hash,funcionario.getSenhaHash()); assertEquals(0,funcionario.getVersaoAcesso());
    }

    @Test void emailDeContaInativaContinuaUnico() throws Exception {
        funcionario.definirAtivo(false);
        alterar(entrar(gerente),"/api/usuarios/1",cadastro("Gerente",funcionario.getEmail(),"GERENTE"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("E-mail já cadastrado, inclusive em contas inativas."));
        assertEquals("gerente@teste.com",gerente.getEmail());
        verify(usuarios,never()).save(any());
    }

    @Test void dadosInvalidosEUsuarioInexistenteNaoSaoGravados() throws Exception {
        var acesso=entrar(gerente);
        for(String dados:List.of(cadastro(" ","x@teste.com","FUNCIONARIO"),cadastro("Operador","invalido","FUNCIONARIO"),
            "{\"nome\":\"Operador\",\"email\":\"x@teste.com\",\"perfil\":null}",cadastro("x".repeat(256),"x@teste.com","FUNCIONARIO"))) {
            alterar(acesso,"/api/usuarios/2",dados).andExpect(status().isBadRequest());
        }
        alterar(acesso,"/api/usuarios/99",cadastro("Nome","x@teste.com","FUNCIONARIO")).andExpect(status().isNotFound());
        alterar(acesso,"/api/usuarios/2/situacao","{}").andExpect(status().isBadRequest());
        verify(usuarios,never()).save(any());
    }

    @Test void somenteGerenteComCsrfPodeEditarOuDesativar() throws Exception {
        var funcionarioLogado=entrar(funcionario);
        alterar(funcionarioLogado,"/api/usuarios/1",cadastro("Outro","outro@teste.com","GERENTE")).andExpect(status().isForbidden());
        alterar(funcionarioLogado,"/api/usuarios/1/situacao","{\"ativo\":false}").andExpect(status().isForbidden());
        alterar(null,"/api/usuarios/2/situacao","{\"ativo\":false}").andExpect(status().isUnauthorized());
        mvc.perform(put("/api/usuarios/2/situacao").session(entrar(gerente)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"ativo\":false}")).andExpect(status().isForbidden());
        verify(usuarios,never()).save(any());
    }

    @Test void propriaContaEUnicoGerenteFicamProtegidos() throws Exception {
        var acesso=entrar(gerente);
        alterar(acesso,"/api/usuarios/1/situacao","{\"ativo\":false}").andExpect(status().isConflict());
        alterar(acesso,"/api/usuarios/1",cadastro("Gerente",gerente.getEmail(),"FUNCIONARIO")).andExpect(status().isConflict());
        assertTrue(gerente.isAtivo()); assertEquals(Perfil.GERENTE,gerente.getPerfil());
        verify(usuarios,never()).save(any());
    }

    @Test void desativarBloqueiaLoginLeituraEEscritaDeSessaoAnterior() throws Exception {
        var antigo=entrar(funcionario);
        var antigoParaEscrever=entrar(funcionario);
        alterar(entrar(gerente),"/api/usuarios/2/situacao","{\"ativo\":false}").andExpect(status().isOk());
        mvc.perform(get("/api/itens").session(antigo)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/movimentacoes/saida").session(antigoParaEscrever).contentType(MediaType.APPLICATION_JSON)
            .content("{\"itemId\":1,\"quantidade\":1}")).andExpect(status().isUnauthorized());
        tentarLogin(funcionario.getEmail()).andExpect(status().isUnauthorized());
    }

    @Test void reativarNaoRestauraSessaoQueFicouSemUso() throws Exception {
        var antigo=entrar(funcionario);
        var admin=entrar(gerente);
        alterar(admin,"/api/usuarios/2/situacao","{\"ativo\":false}").andExpect(status().isOk());
        alterar(admin,"/api/usuarios/2/situacao","{\"ativo\":true}").andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").session(antigo)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").session(entrar(funcionario))).andExpect(status().isOk());
        assertEquals(2,funcionario.getVersaoAcesso());
    }

    @Test void promocaoERebaixamentoExigemNovosLogins() throws Exception {
        var antigo=entrar(funcionario); var admin=entrar(gerente);
        alterar(admin,"/api/usuarios/2",cadastro("Operador",funcionario.getEmail(),"GERENTE")).andExpect(status().isOk());
        mvc.perform(get("/api/usuarios").session(antigo)).andExpect(status().isUnauthorized());
        var promovido=entrar(funcionario);
        mvc.perform(get("/api/usuarios").session(promovido)).andExpect(status().isOk());
        alterar(admin,"/api/usuarios/2",cadastro("Operador",funcionario.getEmail(),"FUNCIONARIO")).andExpect(status().isOk());
        mvc.perform(get("/api/usuarios").session(promovido)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios").session(entrar(funcionario))).andExpect(status().isForbidden());
    }

    @Test void mudarEmailInvalidaTodasAsSessoesENaoConfundeNovaContaNoEnderecoAntigo() throws Exception {
        var antigo=entrar(funcionario); var intocado=entrar(funcionario);
        alterar(entrar(gerente),"/api/usuarios/2",cadastro("Operador","novo@teste.com","FUNCIONARIO")).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").session(antigo)).andExpect(status().isUnauthorized());
        tentarLogin("operador@teste.com").andExpect(status().isUnauthorized());
        Usuario outro=new Usuario("Outra pessoa","operador@teste.com",senhas.encode("senha-fixture"),Perfil.FUNCIONARIO);
        ReflectionTestUtils.setField(outro,"id",3L); contas.add(outro);
        mvc.perform(get("/api/auth/me").session(intocado)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").session(entrar(funcionario))).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(2));
    }

    @Test void nomeProprioMantemSessaoMasEmailProprioEncerra() throws Exception {
        var acesso=entrar(gerente);
        alterar(acesso,"/api/usuarios/1",cadastro("Gerente atualizado",gerente.getEmail(),"GERENTE")).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").session(acesso)).andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Gerente atualizado"));
        alterar(acesso,"/api/usuarios/1",cadastro("Gerente atualizado","admin-novo@teste.com","GERENTE")).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").session(acesso)).andExpect(status().isUnauthorized());
        entrar(gerente);
    }

    @Test void repetirSituacaoAtualNaoRevogaSessaoSemNecessidade() throws Exception {
        var antigo=entrar(funcionario);
        alterar(entrar(gerente),"/api/usuarios/2/situacao","{\"ativo\":true}").andExpect(status().isOk());
        assertEquals(0,funcionario.getVersaoAcesso());
        mvc.perform(get("/api/auth/me").session(antigo)).andExpect(status().isOk());
    }

    @Test void conflitoDaRestricaoUnicaRetornaMensagemSemDetalheSql() throws Exception {
        when(usuarios.save(funcionario)).thenThrow(new DataIntegrityViolationException("detalhe SQL reservado"));
        alterar(entrar(gerente),"/api/usuarios/2",cadastro("Operador","novo@teste.com","FUNCIONARIO"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("Não foi possível salvar a conta. Confira se o e-mail já está em uso."));
    }

    private String cadastro(String nome,String email,String perfil) {
        return "{\"nome\":\""+nome+"\",\"email\":\""+email+"\",\"perfil\":\""+perfil+"\"}";
    }

    private record Csrf(MockHttpSession sessao, CsrfToken token) { }

    private Csrf csrf(MockHttpSession sessao) throws Exception {
        var resultado=mvc.perform(sessao==null?get("/api/auth/csrf"):get("/api/auth/csrf").session(sessao))
            .andExpect(status().isOk()).andReturn();
        return new Csrf((MockHttpSession)resultado.getRequest().getSession(),(CsrfToken)resultado.getRequest().getAttribute(CsrfToken.class.getName()));
    }

    private ResultActions tentarLogin(String email) throws Exception {
        var acesso=csrf(null);
        return mvc.perform(post("/api/auth/login").session(acesso.sessao()).header(acesso.token().getHeaderName(),acesso.token().getToken())
            .param("email",email).param("password","senha-fixture"));
    }

    private MockHttpSession entrar(Usuario usuario) throws Exception {
        return (MockHttpSession)tentarLogin(usuario.getEmail()).andExpect(status().isNoContent()).andReturn().getRequest().getSession(false);
    }

    private ResultActions alterar(MockHttpSession sessao,String caminho,String dados) throws Exception {
        var acesso=csrf(sessao);
        return mvc.perform(put(caminho).session(acesso.sessao()).header(acesso.token().getHeaderName(),acesso.token().getToken())
            .contentType(MediaType.APPLICATION_JSON).content(dados));
    }
}
