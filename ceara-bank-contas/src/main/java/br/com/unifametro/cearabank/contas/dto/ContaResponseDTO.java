package br.com.unifametro.cearabank.contas.dto;

import java.math.BigDecimal;
import java.util.UUID;

import br.com.unifametro.cearabank.contas.enums.TipoConta;

public record ContaResponseDTO(
        UUID contaId,
        String agencia,
        String numeroConta,
        BigDecimal saldo,
        String nomeCompleto,
        String cpf,
        TipoConta tipoConta,
        String email,
        String telefone,
        String chavePix
) {}