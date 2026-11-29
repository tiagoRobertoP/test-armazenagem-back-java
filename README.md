# test-armazenagem-back-java

API REST do projeto **Armazenagem**: estoque e armazenamento de ingredientes de uma fábrica de alimentos, em 5 compartimentos (C1 a C5).

Java 21, Spring Boot 4.2, MySQL 8.4, Flyway.

A documentação do projeto (regras de negócio, modelo de dados, contrato da API e etapas) está no repositório [test-armazenagem-context](https://github.com/tiagoRobertoP/test-armazenagem-context).

## Situação

Etapa 2 de 3: cadastro de ingredientes, consulta dos compartimentos e entrada e saída de estoque com todas as regras de armazenamento. A consulta do histórico entra na Etapa 3.

## Regras de armazenamento

- Cada compartimento guarda um tipo de ingrediente por vez. Ingredientes diferentes do mesmo tipo podem dividir o compartimento.
- A capacidade depende do tipo: 600 kg de secos, 500 L de líquidos ou 400 kg de refrigerados.
- Uma entrada só é aceita se couber no espaço livre.
- Um compartimento que armazenou um tipo hoje só aceita outro tipo amanhã, mesmo que seja esvaziado. O dia é contado no horário de São Paulo.
- Uma saída só é aceita se o ingrediente tiver saldo suficiente naquele compartimento.
- Toda entrada e toda saída aceita grava um registro de histórico na mesma transação: se o histórico não puder ser gravado, o estoque não muda.

Violação de qualquer regra retorna `400 Bad Request` com um `codigo` e uma mensagem com os números envolvidos:

| `codigo` | Quando |
|---|---|
| `TIPO_INCOMPATIVEL` | o compartimento tem saldo de outro tipo |
| `TROCA_DE_TIPO_NO_MESMO_DIA` | o compartimento está vazio, mas armazenou outro tipo hoje |
| `CAPACIDADE_EXCEDIDA` | a entrada é maior que o espaço livre |
| `ESTOQUE_INSUFICIENTE` | a saída é maior que o saldo do ingrediente |

## Como rodar

### Tudo em containers

Na pasta do repositório [test-armazenagem-infra](https://github.com/tiagoRobertoP/test-armazenagem-infra), clonado ao lado deste:

```
make up
```

A API fica em `http://localhost:8080/api/v1`.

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

## Testes

```
./mvnw test
```

Os testes não precisam do MySQL nem do Docker: os de integração usam H2 em memória, no modo MySQL, com as mesmas migrações.

Também é possível rodá-los em container, sem JDK instalado, com `make test-back` na pasta de infra.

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

## Estrutura

```
src/main/java/br/com/armazenagem
├── config        relógio e configurações do armazém
├── controller    endpoints REST
├── service       regras de negócio
├── repository    acesso ao banco
├── domain        entidades e enums
├── dto           corpos de requisição e resposta
└── exception     erros de negócio e conversão para ProblemDetail

src/main/resources/db/migration   migrações do Flyway
```

## Se o Maven falhar com erro de certificado (PKIX)

Em máquinas com antivírus que inspeciona conexões HTTPS, o Java não reconhece o certificado apresentado no lugar do Maven Central e o build falha com `PKIX path building failed`. No Windows, faça o Maven usar os certificados do sistema:

```
set MAVEN_OPTS=-Djavax.net.ssl.trustStoreType=Windows-ROOT -Djavax.net.ssl.trustStore=NUL
```

O build dentro do Docker (`make up`, `make test-back`) não é afetado.
