package br.com.unifametro.cearabank.transferencia.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import br.com.unifametro.cearabank.transferencia.model.Transferencia;

/**
 * Serviço responsável pela integração com o microserviço de Notificação via HTTP (REST).
 */
@Service
public class NotificacaoIntegratorService {

    private static final Logger log = LoggerFactory.getLogger(NotificacaoIntegratorService.class);

    private final RestTemplate restTemplate;
    private final String notificacaoServiceUrl;
    private final boolean notificacaoEnabled;

    public NotificacaoIntegratorService(
            RestTemplate restTemplate,
            @Value("${service.notificacao.url:http://localhost:8085}") String notificacaoServiceUrl,
            @Value("${service.notificacao.enabled:true}") boolean notificacaoEnabled) {
        this.restTemplate = restTemplate;
        this.notificacaoServiceUrl = notificacaoServiceUrl;
        this.notificacaoEnabled = notificacaoEnabled;
    }

    public record NotificacaoRequestDTO(
            String transferenciaId,
            String contaOrigem,
            String contaDestino,
            BigDecimal valor,
            LocalDateTime dataHora,
            String status
    ) {}

    /**
     * Converte o objeto Transferencia em um DTO de Notificação e envia via REST.
     *
     * @param transferencia O objeto Transferencia concluído.
     */
    public void notificarAssincronamente(Transferencia transferencia) {
        if (!notificacaoEnabled || transferencia == null) {
            return;
        }

        NotificacaoRequestDTO notificacaoDTO = new NotificacaoRequestDTO(
                transferencia.getId(),
                transferencia.getContaOrigem(),
                transferencia.getContaDestino(),
                transferencia.getValor(),
                transferencia.getDataHora(),
                transferencia.getStatus() != null ? transferencia.getStatus().name() : null
        );

        String url = notificacaoServiceUrl + "/notificacoes/enviar-para-fila";

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            if (transferencia.getCorrelationId() != null && !transferencia.getCorrelationId().isBlank()) {
                headers.set("X-Correlation-Id", transferencia.getCorrelationId());
            }
            if (transferencia.getTraceparent() != null && !transferencia.getTraceparent().isBlank()) {
                headers.set("traceparent", transferencia.getTraceparent());
            }

            HttpEntity<NotificacaoRequestDTO> request = new HttpEntity<>(notificacaoDTO, headers);
            restTemplate.postForEntity(url, request, String.class);
            log.info("event=notificacao_enviada url={} idTx={} corrId={}",
                    url, transferencia.getId(), transferencia.getCorrelationId());
        } catch (Exception e) {
            // Falha secundária: não pode quebrar a transferência SAGA já concluída.
            log.warn("event=notificacao_falhou url={} idTx={} corrId={} msg={}",
                    url, transferencia.getId(), transferencia.getCorrelationId(), e.getMessage());
        }
    }
}