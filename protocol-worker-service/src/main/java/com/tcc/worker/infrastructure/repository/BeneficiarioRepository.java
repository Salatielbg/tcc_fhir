package com.tcc.worker.infrastructure.repository;

import com.tcc.worker.domain.BeneficiarioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface BeneficiarioRepository extends JpaRepository<BeneficiarioEntity, Long> {

    @Modifying
    @Transactional
    @Query(value = """
        INSERT INTO RAW.TB_BENEFICIARIO_ANALITICO (
            ID, GRUPO, PESSOA, CONTRATO, NUMERO_CARTEIRA, TITULAR, FAMILIA,
            DATA_INICIO_COBERTURA, ATIVO, DATA_VALIDADE, DATA_EXCLUSAO,
            REDE_ATENDIMENTO, MOTIVO_EXCLUSAO, GRAU_DEPENDENCIA, DATA_ATUALIZACAO, CREATED_AT
        ) VALUES (
            :#{#b.id}, :#{#b.grupo}, :#{#b.pessoa}, :#{#b.contrato}, :#{#b.numeroCarteira}, :#{#b.titular}, :#{#b.familia},
            :#{#b.dataInicioCobertura}, :#{#b.ativo}, :#{#b.dataValidade}, :#{#b.dataExclusao},
            :#{#b.redeAtendimento}, :#{#b.motivoExclusao}, :#{#b.grauDependencia}, :#{#b.dataAtualizacao}, :#{#b.createdAt}
        )
        ON CONFLICT (ID) DO UPDATE SET
            GRUPO = EXCLUDED.GRUPO,
            PESSOA = EXCLUDED.PESSOA,
            CONTRATO = EXCLUDED.CONTRATO,
            NUMERO_CARTEIRA = EXCLUDED.NUMERO_CARTEIRA,
            TITULAR = EXCLUDED.TITULAR,
            FAMILIA = EXCLUDED.FAMILIA,
            DATA_INICIO_COBERTURA = EXCLUDED.DATA_INICIO_COBERTURA,
            ATIVO = EXCLUDED.ATIVO,
            DATA_VALIDADE = EXCLUDED.DATA_VALIDADE,
            DATA_EXCLUSAO = EXCLUDED.DATA_EXCLUSAO,
            REDE_ATENDIMENTO = EXCLUDED.REDE_ATENDIMENTO,
            MOTIVO_EXCLUSAO = EXCLUDED.MOTIVO_EXCLUSAO,
            GRAU_DEPENDENCIA = EXCLUDED.GRAU_DEPENDENCIA,
            DATA_ATUALIZACAO = EXCLUDED.DATA_ATUALIZACAO
    """, nativeQuery = true)
    void upsertBeneficiario(@Param("b") BeneficiarioEntity b);
}
