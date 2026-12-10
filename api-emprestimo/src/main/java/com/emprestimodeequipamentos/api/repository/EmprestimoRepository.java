package com.emprestimodeequipamentos.api.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.emprestimodeequipamentos.api.model.Emprestimo;

public interface EmprestimoRepository extends JpaRepository<Emprestimo, Long> {

    @EntityGraph(attributePaths = {"pessoa", "equipamento"})
    @Query("select e from Emprestimo e order by e.id asc")
    List<Emprestimo> listarComRelacoes();

    @EntityGraph(attributePaths = {"pessoa", "equipamento"})
    @Query("select e from Emprestimo e where e.pessoa.matricula = :matricula order by e.id asc")
    List<Emprestimo> listarPorMatriculaComRelacoes(@Param("matricula") String matricula);

    @EntityGraph(attributePaths = {"pessoa", "equipamento"})
    @Query("""
            select e from Emprestimo e
            where e.devolvido = false and e.prazoDevolucao < :hoje
            order by e.prazoDevolucao asc
            """)
    List<Emprestimo> listarAtrasadosComRelacoes(@Param("hoje") LocalDate hoje);

    @EntityGraph(attributePaths = {"pessoa", "equipamento"})
    @Query("""
            select e from Emprestimo e
            where e.devolvido = false and e.prazoDevolucao < :hoje
              and e.pessoa.matricula = :matricula
            order by e.prazoDevolucao asc
            """)
    List<Emprestimo> listarAtrasadosPorMatriculaComRelacoes(
            @Param("hoje") LocalDate hoje, @Param("matricula") String matricula);

    @EntityGraph(attributePaths = {"pessoa", "equipamento"})
    @Query("select e from Emprestimo e where e.id = :id")
    Optional<Emprestimo> buscarComRelacoes(@Param("id") Long id);

    boolean existsByEquipamentoIdAndDevolvidoFalse(Long equipamentoId);

    boolean existsByEquipamentoId(Long equipamentoId);

    boolean existsByPessoaId(String pessoaId);

    boolean existsByPessoaMatriculaAndEquipamentoIdAndDevolvidoFalse(String matricula, Long equipamentoId);

    boolean existsByEquipamentoIdAndDevolvidoFalseAndIdNot(Long equipamentoId, Long id);
}
