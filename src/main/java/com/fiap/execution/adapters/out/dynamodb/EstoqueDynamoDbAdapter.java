package com.fiap.execution.adapters.out.dynamodb;

import com.fiap.execution.application.ports.out.EstoquePort;
import com.fiap.execution.domain.exceptions.EstoqueInsuficienteException;
import com.fiap.execution.domain.model.ItemExecucao;
import com.fiap.execution.domain.model.TipoItem;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import software.amazon.awssdk.services.dynamodb.model.Update;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Estoque no DynamoDB com update condicional: a baixa de todas as peças da OS é uma transação
 * (TransactWriteItems), então ou sai tudo ou nada, sem estoque negativo em concorrência.
 */
@Component
public class EstoqueDynamoDbAdapter implements EstoquePort {

    private static final String ESTOQUE = CatalogoBean.ATRIBUTO_ESTOQUE;

    private final DynamoDbClient dynamo;
    private final String tabela;

    public EstoqueDynamoDbAdapter(DynamoDbClient dynamo, DynamoDbProperties props) {
        this.dynamo = dynamo;
        this.tabela = props.tabelaCatalogo();
    }

    @Override
    public void baixar(List<ItemExecucao> pecas) {
        Map<String, Integer> porPeca = agrupar(pecas);
        if (porPeca.isEmpty()) {
            return;
        }
        List<TransactWriteItem> operacoes = porPeca.entrySet().stream()
                .map(e -> TransactWriteItem.builder().update(Update.builder()
                        .tableName(tabela)
                        .key(chave(e.getKey()))
                        .updateExpression("SET #q = #q - :q")
                        .conditionExpression("attribute_exists(id) AND #q >= :q")
                        .expressionAttributeNames(Map.of("#q", ESTOQUE))
                        .expressionAttributeValues(Map.of(":q", numero(e.getValue())))
                        .build()).build())
                .toList();
        try {
            dynamo.transactWriteItems(TransactWriteItemsRequest.builder().transactItems(operacoes).build());
        } catch (TransactionCanceledException e) {
            throw new EstoqueInsuficienteException("Estoque insuficiente para as peças " + porPeca.keySet());
        }
    }

    @Override
    public void devolver(List<ItemExecucao> pecas) {
        agrupar(pecas).forEach(this::somar);
    }

    @Override
    public void entrada(String pecaId, int quantidade) {
        somar(pecaId, quantidade);
    }

    private void somar(String pecaId, int quantidade) {
        try {
            dynamo.updateItem(UpdateItemRequest.builder()
                    .tableName(tabela)
                    .key(chave(pecaId))
                    .updateExpression("ADD #q :q")
                    .conditionExpression("attribute_exists(id)")
                    .expressionAttributeNames(Map.of("#q", ESTOQUE))
                    .expressionAttributeValues(Map.of(":q", numero(quantidade)))
                    .build());
        } catch (ConditionalCheckFailedException e) {
            throw new IllegalArgumentException("Peça não encontrada: " + pecaId);
        }
    }

    private static Map<String, Integer> agrupar(List<ItemExecucao> pecas) {
        Map<String, Integer> porPeca = new LinkedHashMap<>();
        pecas.stream().filter(ItemExecucao::isPeca)
                .forEach(p -> porPeca.merge(p.itemId(), p.quantidade(), Integer::sum));
        return porPeca;
    }

    private static Map<String, AttributeValue> chave(String pecaId) {
        return Map.of("tipo", AttributeValue.fromS(TipoItem.PECA.name()), "id", AttributeValue.fromS(pecaId));
    }

    private static AttributeValue numero(int n) {
        return AttributeValue.fromN(Integer.toString(n));
    }
}
