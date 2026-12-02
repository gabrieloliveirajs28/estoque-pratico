package br.com.resgatepratico.service;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import br.com.resgatepratico.dto.ItemResumo;
import br.com.resgatepratico.dto.SalvarItemRequest;
import br.com.resgatepratico.model.Item;
import br.com.resgatepratico.repository.ItemRepository;
import br.com.resgatepratico.repository.EmprestimoRepository;

@Service
public class ItemService {

    private final ItemRepository itemRepository;
    private final EmprestimoRepository emprestimoRepository;

    public ItemService(ItemRepository itemRepository, EmprestimoRepository emprestimoRepository) {
        this.itemRepository = itemRepository;
        this.emprestimoRepository = emprestimoRepository;
    }

    @Transactional(readOnly = true)
    public List<ItemResumo> listar(String situacao) {
        Sort ordenacao = Sort.by("nome").and(Sort.by("id"));
        List<Item> itens = switch (situacao) {
            case "ativos" -> itemRepository.findAllByArquivado(false, ordenacao);
            case "arquivados" -> itemRepository.findAllByArquivado(true, ordenacao);
            case "todos" -> itemRepository.findAll(ordenacao);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Situação inválida. Use ativos, arquivados ou todos.");
        };
        return itens.stream()
                .map(ItemResumo::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public ItemResumo buscar(Long id) {
        return ItemResumo.de(buscarItem(id));
    }

    @Transactional
    public ItemResumo criar(SalvarItemRequest dados) {
        Item item = new Item(dados.nome().trim(), dados.categoria().trim());
        item.definirRetornavel(Boolean.TRUE.equals(dados.retornavel()));
        return ItemResumo.de(itemRepository.save(item));
    }

    @Transactional
    public ItemResumo editar(Long id, SalvarItemRequest dados) {
        // Usa o mesmo bloqueio das movimentações para preservar o saldo ao editar os dados.
        Item item = itemRepository.buscarPorIdParaAtualizar(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado."));
        if (item.isArquivado()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Item arquivado. Reative-o antes de editar.");
        }
        item.atualizarDados(dados.nome().trim(), dados.categoria().trim());
        if (dados.retornavel() != null) {
            item.definirRetornavel(dados.retornavel());
        }
        return ItemResumo.de(itemRepository.save(item));
    }

    @Transactional
    public ItemResumo definirArquivado(Long id, boolean arquivado) {
        // O mesmo bloqueio das entradas, saídas e devoluções protege a situação e o saldo.
        Item item = itemRepository.buscarPorIdParaAtualizar(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado."));
        if (arquivado && !item.isArquivado()) {
            if (item.getQuantidadeDisponivel() != 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Para arquivar, o item precisa estar com saldo zero.");
            }
            if (emprestimoRepository.existeAbertoDoItem(id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Não é possível arquivar um item com empréstimos abertos.");
            }
        }
        item.definirArquivado(arquivado);
        return ItemResumo.de(itemRepository.save(item));
    }

    private Item buscarItem(Long id) {
        return itemRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado."));
    }
}
