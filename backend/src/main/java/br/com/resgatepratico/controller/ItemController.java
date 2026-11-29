package br.com.resgatepratico.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.resgatepratico.dto.ItemResumo;
import br.com.resgatepratico.dto.SalvarItemRequest;
import br.com.resgatepratico.service.ItemService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/itens")
public class ItemController {

    private final ItemService itemService;

    public ItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    @GetMapping
    public List<ItemResumo> listar() {
        return itemService.listar();
    }

    @GetMapping("/{id}")
    public ItemResumo buscar(@PathVariable Long id) {
        return itemService.buscar(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ItemResumo criar(@Valid @RequestBody SalvarItemRequest dados) {
        return itemService.criar(dados);
    }

    @PutMapping("/{id}")
    public ItemResumo editar(@PathVariable Long id, @Valid @RequestBody SalvarItemRequest dados) {
        return itemService.editar(id, dados);
    }
}
