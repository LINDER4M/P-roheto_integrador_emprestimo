package com.emprestimodeequipamentos.api.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.emprestimodeequipamentos.api.dto.EmprestimoRequest;
import com.emprestimodeequipamentos.api.dto.EmprestimoResponse;
import com.emprestimodeequipamentos.api.exception.AcessoNegadoException;
import com.emprestimodeequipamentos.api.service.AuthService;
import com.emprestimodeequipamentos.api.service.EmprestimoService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/emprestimos")
public class EmprestimoController {

    private final EmprestimoService emprestimos;
    private final AuthService auth;

    public EmprestimoController(EmprestimoService emprestimos, AuthService auth) {
        this.emprestimos = emprestimos;
        this.auth = auth;
    }

    /** Historico completo - somente ADMIN (garantido no SecurityConfig). */
    @GetMapping
    public List<EmprestimoResponse> listar() {
        return emprestimos.listarTodos();
    }

    /** Emprestimos do usuario logado. Para o ADMIN devolve o historico completo. */
    @GetMapping("/meus")
    public List<EmprestimoResponse> listarMeus(Authentication authentication) {
        if (auth.isAdmin(authentication)) {
            return emprestimos.listarTodos();
        }
        return emprestimos.listarPorMatricula(auth.exigirMatricula(authentication.getName()));
    }

    /** Emprestimos atrasados: o ADMIN ve todos, o usuario ve apenas os seus. */
    @GetMapping("/atrasados")
    public List<EmprestimoResponse> listarAtrasados(Authentication authentication) {
        if (auth.isAdmin(authentication)) {
            return emprestimos.listarAtrasados(null);
        }
        return emprestimos.listarAtrasados(auth.exigirMatricula(authentication.getName()));
    }

    /** Detalhe: ADMIN ve qualquer um; o usuario apenas os proprios. */
    @GetMapping("/{id}")
    public EmprestimoResponse buscar(@PathVariable Long id, Authentication authentication) {
        EmprestimoResponse resposta = emprestimos.buscar(id);
        verificarPropriedade(resposta, authentication);
        return resposta;
    }

    /** Cadastro: ADMIN para qualquer pessoa; usuario apenas para a propria matricula. */
    @PostMapping
    public ResponseEntity<EmprestimoResponse> criar(@Valid @RequestBody EmprestimoRequest request,
            Authentication authentication) {
        String matriculaSolicitante = auth.isAdmin(authentication)
                ? null
                : auth.exigirMatricula(authentication.getName());

        EmprestimoResponse criado = emprestimos.criar(request, matriculaSolicitante);

        URI localizacao = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criado.id())
                .toUri();
        return ResponseEntity.created(localizacao).body(criado);
    }

    /** Alteracao de datas / reabertura - somente ADMIN (SecurityConfig). */
    @PutMapping("/{id}")
    public EmprestimoResponse atualizar(@PathVariable Long id,
            @Valid @RequestBody EmprestimoRequest request) {
        return emprestimos.atualizar(id, request);
    }

    /** Registro de devolucao: ADMIN ou o dono do emprestimo. */
    @PatchMapping("/{id}/devolucao")
    public EmprestimoResponse registrarDevolucao(@PathVariable Long id, Authentication authentication) {
        verificarPropriedade(emprestimos.buscar(id), authentication);
        return emprestimos.registrarDevolucao(id);
    }

    /** Exclusao - somente ADMIN (SecurityConfig). */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        emprestimos.excluir(id);
        return ResponseEntity.noContent().build();
    }

    private void verificarPropriedade(EmprestimoResponse emprestimo, Authentication authentication) {
        if (auth.isAdmin(authentication)) {
            return;
        }
        String matricula = auth.exigirMatricula(authentication.getName());
        if (!matricula.equals(emprestimo.matricula())) {
            throw new AcessoNegadoException("Você não tem permissão para acessar este empréstimo.");
        }
    }
}
