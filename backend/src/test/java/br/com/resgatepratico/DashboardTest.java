package br.com.resgatepratico;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import br.com.resgatepratico.model.Item;
import br.com.resgatepratico.dto.PendenciasEmprestimosResumo;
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
class DashboardTest {

    @MockitoBean private EmprestimoRepository emprestimoRepository;

    @Autowired private MockMvc mvc;
    @Autowired private PasswordEncoder passwordEncoder;
    @MockitoBean private UsuarioRepository usuarioRepository;
    @MockitoBean private ItemRepository itemRepository;
    @MockitoBean private MovimentacaoRepository movimentacaoRepository;
    @MockitoBean private Clock relogio;

    private Usuario gerente;
    private Usuario funcionario;
    private final Instant inicio = Instant.parse("2026-10-20T03:00:00Z");
    private final Instant fim = Instant.parse("2026-10-21T03:00:00Z");

    @BeforeEach
    void preparar() {
        gerente = new Usuario("Gerente", "gerente@teste.com", passwordEncoder.encode("senha"), Perfil.GERENTE);
        funcionario = new Usuario("Funcionário", "funcionario@teste.com", passwordEncoder.encode("senha"), Perfil.FUNCIONARIO);
        when(usuarioRepository.findByEmail(gerente.getEmail())).thenReturn(Optional.of(gerente));
        when(usuarioRepository.findByEmail(funcionario.getEmail())).thenReturn(Optional.of(funcionario));
        // Ainda é dia 20 em Brasília, embora já seja dia 21 em UTC.
        when(relogio.instant()).thenReturn(Instant.parse("2026-10-21T02:30:00Z"));
        when(relogio.getZone()).thenReturn(ZoneId.of("America/Sao_Paulo"));
        when(emprestimoRepository.resumirPendencias()).thenReturn(new PendenciasEmprestimosResumo(0, 0));
        when(emprestimoRepository.resumirPendenciasDoUsuario(funcionario.getEmail()))
                .thenReturn(new PendenciasEmprestimosResumo(0, 0));
    }

    @Test
    void consultaExigeLogin() throws Exception {
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        verify(itemRepository, never()).countByArquivadoFalse();
        verify(movimentacaoRepository, never()).findTop5ByOrderByDataDescIdDesc();
    }

    @Test
    void gerenteRecebeIndicadoresEHistoricoSemDadosDeSenha() throws Exception {
        when(emprestimoRepository.resumirPendencias()).thenReturn(new PendenciasEmprestimosResumo(2, 7));
        when(itemRepository.countByArquivadoFalse()).thenReturn(12L);
        when(itemRepository.countByArquivadoFalseAndQuantidadeDisponivel(0)).thenReturn(2L);
        when(movimentacaoRepository.contarPorTipoNoPeriodo(TipoMovimentacao.ENTRADA, inicio, fim)).thenReturn(3L);
        when(movimentacaoRepository.contarPorTipoNoPeriodo(TipoMovimentacao.SAIDA, inicio, fim)).thenReturn(4L);
        Item item = new Item("Corda", "Equipamentos");
        ReflectionTestUtils.setField(item, "id", 1L);
        Movimentacao movimento = new Movimentacao(item, gerente, 20, TipoMovimentacao.ENTRADA);
        ReflectionTestUtils.setField(movimento, "id", 5L);
        when(movimentacaoRepository.findTop5ByOrderByDataDescIdDesc()).thenReturn(List.of(movimento));

        mvc.perform(get("/api/dashboard").session(entrar(gerente)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItens").value(12))
                .andExpect(jsonPath("$.itensSemEstoque").value(2))
                .andExpect(jsonPath("$.entradasHoje").value(3))
                .andExpect(jsonPath("$.saidasHoje").value(4))
                .andExpect(jsonPath("$.emprestimosAbertos").value(2))
                .andExpect(jsonPath("$.unidadesPendentes").value(7))
                .andExpect(jsonPath("$.movimentacoesRecentes[0].itemNome").value("Corda"))
                .andExpect(jsonPath("$.movimentacoesRecentes[0].quantidade").value(20))
                .andExpect(jsonPath("$.movimentacoesRecentes[0].responsavelNome").value("Gerente"))
                .andExpect(jsonPath("$.movimentacoesRecentes[0].senhaHash").doesNotExist());
        verify(movimentacaoRepository, never()).contarPorTipoDoUsuarioNoPeriodo(any(), anyString(), any(), any());
        verify(emprestimoRepository).resumirPendencias();
        verify(emprestimoRepository, never()).resumirPendenciasDoUsuario(anyString());
    }

    @Test
    void funcionarioRecebeApenasSuasSaidasMesmoComParametrosForjados() throws Exception {
        when(emprestimoRepository.resumirPendenciasDoUsuario(funcionario.getEmail()))
                .thenReturn(new PendenciasEmprestimosResumo(1, 4));
        when(itemRepository.countByArquivadoFalse()).thenReturn(12L);
        when(itemRepository.countByArquivadoFalseAndQuantidadeDisponivel(0)).thenReturn(2L);
        when(movimentacaoRepository.contarPorTipoDoUsuarioNoPeriodo(
                TipoMovimentacao.SAIDA, funcionario.getEmail(), inicio, fim)).thenReturn(1L);

        mvc.perform(get("/api/dashboard").session(entrar(funcionario))
                .param("email", gerente.getEmail()).param("perfil", "GERENTE").param("responsavelId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItens").value(12))
                .andExpect(jsonPath("$.itensSemEstoque").value(2))
                .andExpect(jsonPath("$.entradasHoje").isEmpty())
                .andExpect(jsonPath("$.saidasHoje").value(1))
                .andExpect(jsonPath("$.emprestimosAbertos").value(1))
                .andExpect(jsonPath("$.unidadesPendentes").value(4))
                .andExpect(jsonPath("$.movimentacoesRecentes").isEmpty());
        verify(movimentacaoRepository, never()).contarPorTipoNoPeriodo(any(), any(), any());
        verify(movimentacaoRepository, never()).findTop5ByOrderByDataDescIdDesc();
        verify(emprestimoRepository).resumirPendenciasDoUsuario(funcionario.getEmail());
        verify(emprestimoRepository, never()).resumirPendencias();
    }

    @Test
    void diaDeReferenciaUsaBrasiliaEPeriodoTerminaNoInicioDoDiaSeguinte() throws Exception {
        mvc.perform(get("/api/dashboard").session(entrar(gerente)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataReferencia").value("2026-10-20"))
                .andExpect(jsonPath("$.fusoHorario").value("America/Sao_Paulo"))
                .andExpect(jsonPath("$.atualizadoEm").value("2026-10-21T02:30:00Z"));
        verify(movimentacaoRepository).contarPorTipoNoPeriodo(TipoMovimentacao.ENTRADA, inicio, fim);
        verify(movimentacaoRepository).contarPorTipoNoPeriodo(TipoMovimentacao.SAIDA, inicio, fim);
    }

    @Test
    void meiaNoiteEmBrasiliaAvancaIndicadoresParaNovoDia() throws Exception {
        when(relogio.instant()).thenReturn(fim);
        mvc.perform(get("/api/dashboard").session(entrar(gerente)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dataReferencia").value("2026-10-21"));
        verify(movimentacaoRepository).contarPorTipoNoPeriodo(
                TipoMovimentacao.ENTRADA, fim, Instant.parse("2026-10-22T03:00:00Z"));
    }

    @Test
    void baseVaziaRetornaZeroSemHistorico() throws Exception {
        mvc.perform(get("/api/dashboard").session(entrar(gerente)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItens").value(0))
                .andExpect(jsonPath("$.itensSemEstoque").value(0))
                .andExpect(jsonPath("$.entradasHoje").value(0))
                .andExpect(jsonPath("$.saidasHoje").value(0))
                .andExpect(jsonPath("$.emprestimosAbertos").value(0))
                .andExpect(jsonPath("$.unidadesPendentes").value(0))
                .andExpect(jsonPath("$.movimentacoesRecentes").isEmpty());
    }

    @Test
    void somaDeUnidadesPendentesPodeUltrapassarLimiteDeUmItem() throws Exception {
        when(emprestimoRepository.resumirPendencias()).thenReturn(new PendenciasEmprestimosResumo(2, 3_000_000_000L));
        mvc.perform(get("/api/dashboard").session(entrar(gerente)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.emprestimosAbertos").value(2))
                .andExpect(jsonPath("$.unidadesPendentes").value(3_000_000_000L));
    }

    @Test
    void contaRemovidaAposLoginNaoRecebeIndicadores() throws Exception {
        MockHttpSession sessao = entrar(gerente);
        when(usuarioRepository.findByEmail(gerente.getEmail())).thenReturn(Optional.empty());
        mvc.perform(get("/api/dashboard").session(sessao))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Entre novamente no sistema."));
        verify(itemRepository, never()).countByArquivadoFalse();
    }

    private MockHttpSession entrar(Usuario usuario) throws Exception {
        MvcResult resultado = mvc.perform(get("/api/auth/csrf")).andReturn();
        CsrfToken token = (CsrfToken) resultado.getRequest().getAttribute(CsrfToken.class.getName());
        return (MockHttpSession) mvc.perform(post("/api/auth/login")
                .session((MockHttpSession) resultado.getRequest().getSession())
                .header(token.getHeaderName(), token.getToken())
                .param("email", usuario.getEmail()).param("password", "senha"))
                .andExpect(status().isNoContent()).andReturn().getRequest().getSession();
    }
}
