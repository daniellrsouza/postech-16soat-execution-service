package com.fiap.execution.application.ports.out;

import com.fiap.execution.domain.model.Peca;
import com.fiap.execution.domain.model.Servico;

import java.util.List;
import java.util.Optional;

public interface CatalogoRepositoryPort {
    Servico salvar(Servico servico);

    Optional<Servico> buscarServico(String id);

    List<Servico> listarServicos();

    Peca salvar(Peca peca);

    Optional<Peca> buscarPeca(String id);

    List<Peca> listarPecas();
}
