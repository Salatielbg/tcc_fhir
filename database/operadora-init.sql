CREATE SCHEMA IF NOT EXISTS OPERADORA;

-- Pessoas (Dados Demográficos)
CREATE TABLE OPERADORA.TB_PESSOA (
    CD_PESSOA SERIAL PRIMARY KEY,
    NM_PESSOA VARCHAR(255) NOT NULL,
    DT_NASCIMENTO DATE,
    CD_SEXO CHAR(1), -- 'M', 'F'
    NR_CPF VARCHAR(11)
);

-- Planos de Saúde
CREATE TABLE OPERADORA.TB_PLANO (
    CD_PLANO SERIAL PRIMARY KEY,
    DS_PLANO VARCHAR(100) NOT NULL,
    TP_PLANO CHAR(1) -- 'A' (Ambulatorial), 'H' (Hospitalar), 'O' (Odonto)
);

-- Títulos / Contratos
CREATE TABLE OPERADORA.TB_TITULAR (
    CD_TITULO SERIAL PRIMARY KEY,
    CD_PLANO INT REFERENCES OPERADORA.TB_PLANO(CD_PLANO),
    DT_CONTRATO DATE NOT NULL,
    ST_TITULO CHAR(1) -- 'A' (Ativo), 'C' (Cancelado)
);

-- Beneficiários / Vínculo com a Operadora
CREATE TABLE OPERADORA.TB_BENEFICIARIO (
    CD_BENEFICIARIO SERIAL PRIMARY KEY,
    CD_PESSOA INT REFERENCES OPERADORA.TB_PESSOA(CD_PESSOA),
    CD_TITULO INT REFERENCES OPERADORA.TB_TITULAR(CD_TITULO),
    CD_GRAU_PARENTESCO CHAR(1), -- 'T' (Titular), 'D' (Dependente)
    ST_BENEFICIARIO CHAR(1), -- 'A' (Ativo), 'I' (Inativo)
    NR_CARTEIRA VARCHAR(20), -- Número da carteira
    DT_CANCELAMENTO DATE,
    DT_INCLUSAO DATE,
    DT_VALIDADE DATE
);

-- =========================================================================
-- DML (População de Mock Data Padronizada)
-- =========================================================================

-- Inserindo Pessoas
INSERT INTO OPERADORA.TB_PESSOA (CD_PESSOA, NM_PESSOA, DT_NASCIMENTO, CD_SEXO, NR_CPF) VALUES
(1, 'Carlos Silva', '1980-05-10', 'M', '11122233344'),
(2, 'Maria Silva', '1982-08-15', 'F', '55566677788'),
(3, 'João Silva', '2010-01-20', 'M', '99988877766'),
(4, 'Ana Souza', '1995-11-30', 'F', '12312312311'),
(5, 'Pedro Souza', '2020-02-14', 'M', '32132132122');

-- Inserindo Planos
INSERT INTO OPERADORA.TB_PLANO (CD_PLANO, DS_PLANO, TP_PLANO) VALUES
(100, 'Plano Ouro Completo', 'H'),
(200, 'Plano Prata Ambulatorial', 'A');

-- Inserindo Títulos / Contratos
INSERT INTO OPERADORA.TB_TITULAR (CD_TITULO, CD_PLANO, DT_CONTRATO, ST_TITULO) VALUES
(1000, 100, '2020-01-01', 'A'), -- Família Silva
(2000, 200, '2022-06-15', 'A'); -- Família Souza

-- Inserindo Beneficiários
INSERT INTO OPERADORA.TB_BENEFICIARIO (CD_BENEFICIARIO, CD_PESSOA, CD_TITULO, CD_GRAU_PARENTESCO, ST_BENEFICIARIO, NR_CARTEIRA, DT_CANCELAMENTO, DT_INCLUSAO, DT_VALIDADE) VALUES
(10001, 1, 1000, 'T', 'A', '100010000000001', NULL, '2020-01-01', '2030-12-31'), -- Carlos (Titular)
(10002, 2, 1000, 'D', 'A', '100010000000002', NULL, '2020-01-01', '2030-12-31'), -- Maria (Dependente)
(10003, 3, 1000, 'D', 'A', '100010000000003', NULL, '2020-01-01', '2030-12-31'), -- João (Dependente)
(20001, 4, 2000, 'T', 'A', '200020000000001', NULL, '2022-06-15', '2030-12-31'), -- Ana (Titular)
(20002, 5, 2000, 'D', 'I', '200020000000002', '2024-01-01', '2022-06-15', '2024-01-01'); -- Pedro (Dependente, Inativo)
