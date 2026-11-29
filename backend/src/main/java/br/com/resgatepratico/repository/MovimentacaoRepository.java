package br.com.resgatepratico.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.resgatepratico.model.Movimentacao;
import br.com.resgatepratico.model.TipoMovimentacao;

public interface MovimentacaoRepository extends JpaRepository<Movimentacao, Long> {

    @EntityGraph(attributePaths = {"item", "responsavel"})
    List<Movimentacao> findTop5ByOrderByDataDescIdDesc();

    @Query("select count(m) from Movimentacao m where m.tipo = :tipo and m.data >= :inicio and m.data < :fim")
    long contarPorTipoNoPeriodo(@Param("tipo") TipoMovimentacao tipo,
            @Param("inicio") Instant inicio, @Param("fim") Instant fim);

    @Query("""
            select count(m) from Movimentacao m
            where m.tipo = :tipo and m.responsavel.email = :email and m.data >= :inicio and m.data < :fim
            """)
    long contarPorTipoDoUsuarioNoPeriodo(@Param("tipo") TipoMovimentacao tipo, @Param("email") String email,
            @Param("inicio") Instant inicio, @Param("fim") Instant fim);

    @EntityGraph(attributePaths = {"item", "responsavel", "emprestimo", "emprestimo.saida"})
    List<Movimentacao> findAllByOrderByDataDescIdDesc();

    @EntityGraph(attributePaths = {"item", "responsavel"})
    List<Movimentacao> findAllByTipoOrderByDataDescIdDesc(TipoMovimentacao tipo);

    @EntityGraph(attributePaths = {"item", "responsavel"})
    List<Movimentacao> findAllByTipoAndResponsavelEmailOrderByDataDescIdDesc(TipoMovimentacao tipo, String email);
}
