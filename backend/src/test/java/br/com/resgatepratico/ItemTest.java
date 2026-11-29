package br.com.resgatepratico;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import br.com.resgatepratico.model.Item;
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
class ItemTest {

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

    @BeforeEach
    void prepararUsuarios() {
        Usuario gerente = new Usuario("Gerente", "gerente@teste.com",
                passwordEncoder.encode("senha-gerente"), Perfil.GERENTE);
        Usuario funcionario = new Usuario("Funcionário", "funcionario@teste.com",
                passwordEncoder.encode("senha-funcionario"), Perfil.FUNCIONARIO);
        when(usuarioRepository.findByEmail("gerente@teste.com")).thenReturn(Optional.of(gerente));
        when(usuarioRepository.findByEmail("funcionario@teste.com")).thenReturn(Optional.of(funcionario));
    }

    @Test
    void itensExigemLogin() throws Exception {
        mvc.perform(get("/api/itens"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void funcionarioConsultaMasNaoAlteraItens() throws Exception {
        Item item = new Item("Corda", "Equipamentos");
        when(itemRepository.findAll(any(Sort.class))).thenReturn(List.of(item));
        when(itemRepository.findById(1L)).thenReturn(Optional.of(item));

        MockHttpSession sessao = entrar("funcionario@teste.com", "senha-funcionario");
        mvc.perform(get("/api/itens").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("Corda"))
                .andExpect(jsonPath("$[0].quantidadeDisponivel").value(0));
        mvc.perform(get("/api/itens/1").session(sessao))
                .andExpect(status().isOk());

        CsrfToken token = buscarCsrf(sessao).token();
        mvc.perform(post("/api/itens")
                        .session(sessao)
                        .header(token.getHeaderName(), token.getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Luvas\",\"categoria\":\"Proteção\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/itens/1")
                        .session(sessao)
                        .header(token.getHeaderName(), token.getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corda nova\",\"categoria\":\"Equipamentos\"}"))
                .andExpect(status().isForbidden());
        verify(itemRepository, never()).save(any(Item.class));
    }

    @Test
    void gerenteCriaEEditaItemSemMudarQuantidade() throws Exception {
        Item item = new Item("Corda", "Equipamentos");
        when(itemRepository.save(any(Item.class))).thenAnswer(chamada -> chamada.getArgument(0));
        when(itemRepository.buscarPorIdParaAtualizar(1L)).thenReturn(Optional.of(item));

        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        CsrfToken token = buscarCsrf(sessao).token();
        mvc.perform(post("/api/itens")
                        .session(sessao)
                        .header(token.getHeaderName(), token.getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"  Corda  \",\"categoria\":\" Equipamentos \",\"quantidadeDisponivel\":99}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Corda"))
                .andExpect(jsonPath("$.categoria").value("Equipamentos"))
                .andExpect(jsonPath("$.quantidadeDisponivel").value(0));

        item.registrarEntrada(7);
        mvc.perform(put("/api/itens/1")
                        .session(sessao)
                        .header(token.getHeaderName(), token.getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corda de resgate\",\"categoria\":\"Equipamentos\",\"quantidadeDisponivel\":50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Corda de resgate"))
                .andExpect(jsonPath("$.quantidadeDisponivel").value(7));
        assertEquals(7, item.getQuantidadeDisponivel());
        verify(itemRepository).buscarPorIdParaAtualizar(1L);
    }

    @Test
    void dadosInvalidosEItemInexistenteRecebemErrosClaros() throws Exception {
        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        CsrfToken token = buscarCsrf(sessao).token();

        mvc.perform(post("/api/itens")
                        .session(sessao)
                        .header(token.getHeaderName(), token.getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"   \",\"categoria\":\"Equipamentos\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/itens/42").session(sessao))
                .andExpect(status().isNotFound());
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
