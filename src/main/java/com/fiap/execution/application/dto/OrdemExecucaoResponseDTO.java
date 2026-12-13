package com.fiap.execution.application.dto;

import com.fiap.execution.domain.model.ItemExecucao;
import com.fiap.execution.domain.model.OrdemExecucao;
import com.fiap.execution.domain.model.StatusExecucao;

import java.time.Instant;
import java.util.List;

public record OrdemExecucaoResponseDTO(
        Long osId,
        StatusExecucao status,
        boolean urgente,
        String queixaCliente,
        List<ItemExecucao> itens,
        List<ItemExecucao> itensAdicionaisPendentes,
        String motivo,
        Instant recebidaEm,
        Instant atualizadaEm
) {
    public static OrdemExecucaoResponseDTO from(OrdemExecucao o) {
        return new OrdemExecucaoResponseDTO(o.getOsId(), o.getStatus(), o.isUrgente(), o.getQueixaCliente(),
                List.copyOf(o.getItens()), List.copyOf(o.getItensAdicionaisPendentes()), o.getMotivo(),
                o.getRecebidaEm(), o.getAtualizadaEm());
    }
}
