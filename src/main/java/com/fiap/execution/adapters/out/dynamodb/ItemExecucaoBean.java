package com.fiap.execution.adapters.out.dynamodb;

import com.fiap.execution.domain.model.ItemExecucao;
import com.fiap.execution.domain.model.TipoItem;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;

import java.math.BigDecimal;

@DynamoDbBean
@Getter
@Setter
@NoArgsConstructor
public class ItemExecucaoBean {
    private String tipo;
    private String itemId;
    private String descricao;
    private Integer quantidade;
    private BigDecimal precoUnitario;

    static ItemExecucaoBean de(ItemExecucao i) {
        ItemExecucaoBean b = new ItemExecucaoBean();
        b.tipo = i.tipo().name();
        b.itemId = i.itemId();
        b.descricao = i.descricao();
        b.quantidade = i.quantidade();
        b.precoUnitario = i.precoUnitario();
        return b;
    }

    ItemExecucao paraDominio() {
        return new ItemExecucao(TipoItem.valueOf(tipo), itemId, descricao, quantidade, precoUnitario);
    }
}
