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

@Service
public class ItemService {

    private final ItemRepository itemRepository;

    public ItemService(ItemRepository itemRepository) {
        this.itemRepository = itemRepository;
    }

    @Transactional(readOnly = true)
    public List<ItemResumo> listar() {
        return itemRepository.findAll(Sort.by("nome"))
                .stream()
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
        item.atualizarDados(dados.nome().trim(), dados.categoria().trim());
        if (dados.retornavel() != null) {
            item.definirRetornavel(dados.retornavel());
        }
        return ItemResumo.de(itemRepository.save(item));
    }

    private Item buscarItem(Long id) {
        return itemRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado."));
    }
}
