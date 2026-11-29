# test-armazenagem-back-java

API REST do projeto **Armazenagem**: estoque e armazenamento de ingredientes de uma fábrica de alimentos, em 5 compartimentos (C1 a C5).

Java 21, Spring Boot 4.2, MySQL 8.4, Flyway.

A documentação do projeto (regras de negócio, modelo de dados, contrato da API e etapas) está no repositório [test-armazenagem-context](https://github.com/tiagoRobertoP/test-armazenagem-context).

## Situação

Etapa 1 de 3: cadastro de ingredientes e consulta dos compartimentos. Entrada e saída de estoque entram na Etapa 2; a consulta do histórico, na Etapa 3.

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

Exemplo:

```
curl -X POST http://localhost:8080/api/v1/ingredientes \
  -H "Content-Type: application/json" \
  -d '{"nome": "Farinha de trigo", "tipo": "SECO"}'
```

Os tipos são `SECO`, `LIQUIDO` e `REFRIGERADO`.

Os erros seguem o formato `ProblemDetail`, com um campo `codigo`:

```json
{
  "title": "Conflict",
  "status": 409,
  "detail": "Já existe um ingrediente com o nome 'Farinha de trigo'.",
  "instance": "/api/v1/ingredientes",
  "codigo": "INGREDIENTE_DUPLICADO"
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
