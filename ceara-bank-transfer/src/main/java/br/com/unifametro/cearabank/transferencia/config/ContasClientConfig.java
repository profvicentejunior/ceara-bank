package br.com.unifametro.cearabank.transferencia.config;

import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class ContasClientConfig {

    @Bean
    RestClient contasRestClient(
            @Value("${microservicos.contas.url}") String baseUrl,
            @Value("${microservicos.contas.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${microservicos.contas.read-timeout-ms:5000}") int readTimeoutMs) {

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    String corrId = MDC.get("correlationId");
                    if (corrId != null && !corrId.isBlank() && !request.getHeaders().containsKey("X-Correlation-Id")) {
                        request.getHeaders().add("X-Correlation-Id", corrId);
                    }
                    String traceparent = MDC.get("traceparent");
                    if (traceparent != null && !traceparent.isBlank() && !request.getHeaders().containsKey("traceparent")) {
                        request.getHeaders().add("traceparent", traceparent);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }
}