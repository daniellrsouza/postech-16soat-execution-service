package com.fiap.execution.adapters.out.dynamodb;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ResourceInUseException;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;

import java.util.ArrayList;
import java.util.List;

/** Só dev local/testes ({@code app.dynamodb.criar-tabelas=true}): na AWS as tabelas vêm do Terraform. */
@Component
@ConditionalOnProperty(name = "app.dynamodb.criar-tabelas", havingValue = "true")
public class CriadorTabelasDynamoDb {

    private static final Logger log = LoggerFactory.getLogger(CriadorTabelasDynamoDb.class);

    private final DynamoDbClient dynamo;
    private final DynamoDbProperties props;

    public CriadorTabelasDynamoDb(DynamoDbClient dynamo, DynamoDbProperties props) {
        this.dynamo = dynamo;
        this.props = props;
        // No construtor: as tabelas existem antes de os listeners SQS começarem a consumir.
        criar();
    }

    final void criar() {
        criar(props.tabelaOrdens(), "osId", ScalarAttributeType.N, null);
        criar(props.tabelaCatalogo(), "tipo", ScalarAttributeType.S, "id");
        criar(props.tabelaMensagens(), "messageId", ScalarAttributeType.S, null);
    }

    private void criar(String nome, String particao, ScalarAttributeType tipoParticao, String ordenacao) {
        List<AttributeDefinition> atributos = new ArrayList<>();
        List<KeySchemaElement> chaves = new ArrayList<>();
        atributos.add(AttributeDefinition.builder().attributeName(particao).attributeType(tipoParticao).build());
        chaves.add(KeySchemaElement.builder().attributeName(particao).keyType(KeyType.HASH).build());
        if (ordenacao != null) {
            atributos.add(AttributeDefinition.builder().attributeName(ordenacao).attributeType(ScalarAttributeType.S).build());
            chaves.add(KeySchemaElement.builder().attributeName(ordenacao).keyType(KeyType.RANGE).build());
        }
        try {
            dynamo.createTable(CreateTableRequest.builder().tableName(nome).attributeDefinitions(atributos)
                    .keySchema(chaves).billingMode(BillingMode.PAY_PER_REQUEST).build());
            dynamo.waiter().waitUntilTableExists(b -> b.tableName(nome));
            log.info("Tabela DynamoDB {} criada", nome);
        } catch (ResourceInUseException e) {
            log.debug("Tabela DynamoDB {} já existe", nome);
        }
    }
}
