package com.fiap.execution.adapters.out.dynamodb;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;

/** messageId já processado; {@code expiraEm} é o TTL (7 dias), para a tabela não crescer sem fim. */
@DynamoDbBean
@Getter
@Setter
@NoArgsConstructor
public class MensagemProcessadaBean {
    private String messageId;
    private Long expiraEm;

    @DynamoDbPartitionKey
    public String getMessageId() {
        return messageId;
    }
}
