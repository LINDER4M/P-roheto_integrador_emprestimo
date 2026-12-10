package com.emprestimodeequipamentos.api.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.emprestimodeequipamentos.api.model.Pessoa;

public interface PessoaRepository extends JpaRepository<Pessoa, String> {

    Optional<Pessoa> findByMatricula(String matricula);

    boolean existsByMatricula(String matricula);

    boolean existsByMatriculaAndIdNot(String matricula, String id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, String id);
}
