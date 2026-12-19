package br.com.unifametro.cearabank.transferencia.repository;

import br.com.unifametro.cearabank.transferencia.enums.StatusTransferencia;
import br.com.unifametro.cearabank.transferencia.model.Transferencia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface TransferenciaRepository extends JpaRepository<Transferencia, String> {

    Optional<Transferencia> findByIdempotencyKey(String idempotencyKey);

    List<Transferencia> findByContaOrigemOrContaDestinoOrderByDataHoraDesc(String contaOrigem, String contaDestino);

    List<Transferencia> findByStatus(StatusTransferencia status);

    @Query(value = """
            SELECT COALESCE(SUM(t.valor), 0)
            FROM transferencias t
            WHERE CAST(t.data_hora AS date) = CAST(:dataString AS date)
              AND t.status = 'SUCESSO'
            """, nativeQuery = true)
    Optional<BigDecimal> calcularTotalTransferidoNoDia(@Param("dataString") String dataString);
}