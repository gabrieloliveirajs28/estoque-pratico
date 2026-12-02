package br.com.resgatepratico.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.resgatepratico.model.Item;
import jakarta.persistence.LockModeType;

public interface ItemRepository extends JpaRepository<Item, Long> {

    List<Item> findAllByArquivado(boolean arquivado, Sort ordenacao);

    long countByArquivadoFalse();

    long countByArquivadoFalseAndQuantidadeDisponivel(int quantidadeDisponivel);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from Item item where item.id = :id")
    Optional<Item> buscarPorIdParaAtualizar(@Param("id") Long id);
}
