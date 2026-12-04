package br.unitins.dto;

import br.unitins.model.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitarRecuperacaoSenhaDTO(@NotBlank @Email @Size(max = 254) String email) {
    public SolicitarRecuperacaoSenhaDTO {
        email = email == null ? null : Usuario.normalizarEmail(email);
    }

    @Override
    public String toString() {
        return "SolicitarRecuperacaoSenhaDTO[redigido]";
    }
}
