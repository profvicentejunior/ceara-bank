package br.com.unifametro.cearabank.contas.dto;

import br.com.unifametro.cearabank.contas.enums.TipoConta;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ContaRequestDTO(
        @NotBlank(message = "Nome completo é obrigatório")
        @Size(min = 3, max = 120, message = "Nome completo deve ter entre 3 e 120 caracteres")
        String nomeCompleto,

        @NotBlank(message = "CPF é obrigatório")
        @Pattern(regexp = "\\d{11}", message = "CPF deve conter 11 dígitos numéricos")
        String cpf,

        TipoConta tipoConta,

        @Email(message = "E-mail inválido")
        String email,

        @Pattern(regexp = "^$|\\d{10,11}", message = "Telefone deve conter DDD + número")
        String telefone,

        @Size(max = 120, message = "Chave PIX inválida")
        String chavePix
) {
    public ContaRequestDTO {
        if (tipoConta == null) {
            tipoConta = TipoConta.CORRENTE;
        }
    }
}