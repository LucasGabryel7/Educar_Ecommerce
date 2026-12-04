package br.unitins.dto;

import java.util.Set;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

import br.unitins.model.Usuario;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record EditarUsuarioDTO(
        @Size(min = 2, max = 100) String nome,
        @Email @Size(min = 1, max = 100) String email,
        @Size(min = 8, max = 20) String telefone,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @Size(max = 72) String senhaAtual,
        @JsonIgnore @AssertTrue(message = "Informe nome, e-mail ou telefone. Use apenas os campos permitidos e valores textuais não nulos.")
        boolean requisicaoValida
) {
    private static final Set<String> CAMPOS = Set.of("nome", "email", "telefone", "senhaAtual");

    public EditarUsuarioDTO {
        nome = nome == null ? null : nome.strip();
        email = email == null ? null : Usuario.normalizarEmail(email);
        telefone = telefone == null ? null : telefone.strip();
    }

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static EditarUsuarioDTO doJson(JsonNode dados) {
        boolean valido = dados != null && dados.isObject()
                && (dados.has("nome") || dados.has("email") || dados.has("telefone"))
                && dados.properties().stream().allMatch(
                        campo -> CAMPOS.contains(campo.getKey()) && campo.getValue().isTextual());
        if (!valido) {
            return new EditarUsuarioDTO(null, null, null, null, false);
        }
        return new EditarUsuarioDTO(dados.path("nome").textValue(), dados.path("email").textValue(),
                dados.path("telefone").textValue(), dados.path("senhaAtual").textValue(), true);
    }

    @Override
    public String toString() {
        return "EditarUsuarioDTO[redigido]";
    }
}
