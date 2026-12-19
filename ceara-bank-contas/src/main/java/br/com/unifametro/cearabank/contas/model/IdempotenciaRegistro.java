package br.com.unifametro.cearabank.contas.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@NoArgsConstructor
public class IdempotenciaRegistro {

    @Id
    private String idempotencyKey; // Chave enviada no header

    private String contaId;
    private BigDecimal valor;
    private LocalDateTime processadoEm;

    public IdempotenciaRegistro(String idempotencyKey, String contaId, BigDecimal valor) {
        this.idempotencyKey = idempotencyKey;
        this.contaId = contaId;
        this.valor = valor;
        this.processadoEm = LocalDateTime.now();
    }
}