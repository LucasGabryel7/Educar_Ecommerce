package br.unitins.dto;

import java.util.Set;

import org.hibernate.validator.constraints.CodePointLength;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RedefinirSenhaDTO(
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}", message = "Código de recuperação inválido.") String token,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank @CodePointLength(min = 8) @Size(max = 72) String novaSenha,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank @Size(max = 72) String confirmacaoNovaSenha,
        @JsonIgnore @AssertTrue(message = "Use somente os campos permitidos com valores textuais.")
        boolean requisicaoValida
) {
    private static final Set<String> CAMPOS = Set.of("token", "novaSenha", "confirmacaoNovaSenha");

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static RedefinirSenhaDTO doJson(JsonNode dados) {
        if (dados == null || !dados.isObject()) {
            return new RedefinirSenhaDTO(null, null, null, false);
        }
        boolean valido = dados.properties().stream().allMatch(
                campo -> CAMPOS.contains(campo.getKey()) && campo.getValue().isTextual());
        return new RedefinirSenhaDTO(dados.path("token").textValue(), dados.path("novaSenha").textValue(),
                dados.path("confirmacaoNovaSenha").textValue(), valido);
    }

    @Override
    public String toString() {
        return "RedefinirSenhaDTO[redigido]";
    }
}
