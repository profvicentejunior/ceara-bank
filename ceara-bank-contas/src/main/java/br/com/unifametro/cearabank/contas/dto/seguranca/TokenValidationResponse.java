package br.com.unifametro.cearabank.contas.dto.seguranca;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class TokenValidationResponse {

    private boolean valid;
    private String username;
    private String message;

    public TokenValidationResponse(boolean valid, String username, String message) {
        this.valid = valid;
        this.username = username;
        this.message = message;
    }

    public TokenValidationResponse(boolean valid, String username) {
        this(valid, username, "Token validado com sucesso.");
    }
}