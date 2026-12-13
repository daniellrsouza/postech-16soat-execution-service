package com.fiap.execution.application.ports.out;

import com.fiap.execution.domain.model.OrdemExecucao;

import java.util.List;
import java.util.Optional;

public interface OrdemExecucaoRepositoryPort {
    OrdemExecucao salvar(OrdemExecucao ordem);

    Optional<OrdemExecucao> buscar(Long osId);

    List<OrdemExecucao> listarTodas();
}
