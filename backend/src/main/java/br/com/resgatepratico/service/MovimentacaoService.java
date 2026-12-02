package br.com.resgatepratico.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import br.com.resgatepratico.dto.MovimentacaoEstoqueRequest;
import br.com.resgatepratico.dto.MovimentacaoEstoqueResponse;
import br.com.resgatepratico.dto.ItemResumo;
import br.com.resgatepratico.dto.MovimentacaoResumo;
import br.com.resgatepratico.model.Emprestimo;
import br.com.resgatepratico.model.Item;
import br.com.resgatepratico.model.Movimentacao;
import br.com.resgatepratico.model.Perfil;
import br.com.resgatepratico.model.TipoMovimentacao;
import br.com.resgatepratico.model.Usuario;
import br.com.resgatepratico.repository.ItemRepository;
import br.com.resgatepratico.repository.EmprestimoRepository;
import br.com.resgatepratico.repository.MovimentacaoRepository;
import br.com.resgatepratico.repository.UsuarioRepository;

@Service
public class MovimentacaoService {

    private final ItemRepository itemRepository;
    private final UsuarioRepository usuarioRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final EmprestimoRepository emprestimoRepository;

    public MovimentacaoService(ItemRepository itemRepository, UsuarioRepository usuarioRepository,
            MovimentacaoRepository movimentacaoRepository, EmprestimoRepository emprestimoRepository) {
        this.itemRepository = itemRepository;
        this.usuarioRepository = usuarioRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.emprestimoRepository = emprestimoRepository;
    }

    @Transactional(readOnly = true)
    public List<MovimentacaoResumo> listar() {
        return movimentacaoRepository.findAllByOrderByDataDescIdDesc().stream()
                .map(MovimentacaoResumo::de).toList();
    }

    @Transactional
    public MovimentacaoEstoqueResponse registrarEntrada(MovimentacaoEstoqueRequest dados, String emailAutenticado) {
        Usuario responsavel = buscarResponsavel(emailAutenticado);
        Item item = buscarItemParaMovimentar(dados.itemId());
        if (dados.quantidade() > Integer.MAX_VALUE - item.getQuantidadeDisponivel()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A entrada ultrapassa a quantidade máxima permitida para o item.");
        }

        item.registrarEntrada(dados.quantidade());
        itemRepository.save(item);
        Movimentacao movimentacao = movimentacaoRepository.save(
                new Movimentacao(item, responsavel, dados.quantidade(), TipoMovimentacao.ENTRADA));
        return new MovimentacaoEstoqueResponse(ItemResumo.de(item), MovimentacaoResumo.de(movimentacao));
    }

    @Transactional
    public MovimentacaoEstoqueResponse registrarSaida(MovimentacaoEstoqueRequest dados, String emailAutenticado) {
        Usuario responsavel = buscarResponsavel(emailAutenticado);
        Item item = buscarItemParaMovimentar(dados.itemId());
        if (dados.quantidade() > item.getQuantidadeDisponivel()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Quantidade insuficiente em estoque. Saldo disponível: " + item.getQuantidadeDisponivel() + ".");
        }

        item.registrarSaida(dados.quantidade());
        itemRepository.save(item);
        Movimentacao movimentacao = movimentacaoRepository.save(
                new Movimentacao(item, responsavel, dados.quantidade(), TipoMovimentacao.SAIDA));
        if (item.isRetornavel()) {
            emprestimoRepository.save(new Emprestimo(movimentacao));
        }
        return new MovimentacaoEstoqueResponse(ItemResumo.de(item), MovimentacaoResumo.de(movimentacao));
    }

    @Transactional(readOnly = true)
    public List<MovimentacaoResumo> listarSaidas(String emailAutenticado) {
        Usuario usuario = buscarResponsavel(emailAutenticado);
        List<Movimentacao> saidas = usuario.getPerfil() == Perfil.GERENTE
                ? movimentacaoRepository.findAllByTipoOrderByDataDescIdDesc(TipoMovimentacao.SAIDA)
                : movimentacaoRepository.findAllByTipoAndResponsavelEmailOrderByDataDescIdDesc(
                        TipoMovimentacao.SAIDA, usuario.getEmail());
        return saidas.stream().map(MovimentacaoResumo::de).toList();
    }

    private Usuario buscarResponsavel(String emailAutenticado) {
        return usuarioRepository.findByEmail(emailAutenticado)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private Item buscarItemParaMovimentar(Long id) {
        // O bloqueio dura até a transação terminar: a próxima operação lê o saldo atualizado.
        Item item = itemRepository.buscarPorIdParaAtualizar(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado."));
        if (item.isArquivado()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Item arquivado. Solicite a reativação ao Gerente antes de movimentar.");
        }
        return item;
    }
}
