package com.emprestimodeequipamentos.api.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.emprestimodeequipamentos.api.dto.PessoaRequest;
import com.emprestimodeequipamentos.api.dto.PessoaCadastroRequest;
import com.emprestimodeequipamentos.api.dto.PessoaResponse;
import com.emprestimodeequipamentos.api.service.PessoaService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/pessoas")
public class PessoaController {

    private final PessoaService pessoas;

    public PessoaController(PessoaService pessoas) {
        this.pessoas = pessoas;
    }

    @GetMapping
    public List<PessoaResponse> listar() {
        return pessoas.listar();
    }

    @GetMapping("/{id}")
    public PessoaResponse buscar(@PathVariable String id) {
        return pessoas.buscar(id);
    }

    @PostMapping
    public ResponseEntity<PessoaResponse> criar(@Valid @RequestBody PessoaRequest request) {
        PessoaResponse criada = pessoas.criar(request);
        URI localizacao = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criada.id())
                .toUri();
        return ResponseEntity.created(localizacao).body(criada);
    }

    /** Cria uma pessoa e a conta de usuário comum vinculada à matrícula. */
    @PostMapping("/com-acesso")
    public ResponseEntity<PessoaResponse> criarComAcesso(@Valid @RequestBody PessoaCadastroRequest request) {
        PessoaResponse criada = pessoas.criarComAcesso(request);
        URI localizacao = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/pessoas/{id}")
                .buildAndExpand(criada.id())
                .toUri();
        return ResponseEntity.created(localizacao).body(criada);
    }

    @PutMapping("/{id}")
    public PessoaResponse atualizar(@PathVariable String id,
            @Valid @RequestBody PessoaRequest request) {
        return pessoas.atualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable String id) {
        pessoas.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
