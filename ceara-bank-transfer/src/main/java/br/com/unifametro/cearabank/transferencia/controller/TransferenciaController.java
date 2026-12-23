package br.com.unifametro.cearabank.transferencia.controller;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.unifametro.cearabank.transferencia.dto.TransferenciaRequestDTO;
import br.com.unifametro.cearabank.transferencia.dto.TransferenciaResponseDTO;
import br.com.unifametro.cearabank.transferencia.enums.StatusTransferencia;
import br.com.unifametro.cearabank.transferencia.filter.TokenValidationFilter;
import br.com.unifametro.cearabank.transferencia.service.TransferenciaService;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/transferencias")
@Tag(name = "Transferências", description = "Endpoints para gerenciamento de transações financeiras (PIX, TED, DOC)")
public class TransferenciaController {

    private static final Logger log = LoggerFactory.getLogger(TransferenciaController.class);

    private final TransferenciaService service;

    public TransferenciaController(TransferenciaService service) {
        this.service = service;
    }

    @Operation(
            summary = "Inicia uma nova transferência (PIX/TED/DOC)",
            description = "Processa a validação, SAGA e registro de uma transação. Requer Token Bearer."
    )
    @PostMapping
    public ResponseEntity<?> iniciarTransferencia(
            HttpServletRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationIdHeader,
            @RequestHeader(value = "traceparent", required = false) String traceparent,
            @Valid @RequestBody TransferenciaRequestDTO dto) {

        String remetenteUsername = (String) request.getAttribute(TokenValidationFilter.USERNAME_ATTRIBUTE);
        String corrId = resolverCorrelationId(correlationIdHeader);

        MDC.put("correlationId", corrId);
        if (traceparent != null && !traceparent.isBlank()) {
            MDC.put("traceparent", traceparent);
        }

        try {
            if (remetenteUsername == null || remetenteUsername.isBlank()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .header("X-Correlation-Id", corrId)
                        .body(Map.of(
                                "message", "Usuário remetente não identificado (falha de segurança na sessão).",
                                "correlationId", corrId
                        ));
            }

            TransferenciaResponseDTO response = service.processarTransferencia(
                    remetenteUsername, dto, idempotencyKey, corrId, traceparent
            );

            return ResponseEntity.status(HttpStatus.CREATED)
                    .header("X-Correlation-Id", corrId)
                    .body(response);

        } catch (IllegalArgumentException e) {
            log.warn("event=transfer_bad_request corrId={} acc={} reason=validation", corrId, remetenteUsername);
            return ResponseEntity.badRequest()
                    .header("X-Correlation-Id", corrId)
                    .body(Map.of(
                            "message", e.getMessage(),
                            "correlationId", corrId
                    ));
        } catch (CallNotPermittedException e) {
            log.warn("event=transfer_circuit_open corrId={} acc={}", corrId, remetenteUsername);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header("X-Correlation-Id", corrId)
                    .body(Map.of(
                            "message", "Serviço de contas temporariamente indisponível (circuito aberto).",
                            "correlationId", corrId
                    ));
        } catch (Exception e) {
            log.error("event=transfer_internal_error corrId={} acc={}", corrId, remetenteUsername, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .header("X-Correlation-Id", corrId)
                    .body(Map.of(
                            "message", "Erro interno ao processar a transferência.",
                            "correlationId", corrId
                    ));
        } finally {
            MDC.remove("correlationId");
            MDC.remove("traceparent");
        }
    }

    @Operation(summary = "Consulta o status de uma transferência por ID")
    @GetMapping("/{id}")
    public ResponseEntity<TransferenciaResponseDTO> consultarStatus(
            @Parameter(description = "ID da transação", example = "a1b2c3d4e5f6") @PathVariable String id) {
        return service.consultarStatus(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Lista o extrato de transferências de uma conta")
    @GetMapping("/extrato/{conta}")
    public ResponseEntity<List<TransferenciaResponseDTO>> listarExtratoConta(
            @Parameter(description = "Número da conta", example = "12345-X") @PathVariable String conta) {
        return ResponseEntity.ok(service.listarExtratoConta(conta));
    }

    @Operation(summary = "Lista transações pendentes de processamento")
    @GetMapping("/pendentes")
    public ResponseEntity<List<TransferenciaResponseDTO>> listarPendentes() {
        return ResponseEntity.ok(service.listarPorStatus(StatusTransferencia.PENDENTE));
    }

    @Operation(summary = "Estorna uma transação concluída")
    @PutMapping("/estornar/{id}")
    public ResponseEntity<TransferenciaResponseDTO> estornarTransferencia(
            @Parameter(description = "ID da transação a ser estornada") @PathVariable String id) {
        return service.estornarTransferencia(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Agenda uma transferência para o futuro")
    @PostMapping("/agendar")
    public ResponseEntity<?> agendarTransferencia(
            HttpServletRequest request,
            @Valid @RequestBody TransferenciaRequestDTO dto,
            @Parameter(description = "Data e Hora do agendamento (formato ISO)", example = "2025-12-31T10:00:00")
            @RequestParam String dataHoraAgendamento) {

        String remetenteUsername = (String) request.getAttribute(TokenValidationFilter.USERNAME_ATTRIBUTE);
        if (remetenteUsername == null || remetenteUsername.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Usuário remetente não identificado."));
        }

        LocalDateTime dataHora = LocalDateTime.parse(dataHoraAgendamento);
        TransferenciaResponseDTO response = service.agendarTransferencia(remetenteUsername, dto, dataHora);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @Operation(summary = "Cancela uma transferência previamente agendada")
    @DeleteMapping("/agendar/{id}")
    public ResponseEntity<Void> cancelarAgendamento(
            @Parameter(description = "ID da transação agendada") @PathVariable String id) {
        boolean cancelado = service.cancelarAgendamento(id);
        return cancelado ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    @Operation(summary = "Calcula o volume total de transferências em um dia")
    @GetMapping("/resumo/diario")
    public ResponseEntity<String> getResumoDiario(
            @Parameter(description = "Data para consulta (formato YYYY-MM-DD)", example = "2025-10-16")
            @RequestParam String data) {
        String valorFormatado = "R$ " + service.calcularTotalTransferidoNoDia(data);
        return ResponseEntity.ok("Resumo diário para " + data + ": " + valorFormatado);
    }

    private String resolverCorrelationId(String header) {
        return (header != null && !header.isBlank()) ? header.trim() : UUID.randomUUID().toString();
    }
}