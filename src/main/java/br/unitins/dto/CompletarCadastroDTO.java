package br.unitins.dto;

import org.hibernate.validator.constraints.br.CPF;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompletarCadastroDTO(
        @NotBlank @CPF(message = "O CPF informado é inválido.") String cpf,
        @NotBlank @Size(min = 8, max = 20) String telefone
) {
    public CompletarCadastroDTO {
        telefone = telefone == null ? null : telefone.strip();
    }

    @Override
    public String toString() {
        return "CompletarCadastroDTO[redigido]";
    }
}
