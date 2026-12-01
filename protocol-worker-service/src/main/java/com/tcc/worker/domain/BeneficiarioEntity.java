package com.tcc.worker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "TB_BENEFICIARIO_ANALITICO", schema = "RAW")
public class BeneficiarioEntity {

    @Id // JPA handles UPSERT based on ID during repository.save()
    @Column(name = "ID", nullable = false)
    private Long id;

    @Column(name = "GRUPO")
    private Integer grupo;

    @Column(name = "PESSOA")
    private Long pessoa;

    @Column(name = "CONTRATO")
    private Long contrato;

    @Column(name = "NUMERO_CARTEIRA", length = 255)
    private String numeroCarteira;

    @Column(name = "TITULAR")
    private Long titular;

    @Column(name = "FAMILIA")
    private Long familia;

    @Column(name = "DATA_INICIO_COBERTURA")
    private LocalDate dataInicioCobertura;

    @Column(name = "ATIVO")
    private Boolean ativo;

    @Column(name = "DATA_VALIDADE")
    private LocalDate dataValidade;

    @Column(name = "DATA_EXCLUSAO")
    private LocalDate dataExclusao;

    @Column(name = "REDE_ATENDIMENTO", length = 255)
    private String redeAtendimento;

    @Column(name = "MOTIVO_EXCLUSAO")
    private Long motivoExclusao;

    @Column(name = "GRAU_DEPENDENCIA", length = 255)
    private String grauDependencia;

    @Column(name = "DATA_ATUALIZACAO")
    private LocalDateTime dataAtualizacao;

    @Column(name = "CREATED_AT")
    private LocalDateTime createdAt;

    public BeneficiarioEntity() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getGrupo() { return grupo; }
    public void setGrupo(Integer grupo) { this.grupo = grupo; }
    public Long getPessoa() { return pessoa; }
    public void setPessoa(Long pessoa) { this.pessoa = pessoa; }
    public Long getContrato() { return contrato; }
    public void setContrato(Long contrato) { this.contrato = contrato; }
    public String getNumeroCarteira() { return numeroCarteira; }
    public void setNumeroCarteira(String numeroCarteira) { this.numeroCarteira = numeroCarteira; }
    public Long getTitular() { return titular; }
    public void setTitular(Long titular) { this.titular = titular; }
    public Long getFamilia() { return familia; }
    public void setFamilia(Long familia) { this.familia = familia; }
    public LocalDate getDataInicioCobertura() { return dataInicioCobertura; }
    public void setDataInicioCobertura(LocalDate dataInicioCobertura) { this.dataInicioCobertura = dataInicioCobertura; }
    public Boolean getAtivo() { return ativo; }
    public void setAtivo(Boolean ativo) { this.ativo = ativo; }
    public LocalDate getDataValidade() { return dataValidade; }
    public void setDataValidade(LocalDate dataValidade) { this.dataValidade = dataValidade; }
    public LocalDate getDataExclusao() { return dataExclusao; }
    public void setDataExclusao(LocalDate dataExclusao) { this.dataExclusao = dataExclusao; }
    public String getRedeAtendimento() { return redeAtendimento; }
    public void setRedeAtendimento(String redeAtendimento) { this.redeAtendimento = redeAtendimento; }
    public Long getMotivoExclusao() { return motivoExclusao; }
    public void setMotivoExclusao(Long motivoExclusao) { this.motivoExclusao = motivoExclusao; }
    public String getGrauDependencia() { return grauDependencia; }
    public void setGrauDependencia(String grauDependencia) { this.grauDependencia = grauDependencia; }
    public LocalDateTime getDataAtualizacao() { return dataAtualizacao; }
    public void setDataAtualizacao(LocalDateTime dataAtualizacao) { this.dataAtualizacao = dataAtualizacao; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
