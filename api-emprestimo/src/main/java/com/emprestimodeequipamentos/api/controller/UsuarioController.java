package com.emprestimodeequipamentos.api.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;

import com.emprestimodeequipamentos.api.dto.UsuarioAtualResponse;
import com.emprestimodeequipamentos.api.dto.UsuarioRequest;
import com.emprestimodeequipamentos.api.dto.UsuarioResponse;
import com.emprestimodeequipamentos.api.service.AuthService;
import com.emprestimodeequipamentos.api.service.UsuarioService;

import jakarta.validation.Valid;

@RestController
public class UsuarioController {

    private final AuthService auth;
    private final UsuarioService usuarios;

    public UsuarioController(AuthService auth, UsuarioService usuarios) {
        this.auth = auth;
        this.usuarios = usuarios;
    }

    @GetMapping("/usuario-atual")
    public UsuarioAtualResponse usuarioAtual(Authentication authentication) {
        String perfil = auth.isAdmin(authentication) ? "ADMIN" : "USUARIO";
        return new UsuarioAtualResponse(authentication.getName(), perfil,
                auth.matriculaDoUsuario(authentication.getName()));
    }

    @GetMapping("/usuarios")
    public List<UsuarioResponse> listar() {
        return usuarios.listar();
    }

    @PostMapping("/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse criar(@Valid @RequestBody UsuarioRequest request) {
        return usuarios.criar(request);
    }
}
