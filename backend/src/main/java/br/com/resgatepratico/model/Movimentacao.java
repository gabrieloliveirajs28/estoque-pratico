package br.com.resgatepratico.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "movimentacoes")
public class Movimentacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "responsavel_id", nullable = false)
    private Usuario responsavel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "emprestimo_id")
    private Emprestimo emprestimo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimentacao tipo;

    @Column(nullable = false)
    private int quantidade;

    @Column(nullable = false)
    private Instant data;

    protected Movimentacao() {
        // Construtor exigido pelo JPA.
    }

    public Movimentacao(Item item, Usuario responsavel, int quantidade, TipoMovimentacao tipo) {
        this.item = item;
        this.responsavel = responsavel;
        this.tipo = tipo;
        this.quantidade = quantidade;
        this.data = Instant.now();
    }

    public Long getId() { return id; }
    public Emprestimo getEmprestimo() { return emprestimo; }
    public Item getItem() { return item; }
    public Usuario getResponsavel() { return responsavel; }
    public TipoMovimentacao getTipo() { return tipo; }
    public int getQuantidade() { return quantidade; }
    public Instant getData() { return data; }

    public static Movimentacao devolucao(Emprestimo emprestimo, Item item, Usuario responsavel, int quantidade) {
        Movimentacao devolucao = new Movimentacao(item, responsavel, quantidade, TipoMovimentacao.DEVOLUCAO);
        devolucao.emprestimo = emprestimo;
        return devolucao;
    }
}
