CREATE SCHEMA IF NOT EXISTS middleware;

CREATE TABLE middleware.tb_enrichment_rules (
    id SERIAL PRIMARY KEY,
    client_tenant_id VARCHAR(50) NOT NULL,
    target_node VARCHAR(50) NOT NULL,
    source_key_path VARCHAR(255) NOT NULL,
    sql_query TEXT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

-- Inserindo as regras dinâmicas de enriquecimento para a Clínica (schema OPERADORA)
INSERT INTO middleware.tb_enrichment_rules (client_tenant_id, target_node, source_key_path, sql_query, active)
VALUES 
('clinica-123', 'tb_pessoa', '$.payload.after.cd_pessoa', 'SELECT * FROM OPERADORA.TB_PESSOA WHERE CD_PESSOA = ?', true),
('clinica-123', 'tb_titular', '$.payload.after.cd_titulo', 'SELECT * FROM OPERADORA.TB_TITULAR WHERE CD_TITULO = ?', true);
