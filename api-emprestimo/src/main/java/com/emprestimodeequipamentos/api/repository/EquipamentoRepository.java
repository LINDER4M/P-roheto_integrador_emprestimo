package com.emprestimodeequipamentos.api.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.emprestimodeequipamentos.api.model.Equipamento;

import jakarta.persistence.LockModeType;

public interface EquipamentoRepository extends JpaRepository<Equipamento, Long> {

    /**
     * Trava a linha do equipamento durante a criacao do emprestimo, evitando
     * que duas requisicoes simultaneas emprestem o mesmo equipamento.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Equipamento e where e.id = :id")
    Optional<Equipamento> buscarParaAtualizacao(@Param("id") Long id);

    List<Equipamento> findByDisponivelTrueOrderByNomeAsc();

    boolean existsByNomeIgnoreCaseAndTipoIgnoreCase(String nome, String tipo);
}
