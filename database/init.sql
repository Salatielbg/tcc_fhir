CREATE TABLE tb_paciente_cadastro (
    cd_paciente SERIAL PRIMARY KEY,
    nm_pac_completo VARCHAR(255) NOT NULL,
    dt_nasc_pac DATE NOT NULL,
    cpf_sem_ponto VARCHAR(11) NOT NULL
);

CREATE TABLE t_exames_resultado (
    id_exame SERIAL PRIMARY KEY,
    cod_interno_clinica VARCHAR(50) NOT NULL,
    vl_resultado NUMERIC(10, 2) NOT NULL,
    unidade_medida VARCHAR(20) NOT NULL,
    id_pac_fk INTEGER REFERENCES tb_paciente_cadastro(cd_paciente)
);

-- Insert 5 inconsistent/dirty records
INSERT INTO tb_paciente_cadastro (nm_pac_completo, dt_nasc_pac, cpf_sem_ponto) VALUES
('Joao Silva', '1980-05-12', '12345678901'),
('Maria Oliveira', '1992-11-23', '98765432100'),
('Carlos S.', '1975-01-01', '11122233344'),
('ANA PAULA', '1988-08-08', '55566677788'),
('lucas mendes', '2000-12-31', '99988877766');

INSERT INTO t_exames_resultado (cod_interno_clinica, vl_resultado, unidade_medida, id_pac_fk) VALUES
('EX001', 120.5, 'mg/dL', 1), -- Glicose
('EX002', 200.0, 'mg/dL', 1), -- Colesterol
('HEMO01', 14.2, 'g/dL', 2),  -- Hemoglobina
('EX001', 95.0, 'mg/dL', 3),  -- Glicose
('XRAY01', 0.0, 'N/A', 4);    -- Raio X

-- Esquema de destino analítico para persistência do Anti-Corruption Layer (protocol-worker-service)
CREATE SCHEMA IF NOT EXISTS RAW;

CREATE TABLE IF NOT EXISTS RAW.TB_BENEFICIARIO_ANALITICO (
    id BIGINT PRIMARY KEY,
    grupo INTEGER,
    pessoa BIGINT,
    contrato BIGINT,
    numero_carteira VARCHAR(255),
    titular BIGINT,
    familia BIGINT,
    data_inicio_cobertura DATE,
    ativo BOOLEAN,
    data_validade DATE,
    data_exclusao DATE,
    rede_atendimento VARCHAR(255),
    motivo_exclusao BIGINT,
    grau_dependencia VARCHAR(255),
    data_atualizacao TIMESTAMP,
    created_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS RAW.TB_EXAME_ANALITICO (
    id BIGINT PRIMARY KEY,
    id_paciente_fk BIGINT,
    cod_original VARCHAR(50),
    cod_loinc VARCHAR(50),
    descricao_exame VARCHAR(255),
    valor_resultado NUMERIC(10, 2),
    unidade_medida VARCHAR(20),
    status_observacao VARCHAR(50),
    data_coleta TIMESTAMP,
    data_processamento TIMESTAMP
);
