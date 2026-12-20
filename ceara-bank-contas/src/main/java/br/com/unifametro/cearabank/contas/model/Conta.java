package br.com.unifametro.cearabank.contas.model;

import br.com.unifametro.cearabank.contas.enums.TipoConta;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
public class Conta {

    @Id
    private String id;

    private String usuarioId;
    private String agencia;
    private String numeroConta;

    private String cpfTitular;
    private String nomeTitular;

    @Enumerated(EnumType.STRING)
    private TipoConta tipoConta;

    private String email;
    private String telefone;
    private String chavePix;

    private BigDecimal saldo;
    private LocalDateTime dataCriacao;

    @Version
    private Long version;

    public Conta() {
        this.dataCriacao = LocalDateTime.now();
        this.saldo = BigDecimal.ZERO;
        this.tipoConta = TipoConta.CORRENTE;
    }
}