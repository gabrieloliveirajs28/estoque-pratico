package br.com.resgatepratico.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import br.com.resgatepratico.dto.DashboardResumo;
import br.com.resgatepratico.dto.MovimentacaoResumo;
import br.com.resgatepratico.dto.PendenciasEmprestimosResumo;
import br.com.resgatepratico.model.Perfil;
import br.com.resgatepratico.model.TipoMovimentacao;
import br.com.resgatepratico.model.Usuario;
import br.com.resgatepratico.repository.ItemRepository;
import br.com.resgatepratico.repository.EmprestimoRepository;
import br.com.resgatepratico.repository.MovimentacaoRepository;
import br.com.resgatepratico.repository.UsuarioRepository;

@Service
public class DashboardService {

    private final ItemRepository itemRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmprestimoRepository emprestimoRepository;
    private final Clock relogio;

    public DashboardService(ItemRepository itemRepository, MovimentacaoRepository movimentacaoRepository,
            UsuarioRepository usuarioRepository, EmprestimoRepository emprestimoRepository, Clock relogio) {
        this.itemRepository = itemRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.emprestimoRepository = emprestimoRepository;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public DashboardResumo consultar(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Entre novamente no sistema."));
        Instant atualizadoEm = relogio.instant();
        LocalDate hoje = atualizadoEm.atZone(relogio.getZone()).toLocalDate();
        Instant inicio = hoje.atStartOfDay(relogio.getZone()).toInstant();
        Instant fim = hoje.plusDays(1).atStartOfDay(relogio.getZone()).toInstant();

        Long entradasHoje = null;
        long saidasHoje;
        PendenciasEmprestimosResumo pendencias;
        List<MovimentacaoResumo> recentes = List.of();
        if (usuario.getPerfil() == Perfil.GERENTE) {
            pendencias = emprestimoRepository.resumirPendencias();
            entradasHoje = movimentacaoRepository.contarPorTipoNoPeriodo(TipoMovimentacao.ENTRADA, inicio, fim);
            saidasHoje = movimentacaoRepository.contarPorTipoNoPeriodo(TipoMovimentacao.SAIDA, inicio, fim);
            recentes = movimentacaoRepository.findTop5ByOrderByDataDescIdDesc().stream()
                    .map(MovimentacaoResumo::de).toList();
        } else {
            pendencias = emprestimoRepository.resumirPendenciasDoUsuario(usuario.getEmail());
            saidasHoje = movimentacaoRepository.contarPorTipoDoUsuarioNoPeriodo(
                    TipoMovimentacao.SAIDA, usuario.getEmail(), inicio, fim);
        }

        return new DashboardResumo(hoje, relogio.getZone().getId(), atualizadoEm,
                itemRepository.countByArquivadoFalse(), itemRepository.countByArquivadoFalseAndQuantidadeDisponivel(0),
                entradasHoje, saidasHoje, recentes, pendencias.emprestimosAbertos(), pendencias.unidadesPendentes());
    }
}
