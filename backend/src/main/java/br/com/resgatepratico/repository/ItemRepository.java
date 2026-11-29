package br.com.resgatepratico.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.resgatepratico.model.Item;
import jakarta.persistence.LockModeType;

public interface ItemRepository extends JpaRepository<Item, Long> {

    long countByQuantidadeDisponivel(int quantidadeDisponivel);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from Item item where item.id = :id")
    Optional<Item> buscarPorIdParaAtualizar(@Param("id") Long id);
}
