package com.emprestimodeequipamentos.api.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.emprestimodeequipamentos.api.dto.PessoaRequest;
import com.emprestimodeequipamentos.api.dto.PessoaCadastroRequest;
import com.emprestimodeequipamentos.api.dto.PessoaResponse;
import com.emprestimodeequipamentos.api.exception.DadosInvalidosException;
import com.emprestimodeequipamentos.api.exception.RecursoNaoEncontradoException;
import com.emprestimodeequipamentos.api.exception.RegraDeNegocioException;
import com.emprestimodeequipamentos.api.model.Pessoa;
import com.emprestimodeequipamentos.api.model.Usuario;
import com.emprestimodeequipamentos.api.repository.EmprestimoRepository;
import com.emprestimodeequipamentos.api.repository.PessoaRepository;
import com.emprestimodeequipamentos.api.repository.UsuarioRepository;

@Service
public class PessoaService {

    private final PessoaRepository pessoas;
    private final EmprestimoRepository emprestimos;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;

    public PessoaService(PessoaRepository pessoas, EmprestimoRepository emprestimos,
            UsuarioRepository usuarios, PasswordEncoder passwordEncoder) {
        this.pessoas = pessoas;
        this.emprestimos = emprestimos;
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<PessoaResponse> listar() {
        return pessoas.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PessoaResponse buscar(String id) {
        return toResponse(buscarEntidade(id));
    }

    @Transactional(readOnly = true)
    public Pessoa buscarEntidade(String id) {
        return pessoas.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pessoa " + id + " não encontrada."));
    }

    @Transactional
    public PessoaResponse criar(PessoaRequest request) {
        String matricula = normalizar(request.matricula());
        String email = normalizar(request.email());

        if (pessoas.existsByMatricula(matricula)) {
            throw new RegraDeNegocioException("Já existe uma pessoa com a matrícula " + matricula + ".");
        }
        if (pessoas.existsByEmailIgnoreCase(email)) {
            throw new RegraDeNegocioException("Já existe uma pessoa com o e-mail " + email + ".");
        }

        Pessoa pessoa = new Pessoa();
        pessoa.setNome(normalizar(request.nome()));
        pessoa.setMatricula(matricula);
        pessoa.setEmail(email);
        return toResponse(pessoas.save(pessoa));
    }

    /** Cria a pessoa e sua conta de acesso em uma única transação. */
    @Transactional
    public PessoaResponse criarComAcesso(PessoaCadastroRequest request) {
        String matricula = normalizar(request.matricula());
        String email = normalizar(request.email());
        String login = normalizar(request.nomeUsuario());

        if (pessoas.existsByMatricula(matricula)) {
            throw new RegraDeNegocioException("Já existe uma pessoa com a matrícula " + matricula + ".");
        }
        if (pessoas.existsByEmailIgnoreCase(email)) {
            throw new RegraDeNegocioException("Já existe uma pessoa com o e-mail " + email + ".");
        }
        if (usuarios.existsByNomeUsuario(login)) {
            throw new RegraDeNegocioException("Já existe um usuário com o login '" + login + "'.");
        }
        if (usuarios.existsByMatricula(matricula)) {
            throw new RegraDeNegocioException("Já existe uma conta vinculada à matrícula " + matricula + ".");
        }

        Pessoa pessoa = new Pessoa();
        pessoa.setNome(normalizar(request.nome()));
        pessoa.setMatricula(matricula);
        pessoa.setEmail(email);
        pessoa = pessoas.saveAndFlush(pessoa);

        Usuario usuario = new Usuario();
        usuario.setNomeUsuario(login);
        usuario.setSenha(passwordEncoder.encode(request.senha()));
        usuario.setPerfil("USUARIO");
        usuario.setMatricula(matricula);
        usuarios.save(usuario);

        return toResponse(pessoa);
    }

    @Transactional
    public PessoaResponse atualizar(String id, PessoaRequest request) {
        Pessoa pessoa = buscarEntidade(id);
        String matricula = normalizar(request.matricula());
        String email = normalizar(request.email());

        if (pessoas.existsByMatriculaAndIdNot(matricula, id)) {
            throw new RegraDeNegocioException("Já existe outra pessoa com a matrícula " + matricula + ".");
        }
        if (pessoas.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new RegraDeNegocioException("Já existe outra pessoa com o e-mail " + email + ".");
        }

        pessoa.setNome(normalizar(request.nome()));
        pessoa.setMatricula(matricula);
        pessoa.setEmail(email);
        return toResponse(pessoas.save(pessoa));
    }

    @Transactional
    public void excluir(String id) {
        Pessoa pessoa = buscarEntidade(id);
        if (emprestimos.existsByPessoaId(id)) {
            throw new RegraDeNegocioException(
                    "Não é possível excluir a pessoa " + pessoa.getMatricula()
                            + ": existem empréstimos vinculados a ela.");
        }
        if (usuarios.existsByMatricula(pessoa.getMatricula())) {
            throw new RegraDeNegocioException(
                    "Não é possível excluir a pessoa: existe um usuário vinculado à matrícula "
                            + pessoa.getMatricula() + ".");
        }
        pessoas.delete(pessoa);
    }

    private String normalizar(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new DadosInvalidosException("Preencha nome, matrícula e e-mail.");
        }
        return valor.trim();
    }

    private PessoaResponse toResponse(Pessoa p) {
        return new PessoaResponse(p.getId(), p.getNome(), p.getMatricula(), p.getEmail());
    }
}
