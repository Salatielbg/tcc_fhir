package com.tcc.worker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "TB_EXAME_ANALITICO", schema = "RAW")
public class ExameAnaliticoEntity {

    @Id
    @Column(name = "ID", nullable = false)
    private Long id;

    @Column(name = "ID_PACIENTE_FK")
    private Long idPacienteFk;

    @Column(name = "COD_ORIGINAL", length = 50)
    private String codOriginal;

    @Column(name = "COD_LOINC", length = 50)
    private String codLoinc;

    @Column(name = "DESCRICAO_EXAME", length = 255)
    private String descricaoExame;

    @Column(name = "VALOR_RESULTADO", precision = 10, scale = 2)
    private BigDecimal valorResultado;

    @Column(name = "UNIDADE_MEDIDA", length = 20)
    private String unidadeMedida;

    @Column(name = "STATUS_OBSERVACAO", length = 50)
    private String statusObservacao;

    @Column(name = "DATA_COLETA")
    private LocalDateTime dataColeta;

    @Column(name = "DATA_PROCESSAMENTO")
    private LocalDateTime dataProcessamento;

    public ExameAnaliticoEntity() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getIdPacienteFk() {
        return idPacienteFk;
    }

    public void setIdPacienteFk(Long idPacienteFk) {
        this.idPacienteFk = idPacienteFk;
    }

    public String getCodOriginal() {
        return codOriginal;
    }

    public void setCodOriginal(String codOriginal) {
        this.codOriginal = codOriginal;
    }

    public String getCodLoinc() {
        return codLoinc;
    }

    public void setCodLoinc(String codLoinc) {
        this.codLoinc = codLoinc;
    }

    public String getDescricaoExame() {
        return descricaoExame;
    }

    public void setDescricaoExame(String descricaoExame) {
        this.descricaoExame = descricaoExame;
    }

    public BigDecimal getValorResultado() {
        return valorResultado;
    }

    public void setValorResultado(BigDecimal valorResultado) {
        this.valorResultado = valorResultado;
    }

    public String getUnidadeMedida() {
        return unidadeMedida;
    }

    public void setUnidadeMedida(String unidadeMedida) {
        this.unidadeMedida = unidadeMedida;
    }

    public String getStatusObservacao() {
        return statusObservacao;
    }

    public void setStatusObservacao(String statusObservacao) {
        this.statusObservacao = statusObservacao;
    }

    public LocalDateTime getDataColeta() {
        return dataColeta;
    }

    public void setDataColeta(LocalDateTime dataColeta) {
        this.dataColeta = dataColeta;
    }

    public LocalDateTime getDataProcessamento() {
        return dataProcessamento;
    }

    public void setDataProcessamento(LocalDateTime dataProcessamento) {
        this.dataProcessamento = dataProcessamento;
    }
}
