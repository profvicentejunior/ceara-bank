package br.com.unifametro.cearabank.contas.dto.seguranca;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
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