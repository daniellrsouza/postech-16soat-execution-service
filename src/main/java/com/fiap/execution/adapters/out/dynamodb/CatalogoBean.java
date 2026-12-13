package com.fiap.execution.adapters.out.dynamodb;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

import java.math.BigDecimal;

/** Tabela do catálogo: partição pelo tipo (SERVICO/PECA), ordenação pelo id. */
@DynamoDbBean
@Getter
@Setter
@NoArgsConstructor
public class CatalogoBean {
    public static final String ATRIBUTO_ESTOQUE = "quantidadeEstoque";

    private String tipo;
    private String id;
    private String nome;
    private String descricao;
    private BigDecimal preco;
    private String categoria;
    private Integer quantidadeEstoque;
    private Integer quantidadeMinima;
    private Boolean ativo;

    @DynamoDbPartitionKey
    public String getTipo() {
        return tipo;
    }

    @DynamoDbSortKey
    public String getId() {
        return id;
    }
}
