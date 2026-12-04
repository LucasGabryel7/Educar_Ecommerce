package br.unitins.dto;

import java.util.Set;

import org.hibernate.validator.constraints.CodePointLength;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AlterarSenhaDTO(
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank @Size(max = 72) String senhaAtual,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank @CodePointLength(min = 8) @Size(max = 72) String novaSenha,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank @Size(max = 72) String confirmacaoNovaSenha,
        @JsonIgnore @AssertTrue(message = "Use somente os campos de senha com valores textuais.")
        boolean requisicaoValida
) {
    private static final Set<String> CAMPOS = Set.of("senhaAtual", "novaSenha", "confirmacaoNovaSenha");

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static AlterarSenhaDTO doJson(JsonNode dados) {
        if (dados == null || !dados.isObject()) {
            return new AlterarSenhaDTO(null, null, null, false);
        }
        boolean valido = dados.properties().stream().allMatch(
                campo -> CAMPOS.contains(campo.getKey()) && campo.getValue().isTextual());
        return new AlterarSenhaDTO(dados.path("senhaAtual").textValue(), dados.path("novaSenha").textValue(),
                dados.path("confirmacaoNovaSenha").textValue(), valido);
    }

    @Override
    public String toString() {
        return "AlterarSenhaDTO[redigido]";
    }
}
