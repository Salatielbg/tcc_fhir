package com.tcc.patient.infrastructure;

import jakarta.persistence.*;

@Entity
@Table(name = "tb_enrichment_rules", schema = "middleware")
public class EnrichmentRuleEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_tenant_id", nullable = false)
    private String clientTenantId;

    @Column(name = "target_node", nullable = false)
    private String targetNode;

    @Column(name = "source_key_path", nullable = false)
    private String sourceKeyPath;

    @Column(name = "sql_query", nullable = false)
    private String sqlQuery;

    @Column(name = "active", nullable = false)
    private Boolean active;

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getClientTenantId() { return clientTenantId; }
    public void setClientTenantId(String clientTenantId) { this.clientTenantId = clientTenantId; }
    public String getTargetNode() { return targetNode; }
    public void setTargetNode(String targetNode) { this.targetNode = targetNode; }
    public String getSourceKeyPath() { return sourceKeyPath; }
    public void setSourceKeyPath(String sourceKeyPath) { this.sourceKeyPath = sourceKeyPath; }
    public String getSqlQuery() { return sqlQuery; }
    public void setSqlQuery(String sqlQuery) { this.sqlQuery = sqlQuery; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
}
