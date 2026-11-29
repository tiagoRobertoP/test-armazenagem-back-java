# test-armazenagem-back-java

API REST do projeto **Armazenagem**: controla o estoque e o armazenamento de ingredientes de uma fábrica de alimentos, em 5 compartimentos (C1 a C5).

Java 21, Spring Boot 4.2, MySQL 8.4, Flyway.

A documentação do projeto (regras de negócio, modelo de dados, contrato da API e etapas) está no repositório [test-armazenagem-context](https://github.com/tiagoRobertoP/test-armazenagem-context).

## Como rodar

### Tudo em containers

Clone o repositório [test-armazenagem-infra](https://github.com/tiagoRobertoP/test-armazenagem-infra) ao lado deste e, na pasta dele:

```
make up
```

| O quê | Endereço |
|---|---|
| API | http://localhost:8080/api/v1 |
| Documentação interativa (Swagger UI) | http://localhost:8080/swagger-ui.html |
| Verificação de saúde | http://localhost:8080/actuator/health |

### A aplicação fora do Docker

Suba só o banco, na pasta de infra:

```
make db
```

E rode a aplicação aqui:

```
./mvnw spring-boot:run
```

A conexão com o banco vem das variáveis `DB_URL`, `DB_USER` e `DB_PASSWORD`. Sem elas, a aplicação usa `localhost:3306`, banco, usuário e senha `armazenagem`, que são os padrões da infra.

## Regras de armazenamento

- O armazém tem 5 compartimentos, de C1 a C5.
- Cada compartimento guarda um tipo de ingrediente por vez. Ingredientes diferentes do mesmo tipo podem dividir o compartimento.
- A capacidade depende do tipo: 600 kg de secos, 500 L de líquidos ou 400 kg de refrigerados.
- Uma entrada só é aceita se couber no espaço livre.
- Um compartimento que armazenou um tipo hoje só aceita outro tipo amanhã, mesmo que seja esvaziado.
- Uma saída só é aceita se o ingrediente tiver saldo suficiente naquele compartimento.
- Toda entrada e toda saída aceita grava um registro de histórico com data e hora, operação, quantidade, tipo de ingrediente e responsável.

### Como os pontos em aberto do enunciado foram interpretados

- **O tipo do compartimento é o do que está nele.** Um compartimento nunca usado não tem tipo e aceita qualquer um.
- **Esvaziado, o compartimento continua preso ao tipo até o fim do dia.** A troca de tipo exige saldo zero e que a última movimentação tenha sido em um dia anterior.
- **"Dia" é o dia civil em São Paulo.** As datas são gravadas em UTC; a zona é configurável em `armazem.zona`.
- **Sem histórico, não há movimentação.** Saldo e histórico são gravados na mesma transação: se o histórico não puder ser gravado, o saldo não muda.
- **O histórico é imutável.** Não há alteração nem exclusão de movimentações.
- **Movimentações simultâneas no mesmo compartimento passam uma de cada vez**, para que duas entradas que cabem sozinhas não ultrapassem a capacidade juntas.

## Endpoints

| Método | Caminho | Descrição |
|---|---|---|
| `POST` | `/api/v1/ingredientes` | Cadastra um ingrediente |
| `GET` | `/api/v1/ingredientes` | Lista, com filtros opcionais `nome` e `tipo` |
| `GET` | `/api/v1/ingredientes/{id}` | Detalha |
| `PUT` | `/api/v1/ingredientes/{id}` | Altera |
| `DELETE` | `/api/v1/ingredientes/{id}` | Exclui |
| `GET` | `/api/v1/compartimentos` | Lista os 5 compartimentos com a ocupação |
| `GET` | `/api/v1/compartimentos/{codigo}` | Detalha um compartimento |
| `POST` | `/api/v1/movimentacoes` | Registra uma entrada ou saída |
| `GET` | `/api/v1/movimentacoes` | Consulta o histórico, com filtros e paginação |

O detalhe de cada um, com exemplos, está no Swagger UI.

Cadastrar um ingrediente (os tipos são `SECO`, `LIQUIDO` e `REFRIGERADO`):

```
curl -X POST http://localhost:8080/api/v1/ingredientes \
  -H "Content-Type: application/json" \
  -d '{"nome": "Farinha de trigo", "tipo": "SECO"}'
```

Dar entrada de 250,5 kg no compartimento C1 (para saída, `"tipoOperacao": "SAIDA"`):

```
curl -X POST http://localhost:8080/api/v1/movimentacoes \
  -H "Content-Type: application/json" \
  -d '{"tipoOperacao": "ENTRADA", "compartimento": "C1", "ingredienteId": 1, "quantidade": 250.5, "responsavel": "Maria Silva"}'
```

Consultar o histórico das saídas de C1 em novembro:

```
curl "http://localhost:8080/api/v1/movimentacoes?compartimento=C1&tipoOperacao=SAIDA&de=2026-11-01&ate=2026-11-30"
```

Filtros do histórico, todos opcionais: `compartimento`, `ingredienteId`, `tipoIngrediente`, `tipoOperacao`, `responsavel` (trecho do nome), `de` e `ate` (dias no formato `AAAA-MM-DD`, inclusive, no horário de São Paulo). Paginação: `page` (começa em 0), `size` (padrão 20, máximo 100) e `sort` (`dataHora`, `quantidade` ou `responsavel`, seguido de `,asc` ou `,desc`; o padrão é da mais recente para a mais antiga).

### Erros

Os erros seguem o formato `ProblemDetail`, com um campo `codigo`:

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "O compartimento C1 comporta 600 kg de ingredientes secos e tem 349,5 kg livres; a entrada de 400 kg não cabe.",
  "instance": "/api/v1/movimentacoes",
  "codigo": "CAPACIDADE_EXCEDIDA"
}
```

| Status | `codigo` | Quando |
|---|---|---|
| 400 | `TIPO_INCOMPATIVEL` | o compartimento tem saldo de outro tipo |
| 400 | `TROCA_DE_TIPO_NO_MESMO_DIA` | o compartimento está vazio, mas armazenou outro tipo hoje |
| 400 | `CAPACIDADE_EXCEDIDA` | a entrada é maior que o espaço livre |
| 400 | `ESTOQUE_INSUFICIENTE` | a saída é maior que o saldo do ingrediente |
| 400 | `DADOS_INVALIDOS` | campo ou parâmetro inválido; na validação de campos, traz a lista `campos` |
| 404 | `NAO_ENCONTRADO` | ingrediente, compartimento ou caminho inexistente |
| 409 | `INGREDIENTE_DUPLICADO` | já existe um ingrediente com o nome |
| 409 | `INGREDIENTE_EM_USO` | alterar o tipo ou excluir um ingrediente que já tem movimentações |

## Testes

```
./mvnw verify
```

Roda os 168 testes, gera o relatório de cobertura em `target/site/jacoco/index.html` e falha se o pacote de serviços tiver menos de 80% das linhas cobertas. Hoje a cobertura desse pacote é de 100%.

Os testes não precisam do MySQL nem do Docker: os de integração usam H2 em memória, no modo MySQL, com as mesmas migrações.

| Onde | O que cobre |
|---|---|
| `service/MovimentacaoServiceTest` | um teste por regra de armazenamento, incluindo a virada do dia |
| `service/HistoricoServiceTest` | paginação, ordenação e validação da consulta |
| `service/IngredienteServiceTest`, `CompartimentoServiceTest` | cadastro e situação dos compartimentos |
| `controller/*Test` | status HTTP, validação dos campos e formato dos erros |
| `*IntegrationTest` | a aplicação inteira sobre um banco: fluxo completo, filtros do histórico, transação e concorrência |

Outras formas de testar, na pasta de infra:

- `make test-back` roda os testes em container, sem JDK instalado.
- `make test-api` roda a collection do Postman contra a API no ar.

## Estrutura

```
src/main/java/br/com/armazenagem
├── config        relógio, configurações do armazém e cabeçalho da documentação
├── controller    endpoints REST
├── service       regras de negócio
├── repository    acesso ao banco
├── domain        entidades e enums
├── dto           corpos de requisição e resposta
└── exception     erros de negócio e conversão para ProblemDetail

src/main/resources/db/migration   migrações do Flyway
```

Para localizar uma regra no código: toda alteração de estoque passa por `MovimentacaoService.registrar`, e a regra do dia está em `Compartimento.diaDaLiberacao`.

## Se o Maven falhar com erro de certificado (PKIX)

Em máquinas com antivírus que inspeciona conexões HTTPS, o Java não reconhece o certificado apresentado no lugar do Maven Central e o build falha com `PKIX path building failed`. No Windows, faça o Maven usar os certificados do sistema:

```
set MAVEN_OPTS=-Djavax.net.ssl.trustStoreType=Windows-ROOT -Djavax.net.ssl.trustStore=NUL
```

O build dentro do Docker (`make up`, `make test-back`) não é afetado.
