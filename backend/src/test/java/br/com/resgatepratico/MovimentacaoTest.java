package br.com.resgatepratico;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import br.com.resgatepratico.model.Item;
import br.com.resgatepratico.model.Emprestimo;
import br.com.resgatepratico.model.Movimentacao;
import br.com.resgatepratico.model.Perfil;
import br.com.resgatepratico.model.TipoMovimentacao;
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
class MovimentacaoTest {

    @MockitoBean private EmprestimoRepository emprestimoRepository;

    @Autowired private MockMvc mvc;
    @Autowired private PasswordEncoder passwordEncoder;
    @MockitoBean private UsuarioRepository usuarioRepository;
    @MockitoBean private ItemRepository itemRepository;
    @MockitoBean private MovimentacaoRepository movimentacaoRepository;

    private Item item;
    private Usuario gerente;
    private Usuario funcionario;

    @BeforeEach
    void preparar() {
        clearInvocations(usuarioRepository);
        gerente = new Usuario("Gerente", "gerente@teste.com", passwordEncoder.encode("senha-gerente"), Perfil.GERENTE);
        funcionario = new Usuario("Funcionário", "funcionario@teste.com",
                passwordEncoder.encode("senha-funcionario"), Perfil.FUNCIONARIO);
        item = new Item("Corda", "Equipamentos");
        ReflectionTestUtils.setField(item, "id", 1L);
        when(usuarioRepository.findByEmail(gerente.getEmail())).thenReturn(Optional.of(gerente));
        when(usuarioRepository.findByEmail(funcionario.getEmail())).thenReturn(Optional.of(funcionario));
        when(itemRepository.buscarPorIdParaAtualizar(1L)).thenReturn(Optional.of(item));
        when(itemRepository.save(any(Item.class))).thenAnswer(chamada -> chamada.getArgument(0));
        AtomicLong sequencia = new AtomicLong();
        when(movimentacaoRepository.save(any(Movimentacao.class))).thenAnswer(chamada -> {
            Movimentacao movimentacao = chamada.getArgument(0);
            ReflectionTestUtils.setField(movimentacao, "id", sequencia.incrementAndGet());
            return movimentacao;
        });
    }

    @Test
    void historicoIdentificaAutoresHomônimosEVinculaDevolucaoARetirada() throws Exception {
        ReflectionTestUtils.setField(gerente, "id", 11L);
        ReflectionTestUtils.setField(funcionario, "id", 22L);
        ReflectionTestUtils.setField(gerente, "nome", "Mesmo nome");
        ReflectionTestUtils.setField(funcionario, "nome", "Mesmo nome");
        Movimentacao entrada = new Movimentacao(item, gerente, 5, TipoMovimentacao.ENTRADA);
        Movimentacao saida = new Movimentacao(item, funcionario, 2, TipoMovimentacao.SAIDA);
        ReflectionTestUtils.setField(entrada, "id", 7L);
        ReflectionTestUtils.setField(saida, "id", 8L);
        Emprestimo emprestimo = new Emprestimo(saida);
        ReflectionTestUtils.setField(emprestimo, "id", 30L);
        Movimentacao devolucao = Movimentacao.devolucao(emprestimo, item, gerente, 1);
        ReflectionTestUtils.setField(devolucao, "id", 9L);
        when(movimentacaoRepository.findAllByOrderByDataDescIdDesc()).thenReturn(List.of(devolucao, saida, entrada));

        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        mvc.perform(get("/api/movimentacoes").session(sessao)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(9))
                .andExpect(jsonPath("$[0].responsavelId").value(11))
                .andExpect(jsonPath("$[0].responsavelNome").value("Mesmo nome"))
                .andExpect(jsonPath("$[0].emprestimoId").value(30))
                .andExpect(jsonPath("$[0].saidaOrigemId").value(8))
                .andExpect(jsonPath("$[1].responsavelId").value(22))
                .andExpect(jsonPath("$[1].responsavelNome").value("Mesmo nome"))
                .andExpect(jsonPath("$[1].saidaOrigemId").doesNotExist())
                .andExpect(jsonPath("$[2].emprestimoId").doesNotExist())
                .andExpect(jsonPath("$[0].senhaHash").doesNotExist());
    }

    @Test
    void emprestimosIdentificamResponsaveisHomonimosESeguemASessao() throws Exception {
        ReflectionTestUtils.setField(gerente, "id", 11L);
        ReflectionTestUtils.setField(funcionario, "id", 22L);
        ReflectionTestUtils.setField(gerente, "nome", "Mesmo nome");
        ReflectionTestUtils.setField(funcionario, "nome", "Mesmo nome");
        Emprestimo proprio = new Emprestimo(new Movimentacao(item, funcionario, 3, TipoMovimentacao.SAIDA));
        Emprestimo outro = new Emprestimo(new Movimentacao(item, gerente, 2, TipoMovimentacao.SAIDA));
        ReflectionTestUtils.setField(proprio, "id", 31L);
        ReflectionTestUtils.setField(outro, "id", 32L);
        when(emprestimoRepository.findAllByOrderByIdDesc()).thenReturn(List.of(outro, proprio));
        when(emprestimoRepository.findAllBySaidaResponsavelEmailOrderByIdDesc(funcionario.getEmail()))
                .thenReturn(List.of(proprio));

        MockHttpSession sessaoGerente = entrar(gerente.getEmail(), "senha-gerente");
        mvc.perform(get("/api/emprestimos").session(sessaoGerente)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].responsavelId").value(11))
                .andExpect(jsonPath("$[1].responsavelId").value(22))
                .andExpect(jsonPath("$[0].responsavelNome").value("Mesmo nome"))
                .andExpect(jsonPath("$[1].responsavelNome").value("Mesmo nome"))
                .andExpect(jsonPath("$[1].quantidadePendente").value(3))
                .andExpect(jsonPath("$[1].aberto").value(true))
                .andExpect(jsonPath("$[1].senhaHash").doesNotExist());
        MockHttpSession sessaoFuncionario = entrar(funcionario.getEmail(), "senha-funcionario");
        mvc.perform(get("/api/emprestimos?responsavelId=11&email=gerente@teste.com").session(sessaoFuncionario))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(31))
                .andExpect(jsonPath("$[0].responsavelId").value(22));
        verify(emprestimoRepository).findAllByOrderByIdDesc();
        verify(emprestimoRepository).findAllBySaidaResponsavelEmailOrderByIdDesc(funcionario.getEmail());
    }

    @Test
    void entradaSomaSaldoERegistraResponsavelDaSessao() throws Exception {
        item.registrarEntrada(2);
        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        registrar(sessao, """
                {"itemId":1,"quantidade":5,"responsavelId":999,"responsavelNome":"Outra pessoa",
                 "tipo":"SAIDA","data":"2000-01-01T00:00:00Z","quantidadeDisponivel":99}
                """).andExpect(status().isCreated())
                .andExpect(jsonPath("$.item.id").value(1))
                .andExpect(jsonPath("$.item.quantidadeDisponivel").value(7))
                .andExpect(jsonPath("$.movimentacao.quantidade").value(5))
                .andExpect(jsonPath("$.movimentacao.tipo").value("ENTRADA"))
                .andExpect(jsonPath("$.movimentacao.responsavelNome").value("Gerente"))
                .andExpect(jsonPath("$.movimentacao.data").isNotEmpty())
                .andExpect(jsonPath("$.movimentacao.senhaHash").doesNotExist())
                .andExpect(jsonPath("$.movimentacao.responsavel.senhaHash").doesNotExist());

        assertEquals(7, item.getQuantidadeDisponivel());
        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(captor.capture());
        assertSame(gerente, captor.getValue().getResponsavel());
        assertSame(item, captor.getValue().getItem());
        assertEquals(TipoMovimentacao.ENTRADA, captor.getValue().getTipo());
        verify(itemRepository).buscarPorIdParaAtualizar(1L);
    }

    @Test
    void duasEntradasAcumulamSaldoEHistoricoPodeSerConsultado() throws Exception {
        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        registrar(sessao, "{\"itemId\":1,\"quantidade\":3}").andExpect(status().isCreated());
        registrar(sessao, "{\"itemId\":1,\"quantidade\":5}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.item.quantidadeDisponivel").value(8));
        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository, times(2)).save(captor.capture());
        List<Movimentacao> registros = captor.getAllValues();
        when(movimentacaoRepository.findAllByOrderByDataDescIdDesc())
                .thenReturn(List.of(registros.get(1), registros.get(0)));
        mvc.perform(get("/api/movimentacoes").session(sessao)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].quantidade").value(5))
                .andExpect(jsonPath("$[1].quantidade").value(3))
                .andExpect(jsonPath("$[0].itemNome").value("Corda"));
    }

    @Test
    void quantidadesInvalidasNaoAlteramSaldoNemHistorico() throws Exception {
        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        for (String corpo : List.of("{}", "{\"itemId\":1}", "{\"itemId\":1,\"quantidade\":0}",
                "{\"itemId\":1,\"quantidade\":-2}", "{\"itemId\":1,\"quantidade\":1.5}",
                "{\"itemId\":0,\"quantidade\":2}", "{\"itemId\":1,\"quantidade\":2147483648}")) {
            registrar(sessao, corpo).andExpect(status().isBadRequest());
        }
        assertEquals(0, item.getQuantidadeDisponivel());
        verify(itemRepository, never()).save(any(Item.class));
        verify(movimentacaoRepository, never()).save(any(Movimentacao.class));
    }

    @Test
    void itemInexistenteNaoGravaMovimentacao() throws Exception {
        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        registrar(sessao, "{\"itemId\":42,\"quantidade\":2}")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").value("Item não encontrado."));
        verify(movimentacaoRepository, never()).save(any(Movimentacao.class));
    }

    @Test
    void entradaNaoPodeEstourarLimiteNumericoDoSaldo() throws Exception {
        item.registrarEntrada(Integer.MAX_VALUE);
        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        registrar(sessao, "{\"itemId\":1,\"quantidade\":1}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A entrada ultrapassa a quantidade máxima permitida para o item."));
        assertEquals(Integer.MAX_VALUE, item.getQuantidadeDisponivel());
        verify(itemRepository, never()).save(any(Item.class));
        verify(movimentacaoRepository, never()).save(any(Movimentacao.class));
    }

    @Test
    void funcionarioNaoPodeRegistrarEntradaNemConsultarHistorico() throws Exception {
        MockHttpSession sessao = entrar("funcionario@teste.com", "senha-funcionario");
        registrar(sessao, "{\"itemId\":1,\"quantidade\":2}").andExpect(status().isForbidden());
        mvc.perform(get("/api/movimentacoes").session(sessao)).andExpect(status().isForbidden());
        verify(itemRepository, never()).save(any(Item.class));
        verify(movimentacaoRepository, never()).save(any(Movimentacao.class));
    }

    @Test
    void movimentacoesExigemLogin() throws Exception {
        mvc.perform(get("/api/movimentacoes")).andExpect(status().isUnauthorized());
        registrar(buscarCsrf(null).sessao(), "{\"itemId\":1,\"quantidade\":2}")
                .andExpect(status().isUnauthorized());
        verify(movimentacaoRepository, never()).save(any(Movimentacao.class));
    }

    @Test
    void entradaExigeTokenCsrf() throws Exception {
        MockHttpSession sessao = entrar("gerente@teste.com", "senha-gerente");
        mvc.perform(post("/api/movimentacoes/entrada").session(sessao).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":1,\"quantidade\":2}"))
                .andExpect(status().isForbidden());
        verify(movimentacaoRepository, never()).save(any(Movimentacao.class));
    }

    @Test
    void gerenteRegistraSaidaSemAceitarResponsavelOuTipoDoCorpo() throws Exception {
        item.registrarEntrada(7);
        MockHttpSession sessao = entrar(gerente.getEmail(), "senha-gerente");
        retirar(sessao, """
                {"itemId":1,"quantidade":2,"tipo":"ENTRADA","responsavelNome":"Outro usuário",
                 "responsavelId":999,"data":"2000-01-01T00:00:00Z","quantidadeDisponivel":99}
                """).andExpect(status().isCreated())
                .andExpect(jsonPath("$.item.quantidadeDisponivel").value(5))
                .andExpect(jsonPath("$.movimentacao.tipo").value("SAIDA"))
                .andExpect(jsonPath("$.movimentacao.quantidade").value(2))
                .andExpect(jsonPath("$.movimentacao.responsavelNome").value("Gerente"))
                .andExpect(jsonPath("$.movimentacao.data").isNotEmpty());
        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(captor.capture());
        assertSame(gerente, captor.getValue().getResponsavel());
        assertSame(item, captor.getValue().getItem());
        verify(itemRepository).buscarPorIdParaAtualizar(1L);
    }

    @Test
    void funcionarioPodeRegistrarARetirada() throws Exception {
        item.registrarEntrada(7);
        MockHttpSession sessao = entrar(funcionario.getEmail(), "senha-funcionario");
        retirar(sessao, "{\"itemId\":1,\"quantidade\":3}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.item.quantidadeDisponivel").value(4))
                .andExpect(jsonPath("$.movimentacao.responsavelNome").value("Funcionário"))
                .andExpect(jsonPath("$.movimentacao.tipo").value("SAIDA"));
        assertEquals(4, item.getQuantidadeDisponivel());
    }

    @Test
    void saldoInsuficienteNaoAlteraItemNemCriaHistorico() throws Exception {
        item.registrarEntrada(7);
        MockHttpSession sessao = entrar(funcionario.getEmail(), "senha-funcionario");
        retirar(sessao, "{\"itemId\":1,\"quantidade\":8}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Quantidade insuficiente em estoque. Saldo disponível: 7."));
        assertEquals(7, item.getQuantidadeDisponivel());
        verify(itemRepository, never()).save(any(Item.class));
        verify(movimentacaoRepository, never()).save(any(Movimentacao.class));
    }

    @Test
    void retiradaExataZeraSaldoENovaRetiradaERecusada() throws Exception {
        item.registrarEntrada(7);
        MockHttpSession sessao = entrar(gerente.getEmail(), "senha-gerente");
        retirar(sessao, "{\"itemId\":1,\"quantidade\":7}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.item.quantidadeDisponivel").value(0));
        retirar(sessao, "{\"itemId\":1,\"quantidade\":1}")
                .andExpect(status().isConflict());
        assertEquals(0, item.getQuantidadeDisponivel());
        verify(itemRepository).save(item);
        verify(movimentacaoRepository).save(any(Movimentacao.class));
    }

    @Test
    void saidaRecusaQuantidadesInvalidasEItemInexistente() throws Exception {
        item.registrarEntrada(7);
        MockHttpSession sessao = entrar(funcionario.getEmail(), "senha-funcionario");
        for (String corpo : List.of("{}", "{\"itemId\":1,\"quantidade\":null}",
                "{\"itemId\":1,\"quantidade\":0}", "{\"itemId\":1,\"quantidade\":-1}",
                "{\"itemId\":1,\"quantidade\":1.5}", "{\"itemId\":-1,\"quantidade\":1}",
                "{\"itemId\":1,\"quantidade\":2147483648}")) {
            retirar(sessao, corpo).andExpect(status().isBadRequest());
        }
        retirar(sessao, "{\"itemId\":42,\"quantidade\":1}")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").value("Item não encontrado."));
        assertEquals(7, item.getQuantidadeDisponivel());
        verify(itemRepository, never()).save(any(Item.class));
        verify(movimentacaoRepository, never()).save(any(Movimentacao.class));
    }

    @Test
    void saidaEHistoricoExigemLoginECsrfNaGravacao() throws Exception {
        retirar(buscarCsrf(null).sessao(), "{\"itemId\":1,\"quantidade\":1}")
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/movimentacoes/saidas")).andExpect(status().isUnauthorized());
        MockHttpSession sessao = entrar(funcionario.getEmail(), "senha-funcionario");
        mvc.perform(post("/api/movimentacoes/saida").session(sessao).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":1,\"quantidade\":1}"))
                .andExpect(status().isForbidden());
        verify(movimentacaoRepository, never()).save(any(Movimentacao.class));
    }

    @Test
    void funcionarioConsultaSomenteSuasSaidasMesmoIndicandoOutroEmail() throws Exception {
        Movimentacao propria = new Movimentacao(item, funcionario, 2, TipoMovimentacao.SAIDA);
        when(movimentacaoRepository.findAllByTipoAndResponsavelEmailOrderByDataDescIdDesc(
                TipoMovimentacao.SAIDA, funcionario.getEmail())).thenReturn(List.of(propria));
        MockHttpSession sessao = entrar(funcionario.getEmail(), "senha-funcionario");
        mvc.perform(get("/api/movimentacoes/saidas?email=gerente@teste.com&responsavelId=1").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].responsavelNome").value("Funcionário"))
                .andExpect(jsonPath("$[0].tipo").value("SAIDA"));
        verify(movimentacaoRepository).findAllByTipoAndResponsavelEmailOrderByDataDescIdDesc(
                TipoMovimentacao.SAIDA, funcionario.getEmail());
        verify(movimentacaoRepository, never()).findAllByTipoOrderByDataDescIdDesc(any());
        mvc.perform(get("/api/movimentacoes").session(sessao)).andExpect(status().isForbidden());
    }

    @Test
    void gerenteConsultaSaidasDeTodosOsResponsaveis() throws Exception {
        when(movimentacaoRepository.findAllByTipoOrderByDataDescIdDesc(TipoMovimentacao.SAIDA)).thenReturn(List.of(
                new Movimentacao(item, funcionario, 2, TipoMovimentacao.SAIDA),
                new Movimentacao(item, gerente, 1, TipoMovimentacao.SAIDA)));
        MockHttpSession sessao = entrar(gerente.getEmail(), "senha-gerente");
        mvc.perform(get("/api/movimentacoes/saidas").session(sessao))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].responsavelNome").value("Funcionário"))
                .andExpect(jsonPath("$[1].responsavelNome").value("Gerente"));
        verify(movimentacaoRepository, never()).findAllByTipoAndResponsavelEmailOrderByDataDescIdDesc(any(), any());
    }

    @Test
    void segundaRetiradaUsaOSaldoRestanteENaoPodeFicarNegativa() throws Exception {
        item.registrarEntrada(7);
        MockHttpSession sessao = entrar(funcionario.getEmail(), "senha-funcionario");
        retirar(sessao, "{\"itemId\":1,\"quantidade\":5}").andExpect(status().isCreated());
        retirar(sessao, "{\"itemId\":1,\"quantidade\":3}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Quantidade insuficiente em estoque. Saldo disponível: 2."));
        assertEquals(2, item.getQuantidadeDisponivel());
        verify(itemRepository, times(2)).buscarPorIdParaAtualizar(1L);
        verify(movimentacaoRepository).save(any(Movimentacao.class));
    }

    @Test
    void entradaSaidaENovaEntradaMantemSaldoCorreto() throws Exception {
        MockHttpSession sessao = entrar(gerente.getEmail(), "senha-gerente");
        registrar(sessao, "{\"itemId\":1,\"quantidade\":7}").andExpect(status().isCreated());
        retirar(sessao, "{\"itemId\":1,\"quantidade\":2}").andExpect(status().isCreated());
        registrar(sessao, "{\"itemId\":1,\"quantidade\":1}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.item.quantidadeDisponivel").value(6));
        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository, times(3)).save(captor.capture());
        assertEquals(List.of(TipoMovimentacao.ENTRADA, TipoMovimentacao.SAIDA, TipoMovimentacao.ENTRADA),
                captor.getAllValues().stream().map(Movimentacao::getTipo).toList());
    }

    @Test
    void entidadeTambemProtegeContraSaldoNegativo() {
        item.registrarEntrada(2);
        assertThrows(IllegalArgumentException.class, () -> item.registrarSaida(3));
        assertThrows(IllegalArgumentException.class, () -> item.registrarSaida(0));
        assertThrows(IllegalArgumentException.class, () -> item.registrarSaida(-1));
        assertEquals(2, item.getQuantidadeDisponivel());
    }

    private ResultActions retirar(MockHttpSession sessao, String corpo) throws Exception {
        CsrfToken token = buscarCsrf(sessao).token();
        return mvc.perform(post("/api/movimentacoes/saida").session(sessao)
                .header(token.getHeaderName(), token.getToken()).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions registrar(MockHttpSession sessao, String corpo) throws Exception {
        CsrfToken token = buscarCsrf(sessao).token();
        return mvc.perform(post("/api/movimentacoes/entrada").session(sessao)
                .header(token.getHeaderName(), token.getToken()).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private MockHttpSession entrar(String email, String senha) throws Exception {
        TokenSessao acesso = buscarCsrf(null);
        return (MockHttpSession) mvc.perform(post("/api/auth/login").session(acesso.sessao())
                .header(acesso.token().getHeaderName(), acesso.token().getToken())
                .param("email", email).param("password", senha))
                .andExpect(status().isNoContent()).andReturn().getRequest().getSession();
    }

    private TokenSessao buscarCsrf(MockHttpSession sessao) throws Exception {
        MvcResult resultado = sessao == null
                ? mvc.perform(get("/api/auth/csrf")).andReturn()
                : mvc.perform(get("/api/auth/csrf").session(sessao)).andReturn();
        return new TokenSessao((CsrfToken) resultado.getRequest().getAttribute(CsrfToken.class.getName()),
                (MockHttpSession) resultado.getRequest().getSession());
    }

    private record TokenSessao(CsrfToken token, MockHttpSession sessao) { }
}
