package com.fiap.execution.adapters.out.dynamodb;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;

import java.time.Instant;
import java.util.List;

/** Item da tabela de ordens: chave osId; itens guardados como listas de mapas. */
@DynamoDbBean
@Getter
@Setter
@NoArgsConstructor
public class OrdemExecucaoBean {
    private Long osId;
    private String sagaId;
    private String correlationId;
    private String clienteId;
    private String veiculoId;
    private String queixaCliente;
    private Boolean urgente;
    private String status;
    private String orcamentoId;
    private List<ItemExecucaoBean> itens;
    private List<ItemExecucaoBean> itensAdicionaisPendentes;
    private List<ItemExecucaoBean> pecasBaixadas;
    private String motivo;
    private Instant recebidaEm;
    private Instant atualizadaEm;

    @DynamoDbPartitionKey
    public Long getOsId() {
        return osId;
    }
}
