# execution-service

Microsserviço de **diagnóstico, execução do reparo e estoque** da oficina mecânica (Tech Challenge,
Fase 4, pós FIAP 16SOAT). Participa da saga da ordem de serviço orquestrada pelo
[os-service](https://github.com/daniellrsouza/postech-16soat-os-service): mantém a fila de
execução, registra o diagnóstico com os itens do catálogo, dá baixa nas peças ao iniciar o reparo e
devolve as peças quando a saga é compensada.

| | |
|---|---|
| Stack | Java 21 · Spring Boot 3.5 · Spring Cloud AWS 3.4 (SQS/SNS/DynamoDB) · Arquitetura hexagonal |
| Banco | **Amazon DynamoDB** (NoSQL, D4), on-demand |
| Mensageria | consome `execution-commands` (SQS), publica no tópico `execution-events` (SNS) |
| Qualidade | JaCoCo com gate de **80% de linhas** no `mvn verify`, ArchUnit, SonarCloud |

## Cobertura de testes

| Métrica | Valor |
|---|---|
| Linhas | **98,1%** |
| Branches | 82,2% |
| Testes | 25 (unitários de domínio e serviços, fluxo completo com DynamoDB/SQS/SNS no LocalStack via Testcontainers, ArchUnit) |

O build falha abaixo de 80% (`jacoco:check` no `pom.xml`). O relatório fica em
`target/site/jacoco/index.html` e é publicado como artefato em cada execução do pipeline.

## Por que DynamoDB

A ordem de execução é lida e gravada sempre pela chave (`osId`), com os itens do diagnóstico
embutidos no próprio documento; não há junções nem relatórios sobre esses dados. O catálogo é
consultado por tipo (`SERVICO`/`PECA`). Isso cabe em chave/valor com custo zero parado, e a baixa
de estoque usa `TransactWriteItems` com condição `quantidade >= :q`, que garante que duas OS não
consumam a mesma peça.

| Tabela | Chave | Conteúdo |
|---|---|---|
| `<env>-execution-ordens` | `osId` (N) | status da execução, itens do diagnóstico e peças baixadas |
| `<env>-execution-catalogo` | `tipo` (S) + `id` (S) | serviços e peças com preço; peças com quantidade em estoque |
| `<env>-execution-mensagens` | `messageId` (S), TTL `expiraEm` (7 dias) | idempotência dos consumidores |

## Arquitetura

```
com.fiap.execution
  domain/          OrdemExecucao (máquina de estados), Servico, Peca, ItemExecucao
  application/
    ports/out      OrdemExecucaoRepositoryPort, CatalogoRepositoryPort, EstoquePort,
                   EventoSagaPublisherPort, MensagensProcessadasPort
    services       ComandosExecucaoService, ExecucaoService, CatalogoService
  adapters/
    in/messaging   ExecucaoComandosListener (@SqsListener)
    in/web         ExecucaoController, CatalogoController
    out/dynamodb   ExecucaoDynamoDbAdapter, EstoqueDynamoDbAdapter, CriadorTabelasDynamoDb (dev)
    out/messaging  SnsEventoSagaPublisher
```

Estados: `AGUARDANDO_DIAGNOSTICO → EM_DIAGNOSTICO → AGUARDANDO_APROVACAO → AGUARDANDO_REPARO →
EM_REPARO (⇄ AGUARDANDO_ADICIONAL) → CONCLUIDA`, com `FALHOU` e `CANCELADA`.

### Papel na saga

| Comando recebido | Efeito | Evento publicado |
|---|---|---|
| `IniciarDiagnostico` | coloca a OS na fila de execução (urgentes primeiro, depois as mais antigas) | — |
| `ExecutarReparo` | libera a OS para reparo depois do pagamento | — |
| `ResponderOrcamentoAdicional` | retoma o reparo e baixa as peças do adicional aprovado; recusado segue sem elas | — (ou `ReparoFalhou` se faltar peça) |
| `CancelarExecucao` | devolve ao estoque as peças já baixadas | `ExecucaoCancelada` |

| Ação do mecânico (REST) | Evento publicado |
|---|---|
| `diagnostico/iniciar` · `diagnostico/concluir` (itens com preço do catálogo) | `DiagnosticoIniciado` · `DiagnosticoConcluido` |
| `reparo/iniciar` (baixa das peças) · `reparo/adicional` · `reparo/concluir` · `reparo/falha` | `ReparoIniciado` · `OrcamentoAdicionalSolicitado` · `ReparoConcluido` · `ReparoFalhou` |

Falta de estoque ao iniciar o reparo vira `ReparoFalhou`, e o orquestrador compensa (estorno +
cancelamento). Contratos completos em
[SAGA_CONTRATOS.md](https://github.com/daniellrsouza/postech-16soat-os-service/blob/develop/docs/saga-contratos.md).

## Endpoints

Swagger UI: `http://localhost:8083/swagger-ui.html` (com o compose do os-service).

| Método | Caminho | Acesso |
|---|---|---|
| GET | `/api/v1/execucoes` (fila) · `/api/v1/execucoes/{osId}` | ADMIN, FUNCIONARIO |
| POST | `/api/v1/execucoes/{osId}/diagnostico/iniciar` · `/diagnostico/concluir` | ADMIN, FUNCIONARIO |
| POST | `/api/v1/execucoes/{osId}/reparo/iniciar` · `/adicional` · `/concluir` · `/falha` | ADMIN, FUNCIONARIO |
| GET | `/api/v1/catalogo/servicos` · `/pecas` · `/pecas/{id}` | ADMIN, FUNCIONARIO |
| POST/PUT | `/api/v1/catalogo/servicos[/{id}]` · `/pecas[/{id}]` | ADMIN |
| POST | `/api/v1/catalogo/pecas/{id}/entrada` | ADMIN, FUNCIONARIO |

## Executar localmente

A stack completa sobe pelo `docker-compose.yml` do os-service, com este repositório clonado ao
lado (`DYNAMODB_CRIAR_TABELAS=true` cria as tabelas no LocalStack):

```bash
git clone https://github.com/daniellrsouza/postech-16soat-os-service
git clone https://github.com/daniellrsouza/postech-16soat-execution-service
cd postech-16soat-os-service && docker compose up --build
```

## Testes

```bash
./mvnw verify          # unitários + fluxo no LocalStack (Docker) + gate de 80%
```

## Variáveis de ambiente

| Variável | Padrão | Descrição |
|---|---|---|
| `JWT_SECRET` | valor de dev | chave HS256 compartilhada |
| `SAGA_FILA_EXECUTION_COMMANDS` | `execution-commands` | fila de comandos |
| `SAGA_TOPICO_EXECUTION_EVENTS` | `execution-events` | tópico de eventos |
| `DYNAMODB_TABELA_ORDENS` / `_CATALOGO` / `_MENSAGENS` | `execution-*` | nomes das tabelas |
| `DYNAMODB_CRIAR_TABELAS` | `false` | `true` só em dev (na AWS as tabelas são do Terraform) |
| `AWS_REGION`, `AWS_ENDPOINT_URL` | `us-east-1`, vazio | `AWS_ENDPOINT_URL` só no LocalStack |

## Deploy

Pipeline em [`.github/workflows/pipeline.yml`](.github/workflows/pipeline.yml): testes com gate de
cobertura e SonarCloud em todo PR; push na `develop` faz deploy em **homolog**; na `main`, em
**prod**. Manifests em [`k8s/`](k8s/README.md) (NodePort 30084 prod / 30085 homolog). Tabelas,
filas, tópicos e ECR vêm do [infra-k8s](https://github.com/daniellrsouza/postech-16soat-infra-k8s).
Os pods usam a `LabRole` do nó (AWS Academy, sem IRSA).

Secrets do repositório: `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN`,
`SONAR_TOKEN`, `NEW_RELIC_LICENSE_KEY`.
