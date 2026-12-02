package br.com.resgatepratico.model;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "itens")
public class Item {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private String categoria;

    @Column(name = "quantidade_disponivel", nullable = false)
    private int quantidadeDisponivel;

    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean retornavel;

    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean arquivado;

    protected Item() {
        // Construtor exigido pelo JPA.
    }

    public Item(String nome, String categoria) {
        this.nome = nome;
        this.categoria = categoria;
        this.quantidadeDisponivel = 0;
    }

    public void atualizarDados(String nome, String categoria) {
        this.nome = nome;
        this.categoria = categoria;
    }

    public void definirRetornavel(boolean retornavel) {
        this.retornavel = retornavel;
    }

    public boolean isRetornavel() {
        return retornavel;
    }

    public boolean isArquivado() {
        return arquivado;
    }

    public void definirArquivado(boolean arquivado) {
        this.arquivado = arquivado;
    }

    public void registrarEntrada(int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade deve ser maior que zero.");
        }
        this.quantidadeDisponivel = Math.addExact(this.quantidadeDisponivel, quantidade);
    }

    public void registrarSaida(int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade deve ser maior que zero.");
        }
        if (quantidade > this.quantidadeDisponivel) {
            throw new IllegalArgumentException("Quantidade insuficiente em estoque.");
        }
        this.quantidadeDisponivel -= quantidade;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getCategoria() {
        return categoria;
    }

    public int getQuantidadeDisponivel() {
        return quantidadeDisponivel;
    }
}
