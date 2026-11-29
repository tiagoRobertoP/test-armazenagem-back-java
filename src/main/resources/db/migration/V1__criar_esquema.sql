-- SQL portável: roda no MySQL e no H2 em modo MySQL (testes).

CREATE TABLE ingrediente (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    nome          VARCHAR(100) NOT NULL,
    tipo          VARCHAR(20)  NOT NULL,
    criado_em     DATETIME(6)  NOT NULL,
    atualizado_em DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_ingrediente_nome UNIQUE (nome)
);

CREATE TABLE compartimento (
    id                     BIGINT      NOT NULL AUTO_INCREMENT,
    codigo                 VARCHAR(10) NOT NULL,
    tipo_atual             VARCHAR(20),
    ultima_movimentacao_em DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_compartimento_codigo UNIQUE (codigo)
);

CREATE TABLE estoque (
    id               BIGINT         NOT NULL AUTO_INCREMENT,
    compartimento_id BIGINT         NOT NULL,
    ingrediente_id   BIGINT         NOT NULL,
    quantidade       DECIMAL(10, 3) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_estoque_compartimento_ingrediente UNIQUE (compartimento_id, ingrediente_id),
    CONSTRAINT fk_estoque_compartimento FOREIGN KEY (compartimento_id) REFERENCES compartimento (id),
    CONSTRAINT fk_estoque_ingrediente FOREIGN KEY (ingrediente_id) REFERENCES ingrediente (id)
);

CREATE TABLE movimentacao (
    id               BIGINT         NOT NULL AUTO_INCREMENT,
    data_hora        DATETIME(6)    NOT NULL,
    tipo_operacao    VARCHAR(10)    NOT NULL,
    quantidade       DECIMAL(10, 3) NOT NULL,
    tipo_ingrediente VARCHAR(20)    NOT NULL,
    unidade          VARCHAR(5)     NOT NULL,
    responsavel      VARCHAR(100)   NOT NULL,
    compartimento_id BIGINT         NOT NULL,
    ingrediente_id   BIGINT         NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_movimentacao_compartimento FOREIGN KEY (compartimento_id) REFERENCES compartimento (id),
    CONSTRAINT fk_movimentacao_ingrediente FOREIGN KEY (ingrediente_id) REFERENCES ingrediente (id)
);

CREATE INDEX idx_movimentacao_data_hora ON movimentacao (data_hora);
