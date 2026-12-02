package br.com.resgatepratico.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import br.com.resgatepratico.dto.ArquivamentoItemRequest;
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
    public List<ItemResumo> listar(@RequestParam(defaultValue = "ativos") String situacao) {
        return itemService.listar(situacao);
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

    @PutMapping("/{id}/arquivamento")
    public ItemResumo definirArquivado(@PathVariable Long id, @Valid @RequestBody ArquivamentoItemRequest dados) {
        return itemService.definirArquivado(id, dados.arquivado());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail erroDeItem(ResponseStatusException falha) {
        return ProblemDetail.forStatusAndDetail(falha.getStatusCode(), falha.getReason());
    }
}
