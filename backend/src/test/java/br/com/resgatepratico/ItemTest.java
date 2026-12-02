package br.com.resgatepratico;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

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
        when(itemRepository.findAllByArquivado(eq(false), any(Sort.class))).thenReturn(List.of(item));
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

    @Test
    void gerenteArquivaEReativaSemApagarDados() throws Exception {
        Item item = new Item("Corda", "Equipamentos");
        item.definirRetornavel(true);
        when(itemRepository.buscarPorIdParaAtualizar(1L)).thenReturn(Optional.of(item));
        when(itemRepository.save(any(Item.class))).thenAnswer(c -> c.getArgument(0));
        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        for (boolean arquivado : new boolean[] { true, true, false }) {
            mvc.perform(arquivar(sessao, "{\"arquivado\":" + arquivado + "}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.arquivado").value(arquivado))
                    .andExpect(jsonPath("$.nome").value("Corda"))
                    .andExpect(jsonPath("$.retornavel").value(true))
                    .andExpect(jsonPath("$.quantidadeDisponivel").value(0));
        }
        assertEquals(false, item.isArquivado());
    }

    @Test
    void saldoOuEmprestimoAbertoImpedemArquivamento() throws Exception {
        Item item = new Item("Corda", "Equipamentos");
        item.registrarEntrada(2);
        when(itemRepository.buscarPorIdParaAtualizar(1L)).thenReturn(Optional.of(item));
        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        mvc.perform(arquivar(sessao, "{\"arquivado\":true}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("Para arquivar, o item precisa estar com saldo zero."));
        assertEquals(2, item.getQuantidadeDisponivel());
        item.registrarSaida(2);
        when(emprestimoRepository.existeAbertoDoItem(1L)).thenReturn(true);
        mvc.perform(arquivar(sessao, "{\"arquivado\":true}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("Não é possível arquivar um item com empréstimos abertos."));
        assertEquals(false, item.isArquivado());
        verify(itemRepository, never()).save(any(Item.class));
    }

    @Test
    void arquivamentoExigeGerenteCsrfECampoExplicito() throws Exception {
        // Sem CSRF, o filtro recusa a escrita antes de avaliar a autenticação.
        mvc.perform(put("/api/itens/1/arquivamento")).andExpect(status().isForbidden());
        TokenSessao anonimo = buscarCsrf(null);
        mvc.perform(put("/api/itens/1/arquivamento").session(anonimo.sessao())
                .header(anonimo.token().getHeaderName(), anonimo.token().getToken())
                .contentType(MediaType.APPLICATION_JSON).content("{\"arquivado\":true}"))
                .andExpect(status().isUnauthorized());
        MockHttpSession funcionario = entrar("funcionario@teste.com", "senha-funcionario");
        for (boolean arquivado : new boolean[] { true, false }) {
            mvc.perform(arquivar(funcionario, "{\"arquivado\":" + arquivado + "}"))
                    .andExpect(status().isForbidden());
        }
        MockHttpSession gerente = entrar("gerente@teste.com", "senha-gerente");
        mvc.perform(put("/api/itens/1/arquivamento").session(gerente)
                .contentType(MediaType.APPLICATION_JSON).content("{\"arquivado\":true}"))
                .andExpect(status().isForbidden());
        for (String dados : new String[] { "{}", "{\"arquivado\":null}" }) {
            mvc.perform(arquivar(gerente, dados)).andExpect(status().isBadRequest());
        }
        mvc.perform(arquivar(gerente, "{\"arquivado\":false}")).andExpect(status().isNotFound());
        verify(itemRepository, never()).save(any(Item.class));
    }

    @Test
    void consultaSeparaAtivosArquivadosETodosSemOcultarItemHistorico() throws Exception {
        Item ativo = new Item("Ativo", "Material");
        Item arquivado = new Item("Antigo", "Material");
        arquivado.definirArquivado(true);
        when(itemRepository.findAllByArquivado(eq(false), any(Sort.class))).thenReturn(List.of(ativo));
        when(itemRepository.findAllByArquivado(eq(true), any(Sort.class))).thenReturn(List.of(arquivado));
        when(itemRepository.findAll(any(Sort.class))).thenReturn(List.of(arquivado, ativo));
        when(itemRepository.findById(1L)).thenReturn(Optional.of(arquivado));
        MockHttpSession sessao = entrar("funcionario@teste.com", "senha-funcionario");
        mvc.perform(get("/api/itens").session(sessao)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].arquivado").value(false));
        mvc.perform(get("/api/itens?situacao=arquivados").session(sessao)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].arquivado").value(true));
        mvc.perform(get("/api/itens?situacao=todos").session(sessao)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/itens?situacao=invalida").session(sessao)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/itens/1").session(sessao)).andExpect(status().isOk())
                .andExpect(jsonPath("$.arquivado").value(true));
    }

    @Test
    void itemArquivadoBloqueiaEdicaoEntradaESaidaMesmoPorApi() throws Exception {
        Item item = new Item("Antigo", "Material");
        item.definirArquivado(true);
        when(itemRepository.buscarPorIdParaAtualizar(1L)).thenReturn(Optional.of(item));
        MockHttpSession gerente = entrar("gerente@teste.com", "senha-gerente");
        CsrfToken token = buscarCsrf(gerente).token();
        mvc.perform(put("/api/itens/1").session(gerente)
                .header(token.getHeaderName(), token.getToken()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Alterado\",\"categoria\":\"Outra\",\"arquivado\":false}"))
                .andExpect(status().isConflict());
        for (String tipo : new String[] { "entrada", "saida" }) {
            mvc.perform(post("/api/movimentacoes/" + tipo).session(gerente)
                    .header(token.getHeaderName(), token.getToken()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"itemId\":1,\"quantidade\":1}"))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").isNotEmpty());
        }
        assertEquals("Antigo", item.getNome());
        assertEquals(0, item.getQuantidadeDisponivel());
        verify(itemRepository, never()).save(any(Item.class));
        verify(movimentacaoRepository, never()).save(any());
    }

    private MockHttpServletRequestBuilder arquivar(MockHttpSession sessao, String dados) throws Exception {
        CsrfToken token = buscarCsrf(sessao).token();
        return put("/api/itens/1/arquivamento").session(sessao)
                .header(token.getHeaderName(), token.getToken()).contentType(MediaType.APPLICATION_JSON).content(dados);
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
