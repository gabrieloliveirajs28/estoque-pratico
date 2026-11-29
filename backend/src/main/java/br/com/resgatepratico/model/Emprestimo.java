package br.com.resgatepratico.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "emprestimos")
public class Emprestimo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "saida_id", nullable = false, unique = true)
    private Movimentacao saida;

    @Column(nullable = false)
    private int quantidadeDevolvida;

    protected Emprestimo() {
        // Construtor exigido pelo JPA.
    }

    public Emprestimo(Movimentacao saida) {
        if (saida.getTipo() != TipoMovimentacao.SAIDA || saida.getQuantidade() <= 0) {
            throw new IllegalArgumentException("O empréstimo deve partir de uma saída válida.");
        }
        this.saida = saida;
    }

    public void registrarDevolucao(int quantidade) {
        if (quantidade <= 0 || quantidade > getQuantidadePendente()) {
            throw new IllegalArgumentException("A devolução deve ser positiva e não ultrapassar a pendência.");
        }
        quantidadeDevolvida += quantidade;
    }

    public int getQuantidadePendente() {
        return saida.getQuantidade() - quantidadeDevolvida;
    }

    public boolean isAberto() { return getQuantidadePendente() > 0; }
    public Long getId() { return id; }
    public Movimentacao getSaida() { return saida; }
    public int getQuantidadeDevolvida() { return quantidadeDevolvida; }
}
