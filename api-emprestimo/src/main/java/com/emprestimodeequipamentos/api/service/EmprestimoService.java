package com.emprestimodeequipamentos.api.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.emprestimodeequipamentos.api.dto.EmprestimoRequest;
import com.emprestimodeequipamentos.api.dto.EmprestimoResponse;
import com.emprestimodeequipamentos.api.exception.AcessoNegadoException;
import com.emprestimodeequipamentos.api.exception.DadosInvalidosException;
import com.emprestimodeequipamentos.api.exception.RecursoNaoEncontradoException;
import com.emprestimodeequipamentos.api.exception.RegraDeNegocioException;
import com.emprestimodeequipamentos.api.model.Emprestimo;
import com.emprestimodeequipamentos.api.model.Equipamento;
import com.emprestimodeequipamentos.api.model.Pessoa;
import com.emprestimodeequipamentos.api.repository.EmprestimoRepository;
import com.emprestimodeequipamentos.api.repository.EquipamentoRepository;
import com.emprestimodeequipamentos.api.repository.PessoaRepository;

@Service
public class EmprestimoService {

    private final EmprestimoRepository emprestimos;
    private final EquipamentoRepository equipamentos;
    private final PessoaRepository pessoas;

    public EmprestimoService(EmprestimoRepository emprestimos, EquipamentoRepository equipamentos,
            PessoaRepository pessoas) {
        this.emprestimos = emprestimos;
        this.equipamentos = equipamentos;
        this.pessoas = pessoas;
    }

    // ------------------------------------------------------------------ leitura

    @Transactional(readOnly = true)
    public List<EmprestimoResponse> listarTodos() {
        return emprestimos.listarComRelacoes().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<EmprestimoResponse> listarPorMatricula(String matricula) {
        return emprestimos.listarPorMatriculaComRelacoes(matricula).stream().map(this::toResponse).toList();
    }

    /** matricula == null significa "todos" (usado pelo administrador). */
    @Transactional(readOnly = true)
    public List<EmprestimoResponse> listarAtrasados(String matricula) {
        LocalDate hoje = LocalDate.now();
        List<Emprestimo> lista = matricula == null
                ? emprestimos.listarAtrasadosComRelacoes(hoje)
                : emprestimos.listarAtrasadosPorMatriculaComRelacoes(hoje, matricula);
        return lista.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public EmprestimoResponse buscar(Long id) {
        return toResponse(buscarEntidade(id));
    }

    @Transactional(readOnly = true)
    public Emprestimo buscarEntidade(Long id) {
        return emprestimos.buscarComRelacoes(id).orElseThrow(
                () -> new RecursoNaoEncontradoException("Empréstimo " + id + " não encontrado."));
    }

    // ---------------------------------------------------------------- escrita

    /**
     * @param matriculaSolicitante null quando quem cria e administrador;
     *                             caso contrario o emprestimo so pode ser para a propria matricula.
     */
    @Transactional
    public EmprestimoResponse criar(EmprestimoRequest request, String matriculaSolicitante) {
        Pessoa pessoa = resolverPessoa(request);
        if (matriculaSolicitante != null && !matriculaSolicitante.equals(pessoa.getMatricula())) {
            throw new AcessoNegadoException(
                    "Você só pode registrar empréstimos para a sua própria matrícula ("
                            + matriculaSolicitante + ").");
        }

        validarDatas(request.dataEmprestimo(), request.prazoDevolucao());

        Equipamento equipamento = equipamentos.buscarParaAtualizacao(request.equipamentoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Equipamento " + request.equipamentoId() + " não encontrado."));

        if (!equipamento.isDisponivel()) {
            throw new RegraDeNegocioException(
                    "O equipamento '" + equipamento.getNome() + "' não está disponível para empréstimo.");
        }
        if (emprestimos.existsByPessoaMatriculaAndEquipamentoIdAndDevolvidoFalse(
                pessoa.getMatricula(), equipamento.getId())) {
            throw new RegraDeNegocioException(
                    "Esta pessoa já possui um empréstimo ativo deste equipamento.");
        }

        Emprestimo emprestimo = new Emprestimo();
        emprestimo.setPessoa(pessoa);
        emprestimo.setEquipamento(equipamento);
        emprestimo.setDataEmprestimo(request.dataEmprestimo());
        emprestimo.setPrazoDevolucao(request.prazoDevolucao());
        emprestimo.setDevolvido(false);

        equipamento.setDisponivel(false);
        equipamentos.save(equipamento);

        return toResponse(emprestimos.save(emprestimo));
    }

    @Transactional
    public EmprestimoResponse atualizar(Long id, EmprestimoRequest request) {
        Emprestimo emprestimo = buscarEntidade(id);

        if (request.equipamentoId() != null
                && !request.equipamentoId().equals(emprestimo.getEquipamento().getId())) {
            throw new DadosInvalidosException(
                    "Não é permitido trocar o equipamento de um empréstimo existente.");
        }

        validarDatas(request.dataEmprestimo(), request.prazoDevolucao());

        if (request.devolvido() != null && request.devolvido() != emprestimo.isDevolvido()) {
            aplicarDevolucao(emprestimo, request.devolvido());
        }

        emprestimo.setDataEmprestimo(request.dataEmprestimo());
        emprestimo.setPrazoDevolucao(request.prazoDevolucao());
        return toResponse(emprestimos.save(emprestimo));
    }

    /** PATCH /emprestimos/{id}/devolucao */
    @Transactional
    public EmprestimoResponse registrarDevolucao(Long id) {
        Emprestimo emprestimo = buscarEntidade(id);
        if (emprestimo.isDevolvido()) {
            throw new RegraDeNegocioException("O empréstimo " + id + " já foi devolvido.");
        }
        aplicarDevolucao(emprestimo, true);
        return toResponse(emprestimos.save(emprestimo));
    }

    @Transactional
    public void excluir(Long id) {
        Emprestimo emprestimo = buscarEntidade(id);
        if (!emprestimo.isDevolvido()) {
            liberarEquipamento(emprestimo);
        }
        emprestimos.delete(emprestimo);
    }

    // ---------------------------------------------------------------- auxiliares

    private Pessoa resolverPessoa(EmprestimoRequest request) {
        if (request.pessoaId() != null && !request.pessoaId().isBlank()) {
            return pessoas.findById(request.pessoaId().trim())
                    .orElseThrow(() -> new RecursoNaoEncontradoException(
                            "Pessoa " + request.pessoaId() + " não encontrada."));
        }
        if (request.matricula() != null && !request.matricula().isBlank()) {
            String matricula = request.matricula().trim();
            return pessoas.findByMatricula(matricula)
                    .orElseThrow(() -> new RecursoNaoEncontradoException(
                            "Pessoa com a matrícula " + matricula + " não encontrada."));
        }
        throw new DadosInvalidosException("Informe a matrícula (ou o pessoaId) de quem vai receber o equipamento.");
    }

    private void validarDatas(LocalDate dataEmprestimo, LocalDate prazoDevolucao) {
        if (prazoDevolucao.isBefore(dataEmprestimo)) {
            throw new DadosInvalidosException(
                    "O prazo de devolução não pode ser anterior à data do empréstimo.");
        }
    }

    private void aplicarDevolucao(Emprestimo emprestimo, boolean devolvido) {
        if (devolvido) {
            emprestimo.setDevolvido(true);
            liberarEquipamento(emprestimo);
            return;
        }

        Long equipamentoId = emprestimo.getEquipamento().getId();
        if (emprestimos.existsByEquipamentoIdAndDevolvidoFalseAndIdNot(equipamentoId, emprestimo.getId())) {
            throw new RegraDeNegocioException(
                    "O equipamento já está emprestado em outro empréstimo ativo; não é possível reabrir este.");
        }
        emprestimo.setDevolvido(false);
        emprestimo.getEquipamento().setDisponivel(false);
        equipamentos.save(emprestimo.getEquipamento());
    }

    private void liberarEquipamento(Emprestimo emprestimo) {
        Equipamento equipamento = emprestimo.getEquipamento();
        equipamento.setDisponivel(true);
        equipamentos.save(equipamento);
    }

    private EmprestimoResponse toResponse(Emprestimo e) {
        return new EmprestimoResponse(
                e.getId(),
                e.getEquipamento().getId(),
                e.getEquipamento().getNome(),
                e.getPessoa().getId(),
                e.getPessoa().getNome(),
                e.getPessoa().getMatricula(),
                e.getDataEmprestimo(),
                e.getPrazoDevolucao(),
                e.isDevolvido(),
                e.isAtrasado());
    }
}
