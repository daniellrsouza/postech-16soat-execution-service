package com.fiap.execution.adapters.out.dynamodb;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tabelas DynamoDB do execution-service (D4). Na AWS são criadas pelo Terraform; localmente e nos
 * testes {@code criarTabelas=true} cria as que faltarem (PAY_PER_REQUEST).
 */
@ConfigurationProperties(prefix = "app.dynamodb")
public record DynamoDbProperties(String tabelaOrdens, String tabelaCatalogo, String tabelaMensagens, boolean criarTabelas) {
}
