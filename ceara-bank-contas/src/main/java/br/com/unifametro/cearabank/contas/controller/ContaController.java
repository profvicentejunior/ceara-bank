package br.com.unifametro.cearabank.contas.controller;

import java.math.BigDecimal;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.unifametro.cearabank.contas.dto.ContaRequestDTO;
import br.com.unifametro.cearabank.contas.dto.ContaResponseDTO;
import br.com.unifametro.cearabank.contas.dto.MovimentacaoRequestDTO;
import br.com.unifametro.cearabank.contas.dto.SaldoResponseDTO;
import br.com.unifametro.cearabank.contas.service.ContaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/contas")
@Tag(name = "Contas", description = "Endpoints para consulta de saldo e movimentação atômica de contas.")
public class ContaController {

    private final ContaService service;

    public ContaController(ContaService service) {
        this.service = service;
    }

    @Operation(summary = "Consulta Saldo por Username",
               description = "Endpoint interno que retorna o saldo e titular de uma conta.")
    @GetMapping("/saldo/{username}")
    public ResponseEntity<SaldoResponseDTO> consultarSaldo(@PathVariable("username") String username) {
        try {
            return ResponseEntity.ok(service.consultarSaldo(username));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @Operation(summary = "Realiza Débito Atômico",
               description = "Endpoint interno para debitar o valor de uma conta. Retorna 204 se sucesso.")
    @PostMapping("/debitar")
    public ResponseEntity<Void> processarDebito(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @RequestHeader(value = "traceparent", required = false) String traceparent,
            @RequestBody MovimentacaoRequestDTO request) {
        return executarComRastro(correlationId, traceparent, () -> service.processarDebito(idempotencyKey, request));
    }

    @Operation(summary = "Realiza Crédito Atômico",
               description = "Endpoint interno para creditar o valor de uma conta na SAGA. Retorna 204 se sucesso.")
    @PostMapping("/creditar")
    public ResponseEntity<Void> processarCredito(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @RequestHeader(value = "traceparent", required = false) String traceparent,
            @RequestBody MovimentacaoRequestDTO request) {
        return executarComRastro(correlationId, traceparent, () -> service.processarCredito(idempotencyKey, request));
    }

    @Operation(summary = "Realiza Estorno Atômico",
               description = "Endpoint interno de compensação SAGA para estornar o valor de uma conta. Retorna 204 se sucesso.")
    @PostMapping("/estornar")
    public ResponseEntity<Void> processarEstorno(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @RequestHeader(value = "traceparent", required = false) String traceparent,
            @RequestBody MovimentacaoRequestDTO request) {
        return executarComRastro(correlationId, traceparent, () -> service.processarEstorno(idempotencyKey, request));
    }

    @Operation(summary = "Adiciona Conta para Teste (Utilitário)",
               description = "Cria uma conta com saldo inicial para fins de teste e desenvolvimento.")
    @PostMapping("/criarContaTeste")
    public ResponseEntity<String> criarContaTeste(@RequestParam String id, @RequestParam BigDecimal saldoInicial) {
        service.criarContaTeste(id, saldoInicial);
        return ResponseEntity.status(HttpStatus.CREATED).body("Conta " + id + " criada com saldo: " + saldoInicial);
    }

    @Operation(summary = "Adiciona Conta real (Frontend)",
               description = "Cria uma conta real com saldo zerado.")
    @PostMapping
    public ResponseEntity<ContaResponseDTO> criarConta(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody ContaRequestDTO dto) {
        ContaResponseDTO response = service.criarConta(idempotencyKey, dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/buscarMinhaConta")
    public ResponseEntity<ContaResponseDTO> buscarMinhaConta() {
        return ResponseEntity.ok(service.buscarMinhaConta());
    }

    private ResponseEntity<Void> executarComRastro(String correlationId, String traceparent, Runnable acao) {
        String corrId = (correlationId != null && !correlationId.isBlank()) ? correlationId : UUID.randomUUID().toString();
        MDC.put("correlationId", corrId);
        if (traceparent != null && !traceparent.isBlank()) {
            MDC.put("traceparent", traceparent);
        }
        try {
            acao.run();
            return ResponseEntity.noContent().header("X-Correlation-Id", corrId).build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().header("X-Correlation-Id", corrId).build();
        } catch (ObjectOptimisticLockingFailureException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).header("X-Correlation-Id", corrId).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).header("X-Correlation-Id", corrId).build();
        } finally {
            MDC.remove("correlationId");
            MDC.remove("traceparent");
        }
    }
}