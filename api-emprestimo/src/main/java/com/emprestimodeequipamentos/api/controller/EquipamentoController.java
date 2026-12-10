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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.emprestimodeequipamentos.api.dto.EquipamentoRequest;
import com.emprestimodeequipamentos.api.dto.EquipamentoResponse;
import com.emprestimodeequipamentos.api.service.EquipamentoService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/equipamentos")
public class EquipamentoController {

    private final EquipamentoService equipamentos;

    public EquipamentoController(EquipamentoService equipamentos) {
        this.equipamentos = equipamentos;
    }

    @GetMapping
    public List<EquipamentoResponse> listar(
            @RequestParam(name = "disponiveis", required = false) Boolean somenteDisponiveis) {
        return equipamentos.listar(somenteDisponiveis);
    }

    @GetMapping("/{id}")
    public EquipamentoResponse buscar(@PathVariable Long id) {
        return equipamentos.buscar(id);
    }

    @PostMapping
    public ResponseEntity<EquipamentoResponse> criar(@Valid @RequestBody EquipamentoRequest request) {
        EquipamentoResponse criado = equipamentos.criar(request);
        URI localizacao = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criado.id())
                .toUri();
        return ResponseEntity.created(localizacao).body(criado);
    }

    @PutMapping("/{id}")
    public EquipamentoResponse atualizar(@PathVariable Long id,
            @Valid @RequestBody EquipamentoRequest request) {
        return equipamentos.atualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        equipamentos.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
