-- ---------------------------------------------------------------------------
-- Banco de dados da API de Empréstimo de Equipamentos
-- Execute este script no MySQL Workbench (ou: mysql -u root -p < minha_api.sql)
-- A API também cria/ajusta as tabelas automaticamente com DB_DDL_AUTO=update.
-- ---------------------------------------------------------------------------

CREATE DATABASE IF NOT EXISTS minha_api
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE minha_api;

CREATE TABLE IF NOT EXISTS pessoas (
    id        VARCHAR(50)  NOT NULL,
    nome      VARCHAR(100) NOT NULL,
    matricula VARCHAR(30)  NOT NULL,
    email     VARCHAR(150) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_pessoas_matricula (matricula)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS equipamentos (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    nome       VARCHAR(100) NOT NULL,
    tipo       VARCHAR(50)  NOT NULL,
    disponivel TINYINT(1)   NOT NULL DEFAULT 1,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS usuarios (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    nome_usuario VARCHAR(50)  NOT NULL,
    senha        VARCHAR(255) NOT NULL,
    perfil       VARCHAR(30)  NOT NULL,
    matricula    VARCHAR(30)  NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_usuarios_nome_usuario (nome_usuario),
    KEY idx_usuarios_matricula (matricula),
    CONSTRAINT fk_usuarios_pessoas
        FOREIGN KEY (matricula) REFERENCES pessoas (matricula)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS emprestimos (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    equipamento_id  BIGINT      NOT NULL,
    pessoa_id       VARCHAR(50) NOT NULL,
    data_emprestimo DATE        NOT NULL,
    prazo_devolucao DATE        NOT NULL,
    devolvido       TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_emprestimos_equipamento (equipamento_id),
    KEY idx_emprestimos_pessoa (pessoa_id),
    KEY idx_emprestimos_prazo (prazo_devolucao),
    CONSTRAINT fk_emprestimos_equipamentos
        FOREIGN KEY (equipamento_id) REFERENCES equipamentos (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_emprestimos_pessoas
        FOREIGN KEY (pessoa_id) REFERENCES pessoas (id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Os usuários admin/usuario e os dados de demonstração são criados pela
-- aplicação na primeira execução (APP_SEED=true). As senhas são gravadas
-- com BCrypt. Troque as senhas padrão em produção.
