package br.com.unifametro.cearabank.transferencia.service;

import br.com.unifametro.cearabank.transferencia.dto.TransferenciaRequestDTO;
import br.com.unifametro.cearabank.transferencia.dto.TransferenciaResponseDTO;
import br.com.unifametro.cearabank.transferencia.dto.contas.MovimentacaoRequestDTO;
import br.com.unifametro.cearabank.transferencia.dto.contas.SaldoResponseDTO;
import br.com.unifametro.cearabank.transferencia.enums.StatusTransferencia;
import br.com.unifametro.cearabank.transferencia.model.Transferencia;
import br.com.unifametro.cearabank.transferencia.repository.TransferenciaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class TransferenciaService {

    private static final Logger log = LoggerFactory.getLogger(TransferenciaService.class);

    private final TransferenciaRepository repository;
    private final RestClient contasRestClient;
    private final NotificacaoIntegratorService notificacaoIntegratorService;

    public TransferenciaService(
            TransferenciaRepository repository,
            NotificacaoIntegratorService notificacaoIntegratorService,
            @Qualifier("contasRestClient") RestClient contasRestClient) {
        this.repository = repository;
        this.notificacaoIntegratorService = notificacaoIntegratorService;
        this.contasRestClient = contasRestClient;
    }

    // --- MÉTODOS AUXILIARES ---

    private TransferenciaResponseDTO toDTO(Transferencia model) {
        return new TransferenciaResponseDTO(
                model.getId(),
                model.getContaOrigem(),
                model.getContaDestino(),
                model.getValor(),
                model.getTipo(),
                model.getDataHora(),
                model.getStatus().toString()
        );
    }

    private String chaveBase(String idempotencyKey) {
        return (idempotencyKey != null && !idempotencyKey.isBlank())
                ? idempotencyKey
                : UUID.randomUUID().toString();
    }

    // --- LÓGICA DE INTEGRAÇÃO (RESTCLIENT) ---
    @io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker(
            name = "contasService",
            fallbackMethod = "fallbackSaldo"
    )
    protected BigDecimal consultarSaldo(String username, String correlationId, String traceparent) {
        try {
            SaldoResponseDTO response = contasRestClient.get()
                    .uri("/saldo/{username}", username)
                    .headers(h -> aplicarHeadersRastro(h, null, correlationId, traceparent))
                    .retrieve()
                    .body(SaldoResponseDTO.class);

            if (response != null && response.getSaldo() != null) {
                return response.getSaldo();
            }
            throw new IllegalStateException("Resposta de saldo nula ou inválida do serviço de contas.");
        } catch (HttpClientErrorException.NotFound e) {
            throw new IllegalArgumentException("Conta de origem não encontrada no sistema bancário.");
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao comunicar com o serviço de contas para consultar saldo.", e);
        }
    }

    private BigDecimal fallbackSaldo(String username, String correlationId, String traceparent, Throwable ex) {
        if (ex instanceof IllegalArgumentException iae) {
            throw iae;
        }
        if (ex instanceof io.github.resilience4j.circuitbreaker.CallNotPermittedException cnpe) {
            throw cnpe;
        }
        throw new IllegalStateException("Serviço de contas indisponível na consulta de saldo.", ex);
    }

    protected void realizarDebito(String conta, TransferenciaRequestDTO request, String idemKey, String corrId, String traceparent) {
        MovimentacaoRequestDTO movimentacao = new MovimentacaoRequestDTO(
                conta,
                request.getValor(),
                request.getTipo().name() + "_DEBITO",
                request.getDescricao() != null ? request.getDescricao() : "Transferência " + request.getTipo().name()
        );
        enviarMovimentacao("/debitar", movimentacao, idemKey, corrId, traceparent, "DEBITO");
    }

    protected void realizarCredito(TransferenciaRequestDTO request, String idemKey, String corrId, String traceparent) {
        String destino = request.getContaDestinatario();
        MovimentacaoRequestDTO movimentacao = new MovimentacaoRequestDTO(
                destino,
                request.getValor(),
                request.getTipo().name() + "_CREDITO",
                request.getDescricao() != null ? request.getDescricao() : "Crédito transferência " + request.getTipo().name()
        );
        enviarMovimentacao("/creditar", movimentacao, idemKey, corrId, traceparent, "CREDITO");
    }

    protected void realizarEstorno(String conta, TransferenciaRequestDTO request, String idemKey, String corrId, String traceparent) {
        MovimentacaoRequestDTO movimentacao = new MovimentacaoRequestDTO(
                conta,
                request.getValor(),
                request.getTipo().name() + "_ESTORNO",
                "Compensação SAGA - " + (request.getDescricao() != null ? request.getDescricao() : request.getTipo().name())
        );
        enviarMovimentacao("/estornar", movimentacao, idemKey, corrId, traceparent, "ESTORNO");
    }

    private void enviarMovimentacao(
            String uri,
            MovimentacaoRequestDTO body,
            String idemKey,
            String corrId,
            String traceparent,
            String etapa) {
        try {
            contasRestClient.post()
                    .uri(uri)
                    .headers(h -> aplicarHeadersRastro(h, idemKey, corrId, traceparent))
                    .body(body)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        throw HttpClientErrorException.create(
                                res.getStatusCode(),
                                res.getStatusText(),
                                res.getHeaders(),
                                res.getBody().readAllBytes(),
                                null
                        );
                    })
                    .toBodilessEntity();
        } catch (HttpClientErrorException.BadRequest e) {
            throw new IllegalArgumentException("Falha na regra de negócio (" + etapa + ") no serviço de contas.", e);
        } catch (Exception e) {
            throw new IllegalStateException("Falha crítica em " + etapa + " no serviço de contas.", e);
        }
    }

    private void aplicarHeadersRastro(
            org.springframework.http.HttpHeaders headers,
            String idemKey,
            String corrId,
            String traceparent) {
        if (idemKey != null && !idemKey.isBlank()) {
            headers.set("Idempotency-Key", idemKey);
        }
        if (corrId != null && !corrId.isBlank()) {
            headers.set("X-Correlation-Id", corrId);
        }
        if (traceparent != null && !traceparent.isBlank()) {
            headers.set("traceparent", traceparent);
        }
    }

    // --- MÉTODOS DE NEGÓCIO PRINCIPAIS ---

    public TransferenciaResponseDTO processarTransferencia(String remetenteUsername, TransferenciaRequestDTO dto) {
        return processarTransferencia(
                remetenteUsername,
                dto,
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                null
        );
    }

    @Transactional(noRollbackFor = IllegalStateException.class)
    public TransferenciaResponseDTO processarTransferencia(
            String remetenteUsername,
            TransferenciaRequestDTO dto,
            String idempotencyKey,
            String correlationId,
            String traceparent) {

        String corrId = (correlationId != null && !correlationId.isBlank())
                ? correlationId
                : UUID.randomUUID().toString();
        String baseKey = chaveBase(idempotencyKey);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<Transferencia> existente = repository.findByIdempotencyKey(idempotencyKey);
            if (existente.isPresent()) {
                log.info("event=saga_idempotent_hit corrId={} idTx={} idem={}",
                        corrId, existente.get().getId(), idempotencyKey);
                return toDTO(existente.get());
            }
        }

        Transferencia tx = new Transferencia();
        tx.setIdempotencyKey(idempotencyKey);
        tx.setCorrelationId(corrId);
        tx.setTraceparent(traceparent);
        tx.setContaOrigem(remetenteUsername);
        tx.setContaDestino(dto.getDocumentoDestinatario() + " - " + dto.getContaDestinatario());
        tx.setValor(dto.getValor());
        tx.setTipo(dto.getTipo());
        tx.setDataHora(LocalDateTime.now());
        tx.setStatus(StatusTransferencia.PENDENTE);
        tx = repository.save(tx);

        BigDecimal saldoAtual = consultarSaldo(remetenteUsername, corrId, traceparent);
        if (saldoAtual.compareTo(dto.getValor()) < 0) {
            tx.setStatus(StatusTransferencia.FALHA);
            repository.save(tx);
            throw new IllegalArgumentException("Saldo insuficiente. Saldo atual: R$" + saldoAtual);
        }

        // Passo 1: Débito na origem
        realizarDebito(remetenteUsername, dto, baseKey + ":DEB", corrId, traceparent);

        // Passo 2: Crédito no destino (com compensação SAGA se falhar)
        try {
            realizarCredito(dto, baseKey + ":CRD", corrId, traceparent);
            tx.setStatus(StatusTransferencia.SUCESSO);
            tx = repository.save(tx);
            log.info("event=saga_completed corrId={} idTx={} idem={}", corrId, tx.getId(), baseKey);
        } catch (Exception e) {
            log.warn("event=saga_credit_failed corrId={} idTx={} idem={}", corrId, tx.getId(), baseKey);
            try {
                realizarEstorno(remetenteUsername, dto, baseKey + ":EST", corrId, traceparent);
                tx.setStatus(StatusTransferencia.ESTORNADA);
                repository.save(tx);
                log.info("event=saga_compensated corrId={} idTx={} idem={}", corrId, tx.getId(), baseKey);
            } catch (Exception estornoFalhou) {
                tx.setStatus(StatusTransferencia.FALHA);
                repository.save(tx);
                log.error("event=saga_compensation_failed corrId={} idTx={} idem={}",
                        corrId, tx.getId(), baseKey, estornoFalhou);
            }
            throw new IllegalStateException("Falha na transferência; compensação acionada. corrId=" + corrId, e);
        }

        notificacaoIntegratorService.notificarAssincronamente(tx);
        return toDTO(tx);
    }

    public Optional<TransferenciaResponseDTO> consultarStatus(String id) {
        return repository.findById(id).map(this::toDTO);
    }

    public List<TransferenciaResponseDTO> listarExtratoConta(String conta) {
        return repository.findByContaOrigemOrContaDestinoOrderByDataHoraDesc(conta, conta)
                .stream()
                .map(this::toDTO)
                .toList();
    }

    public List<TransferenciaResponseDTO> listarPorStatus(StatusTransferencia status) {
        return repository.findByStatus(status)
                .stream()
                .map(this::toDTO)
                .toList();
    }

    @Transactional
    public Optional<TransferenciaResponseDTO> estornarTransferencia(String id) {
        return repository.findById(id).map(transf -> {
            transf.setStatus(StatusTransferencia.ESTORNADA);
            Transferencia salva = repository.save(transf);
            notificacaoIntegratorService.notificarAssincronamente(salva);
            return toDTO(salva);
        });
    }

    @Transactional
    public TransferenciaResponseDTO agendarTransferencia(
            String remetenteUsername,
            TransferenciaRequestDTO dto,
            LocalDateTime dataAgendamento) {
        Transferencia agendada = new Transferencia();
        agendada.setContaOrigem(remetenteUsername);
        agendada.setContaDestino(dto.getDocumentoDestinatario() + " - " + dto.getContaDestinatario());
        agendada.setValor(dto.getValor());
        agendada.setTipo(dto.getTipo());
        agendada.setDataHora(dataAgendamento);
        agendada.setStatus(StatusTransferencia.AGENDADA);
        return toDTO(repository.save(agendada));
    }

    @Transactional
    public boolean cancelarAgendamento(String id) {
        return repository.findById(id)
                .filter(transf -> transf.getStatus() == StatusTransferencia.AGENDADA)
                .map(transf -> {
                    repository.delete(transf);
                    return true;
                })
                .orElse(false);
    }

    public BigDecimal calcularTotalTransferidoNoDia(String data) {
        log.info("event=daily_summary_query data={}", data);
        return repository.calcularTotalTransferidoNoDia(data).orElse(BigDecimal.ZERO);
    }
}