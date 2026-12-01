package com.tcc.worker.infrastructure.repository;

import com.tcc.worker.domain.ExameAnaliticoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface ExameAnaliticoRepository extends JpaRepository<ExameAnaliticoEntity, Long> {

    @Modifying
    @Transactional
    @Query(value = """
        INSERT INTO RAW.TB_EXAME_ANALITICO (
            ID, ID_PACIENTE_FK, COD_ORIGINAL, COD_LOINC, DESCRICAO_EXAME,
            VALOR_RESULTADO, UNIDADE_MEDIDA, STATUS_OBSERVACAO, DATA_COLETA, DATA_PROCESSAMENTO
        ) VALUES (
            :#{#e.id}, :#{#e.idPacienteFk}, :#{#e.codOriginal}, :#{#e.codLoinc}, :#{#e.descricaoExame},
            :#{#e.valorResultado}, :#{#e.unidadeMedida}, :#{#e.statusObservacao}, :#{#e.dataColeta}, :#{#e.dataProcessamento}
        )
        ON CONFLICT (ID) DO UPDATE SET
            ID_PACIENTE_FK = EXCLUDED.ID_PACIENTE_FK,
            COD_ORIGINAL = EXCLUDED.COD_ORIGINAL,
            COD_LOINC = EXCLUDED.COD_LOINC,
            DESCRICAO_EXAME = EXCLUDED.DESCRICAO_EXAME,
            VALOR_RESULTADO = EXCLUDED.VALOR_RESULTADO,
            UNIDADE_MEDIDA = EXCLUDED.UNIDADE_MEDIDA,
            STATUS_OBSERVACAO = EXCLUDED.STATUS_OBSERVACAO,
            DATA_COLETA = EXCLUDED.DATA_COLETA,
            DATA_PROCESSAMENTO = EXCLUDED.DATA_PROCESSAMENTO
    """, nativeQuery = true)
    void upsertExame(@Param("e") ExameAnaliticoEntity e);
}
