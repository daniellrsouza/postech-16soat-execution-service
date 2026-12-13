package com.fiap.execution.application.ports.in;

import com.fiap.execution.application.dto.ItemSolicitadoDTO;
import com.fiap.execution.application.dto.OrdemExecucaoResponseDTO;
import com.fiap.execution.domain.model.StatusExecucao;

import java.util.List;

/** Trabalho do mecânico na oficina. */
public interface ExecucaoUseCase {
    /** Fila: urgentes primeiro, depois as mais antigas. */
    List<OrdemExecucaoResponseDTO> listarFila(StatusExecucao status);

    OrdemExecucaoResponseDTO buscar(Long osId);

    OrdemExecucaoResponseDTO iniciarDiagnostico(Long osId);

    OrdemExecucaoResponseDTO concluirDiagnostico(Long osId, List<ItemSolicitadoDTO> itens);

    OrdemExecucaoResponseDTO iniciarReparo(Long osId);

    OrdemExecucaoResponseDTO solicitarAdicional(Long osId, List<ItemSolicitadoDTO> itens);

    OrdemExecucaoResponseDTO concluirReparo(Long osId);

    OrdemExecucaoResponseDTO registrarFalha(Long osId, String motivo);
}
