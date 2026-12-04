package br.unitins.dto;

import org.hibernate.validator.constraints.CodePointLength;
import org.hibernate.validator.constraints.br.CPF;

import br.unitins.model.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CadastroCompletoDTO(
        @NotBlank @Size(min = 2, max = 100) String nome,
        @NotBlank @Email @Size(max = 100) String email,
        @NotBlank @CodePointLength(min = 8) String senha,
        @NotBlank @CPF(message = "O CPF informado é inválido.") String cpf,
        @NotBlank @Size(min = 8, max = 20) String telefone
) {
    public CadastroCompletoDTO {
        nome = nome == null ? null : nome.strip();
        email = email == null ? null : Usuario.normalizarEmail(email);
        telefone = telefone == null ? null : telefone.strip();
    }

    @Override
    public String toString() {
        return "CadastroCompletoDTO[redigido]";
    }
}
