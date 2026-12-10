package com.emprestimodeequipamentos.api.service;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.emprestimodeequipamentos.api.exception.AcessoNegadoException;
import com.emprestimodeequipamentos.api.model.Usuario;
import com.emprestimodeequipamentos.api.repository.UsuarioRepository;

/** Regras de identificacao/perfil do usuario logado. */
@Service
public class AuthService {

    private final UsuarioRepository usuarios;

    public AuthService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    public boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    @Transactional(readOnly = true)
    public String matriculaDoUsuario(String login) {
        if (login == null || login.isBlank()) {
            return null;
        }
        return usuarios.findByNomeUsuario(login)
                .map(Usuario::getMatricula)
                .filter(m -> m != null && !m.isBlank())
                .orElse(null);
    }

    /** Usado nas operacoes em que o usuario comum precisa estar ligado a uma pessoa. */
    @Transactional(readOnly = true)
    public String exigirMatricula(String login) {
        String matricula = matriculaDoUsuario(login);
        if (matricula == null) {
            throw new AcessoNegadoException(
                    "O usuário '" + login + "' não possui matrícula vinculada. Procure um administrador.");
        }
        return matricula;
    }
}
