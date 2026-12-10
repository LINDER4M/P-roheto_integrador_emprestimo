package com.emprestimodeequipamentos.api.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.emprestimodeequipamentos.api.dto.EquipamentoRequest;
import com.emprestimodeequipamentos.api.dto.EquipamentoResponse;
import com.emprestimodeequipamentos.api.exception.RecursoNaoEncontradoException;
import com.emprestimodeequipamentos.api.exception.RegraDeNegocioException;
import com.emprestimodeequipamentos.api.model.Equipamento;
import com.emprestimodeequipamentos.api.repository.EmprestimoRepository;
import com.emprestimodeequipamentos.api.repository.EquipamentoRepository;

@Service
public class EquipamentoService {

    private final EquipamentoRepository equipamentos;
    private final EmprestimoRepository emprestimos;

    public EquipamentoService(EquipamentoRepository equipamentos, EmprestimoRepository emprestimos) {
        this.equipamentos = equipamentos;
        this.emprestimos = emprestimos;
    }

    @Transactional(readOnly = true)
    public List<EquipamentoResponse> listar(Boolean somenteDisponiveis) {
        List<Equipamento> lista = Boolean.TRUE.equals(somenteDisponiveis)
                ? equipamentos.findByDisponivelTrueOrderByNomeAsc()
                : equipamentos.findAll();
        return lista.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public EquipamentoResponse buscar(Long id) {
        return toResponse(buscarEntidade(id));
    }

    @Transactional(readOnly = true)
    public Equipamento buscarEntidade(Long id) {
        return equipamentos.findById(id).orElseThrow(
                () -> new RecursoNaoEncontradoException("Equipamento " + id + " não encontrado."));
    }

    @Transactional
    public EquipamentoResponse criar(EquipamentoRequest request) {
        Equipamento equipamento = new Equipamento();
        equipamento.setNome(request.nome().trim());
        equipamento.setTipo(request.tipo().trim());
        equipamento.setDisponivel(request.disponivel() == null || request.disponivel());
        return toResponse(equipamentos.save(equipamento));
    }

    @Transactional
    public EquipamentoResponse atualizar(Long id, EquipamentoRequest request) {
        Equipamento equipamento = buscarEntidade(id);
        boolean novoDisponivel = request.disponivel() == null || request.disponivel();

        if (novoDisponivel && emprestimos.existsByEquipamentoIdAndDevolvidoFalse(id)) {
            throw new RegraDeNegocioException(
                    "O equipamento possui empréstimo ativo e não pode ser marcado como disponível.");
        }

        equipamento.setNome(request.nome().trim());
        equipamento.setTipo(request.tipo().trim());
        equipamento.setDisponivel(novoDisponivel);
        return toResponse(equipamentos.save(equipamento));
    }

    @Transactional
    public void excluir(Long id) {
        Equipamento equipamento = buscarEntidade(id);

        if (emprestimos.existsByEquipamentoIdAndDevolvidoFalse(id)) {
            throw new RegraDeNegocioException(
                    "O equipamento possui empréstimo ativo e não pode ser excluído.");
        }
        if (emprestimos.existsByEquipamentoId(id)) {
            throw new RegraDeNegocioException(
                    "Não é possível excluir o equipamento " + equipamento.getNome()
                            + ": existe histórico de empréstimos vinculado a ele.");
        }
        equipamentos.delete(equipamento);
    }

    private EquipamentoResponse toResponse(Equipamento e) {
        return new EquipamentoResponse(e.getId(), e.getNome(), e.getTipo(), e.isDisponivel());
    }
}
