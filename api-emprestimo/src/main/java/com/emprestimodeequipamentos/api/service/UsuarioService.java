package com.emprestimodeequipamentos.api.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.emprestimodeequipamentos.api.dto.UsuarioRequest;
import com.emprestimodeequipamentos.api.dto.UsuarioResponse;
import com.emprestimodeequipamentos.api.exception.DadosInvalidosException;
import com.emprestimodeequipamentos.api.exception.RecursoNaoEncontradoException;
import com.emprestimodeequipamentos.api.exception.RegraDeNegocioException;
import com.emprestimodeequipamentos.api.model.Usuario;
import com.emprestimodeequipamentos.api.repository.PessoaRepository;
import com.emprestimodeequipamentos.api.repository.UsuarioRepository;

@Service
public class UsuarioService {
    private final UsuarioRepository usuarios;
    private final PessoaRepository pessoas;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarios, PessoaRepository pessoas, PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.pessoas = pessoas;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {
        return usuarios.findAll().stream().map(this::resposta).toList();
    }

    @Transactional
    public UsuarioResponse criar(UsuarioRequest request) {
        String login = request.nomeUsuario().trim();
        String perfil = request.perfil().trim().toUpperCase();
        String matricula = request.matricula() == null || request.matricula().isBlank()
                ? null : request.matricula().trim();

        if (usuarios.existsByNomeUsuario(login)) {
            throw new RegraDeNegocioException("Já existe um usuário com o login '" + login + "'.");
        }

        if ("USUARIO".equals(perfil) && matricula == null) {
            throw new DadosInvalidosException("Para o perfil USUARIO, informe uma matrícula cadastrada em Pessoas.");
        }
        if (matricula != null) {
            if (!pessoas.existsByMatricula(matricula)) {
                throw new RecursoNaoEncontradoException("Não existe pessoa cadastrada com a matrícula " + matricula + ". Cadastre a pessoa primeiro.");
            }
            if (usuarios.existsByMatricula(matricula)) {
                throw new RegraDeNegocioException("Já existe um usuário vinculado à matrícula " + matricula + ".");
            }
        }

        Usuario usuario = new Usuario();
        usuario.setNomeUsuario(login);
        usuario.setSenha(passwordEncoder.encode(request.senha()));
        usuario.setPerfil(perfil);
        usuario.setMatricula(matricula);
        return resposta(usuarios.save(usuario));
    }

    private UsuarioResponse resposta(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNomeUsuario(), usuario.getPerfil(), usuario.getMatricula());
    }
}
