package br.unitins.dto;

import org.hibernate.validator.constraints.CodePointLength;

import br.unitins.model.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CadastroSimplesDTO(
        @NotBlank @Size(min = 2, max = 100) String nome,
        @NotBlank @Email @Size(max = 100) String email,
        @NotBlank @CodePointLength(min = 8) String senha
) {
    public CadastroSimplesDTO {
        nome = nome == null ? null : nome.strip();
        email = email == null ? null : Usuario.normalizarEmail(email);
    }

    @Override
    public String toString() {
        return "CadastroSimplesDTO[redigido]";
    }
}
