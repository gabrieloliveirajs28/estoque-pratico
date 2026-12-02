package br.com.resgatepratico.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.resgatepratico.model.Emprestimo;
import br.com.resgatepratico.dto.PendenciasEmprestimosResumo;
import jakarta.persistence.LockModeType;

public interface EmprestimoRepository extends JpaRepository<Emprestimo, Long> {

    @Query("""
            select count(e) > 0 from Emprestimo e
            where e.saida.item.id = :itemId and e.saida.quantidade > e.quantidadeDevolvida
            """)
    boolean existeAbertoDoItem(@Param("itemId") Long itemId);

    @EntityGraph(attributePaths = {"saida", "saida.item", "saida.responsavel"})
    List<Emprestimo> findAllByOrderByIdDesc();

    @EntityGraph(attributePaths = {"saida", "saida.item", "saida.responsavel"})
    List<Emprestimo> findAllBySaidaResponsavelEmailOrderByIdDesc(String email);

    @Query("""
            select new br.com.resgatepratico.dto.PendenciasEmprestimosResumo(
                count(e), coalesce(sum(e.saida.quantidade - e.quantidadeDevolvida), 0))
            from Emprestimo e where e.saida.quantidade > e.quantidadeDevolvida
            """)
    PendenciasEmprestimosResumo resumirPendencias();

    @Query("""
            select new br.com.resgatepratico.dto.PendenciasEmprestimosResumo(
                count(e), coalesce(sum(e.saida.quantidade - e.quantidadeDevolvida), 0))
            from Emprestimo e where e.saida.quantidade > e.quantidadeDevolvida
                and e.saida.responsavel.email = :email
            """)
    PendenciasEmprestimosResumo resumirPendenciasDoUsuario(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Emprestimo e where e.id = :id")
    Optional<Emprestimo> buscarParaDevolver(@Param("id") Long id);
}
