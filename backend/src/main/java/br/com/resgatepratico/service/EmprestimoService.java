package br.com.resgatepratico.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import br.com.resgatepratico.dto.DevolucaoResponse;
import br.com.resgatepratico.dto.EmprestimoResumo;
import br.com.resgatepratico.dto.ItemResumo;
import br.com.resgatepratico.dto.MovimentacaoResumo;
import br.com.resgatepratico.model.Emprestimo;
import br.com.resgatepratico.model.Item;
import br.com.resgatepratico.model.Movimentacao;
import br.com.resgatepratico.model.Perfil;
import br.com.resgatepratico.model.Usuario;
import br.com.resgatepratico.repository.EmprestimoRepository;
import br.com.resgatepratico.repository.ItemRepository;
import br.com.resgatepratico.repository.MovimentacaoRepository;
import br.com.resgatepratico.repository.UsuarioRepository;

@Service
public class EmprestimoService {

    private final EmprestimoRepository emprestimos;
    private final ItemRepository itens;
    private final MovimentacaoRepository movimentacoes;
    private final UsuarioRepository usuarios;

    public EmprestimoService(EmprestimoRepository emprestimos, ItemRepository itens,
            MovimentacaoRepository movimentacoes, UsuarioRepository usuarios) {
        this.emprestimos = emprestimos;
        this.itens = itens;
        this.movimentacoes = movimentacoes;
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<EmprestimoResumo> listar(String email) {
        Usuario usuario = buscarUsuario(email);
        List<Emprestimo> lista = usuario.getPerfil() == Perfil.GERENTE
                ? emprestimos.findAllByOrderByIdDesc()
                : emprestimos.findAllBySaidaResponsavelEmailOrderByIdDesc(usuario.getEmail());
        return lista.stream().map(EmprestimoResumo::de).toList();
    }

    @Transactional
    public DevolucaoResponse devolver(Long id, int quantidade, String email) {
        Usuario autor = buscarUsuario(email);
        // Bloqueia a pendência antes de calcular o limite e o item antes de repor o saldo.
        Emprestimo emprestimo = emprestimos.buscarParaDevolver(id)
                .orElseThrow(EmprestimoService::emprestimoNaoEncontrado);
        Movimentacao saida = emprestimo.getSaida();
        if (autor.getPerfil() != Perfil.GERENTE && !saida.getResponsavel().getEmail().equals(autor.getEmail())) {
            throw emprestimoNaoEncontrado();
        }
        int pendente = emprestimo.getQuantidadePendente();
        if (quantidade > pendente) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    pendente == 0 ? "O empréstimo já está encerrado." : "Quantidade pendente: " + pendente + ".");
        }
        Item item = itens.buscarPorIdParaAtualizar(saida.getItem().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item não encontrado."));
        if (quantidade > Integer.MAX_VALUE - item.getQuantidadeDisponivel()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A devolução ultrapassa a capacidade do saldo do item.");
        }

        emprestimo.registrarDevolucao(quantidade);
        item.registrarEntrada(quantidade);
        Movimentacao registro = movimentacoes.save(Movimentacao.devolucao(emprestimo, item, autor, quantidade));
        return new DevolucaoResponse(EmprestimoResumo.de(emprestimo), ItemResumo.de(item), MovimentacaoResumo.de(registro));
    }

    private Usuario buscarUsuario(String email) {
        return usuarios.findByEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Entre novamente no sistema."));
    }

    private static ResponseStatusException emprestimoNaoEncontrado() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Empréstimo não encontrado.");
    }
}
