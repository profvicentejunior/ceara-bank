package br.com.unifametro.cearabank.transferencia.filter;

import java.io.IOException;
import java.util.Collections;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

import br.com.unifametro.cearabank.transferencia.config.AuthContext;
import br.com.unifametro.cearabank.transferencia.dto.seguranca.TokenValidationResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class TokenValidationFilter extends OncePerRequestFilter {

    @Value("${microservicos.security.url-validacao-token}")
    private String securityServiceValidationUrl;

    private final RestTemplate restTemplate = new RestTemplate();
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public static final String USERNAME_ATTRIBUTE = "authenticatedUsername";

    private static final String[] PUBLIC_URLS = {
        "/error",
        "/actuator/**",
        "/robots[0-9]+\\.txt",
        "/v3/api-docs/**",
        "/swagger-ui/**",
        "/swagger-ui.html"
    };

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String requestURI = request.getRequestURI();
        if (isPublicUrl(requestURI)) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            sendUnauthorized(response, "Token ausente ou inválido.");
            return;
        }

        String authenticatedUsername = validarTokenNoServicoSeguranca(authHeader, requestURI, response);
        if (authenticatedUsername == null) {
            return;
        }

        try {
            AuthContext.setToken(authHeader);
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                authenticatedUsername,
                null,
                Collections.emptyList()
            );
            SecurityContextHolder.getContext().setAuthentication(auth);
            request.setAttribute(USERNAME_ATTRIBUTE, authenticatedUsername);

            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
            AuthContext.clear();
        }
    }

    private boolean isPublicUrl(String requestURI) {
        for (String url : PUBLIC_URLS) {
            if (pathMatcher.match(url, requestURI)) {
                return true;
            }
        }
        return false;
    }

    private String validarTokenNoServicoSeguranca(
            String authHeader,
            String requestURI,
            HttpServletResponse response
    ) throws IOException {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.AUTHORIZATION, authHeader);
            HttpEntity<String> entity = new HttpEntity<>(headers);

            ResponseEntity<TokenValidationResponse> validationResponse = restTemplate.exchange(
                securityServiceValidationUrl,
                HttpMethod.GET,
                entity,
                TokenValidationResponse.class
            );

            TokenValidationResponse body = validationResponse.getBody();
            if (validationResponse.getStatusCode() == HttpStatus.OK && body != null && body.isValid()) {
                logger.info("Usuário autenticado com sucesso: " + body.getUsername());
                return body.getUsername();
            }

            sendUnauthorized(response, "Token ausente ou inválido.");
            return null;
        } catch (Exception e) {
            logger.error("Erro na validação do token para a URI: " + requestURI, e);
            sendUnauthorized(response, "Falha na validação do token: " + e.getMessage());
            return null;
        }
    }

    private void sendUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"status\": 401, \"message\": \"" + escapeJson(message) + "\"}");
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}