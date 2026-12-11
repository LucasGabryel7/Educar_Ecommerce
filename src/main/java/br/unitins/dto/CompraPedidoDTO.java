package br.unitins.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CompraPedidoDTO(
        @NotEmpty @Size(max = MAX_ITENS) List<@NotNull @Valid Item> itens,
        @JsonIgnore @AssertTrue(message = "Informe somente itens com idOferta e quantidade inteiros.")
        boolean requisicaoValida
) {
    private static final int MAX_ITENS = 50;

    public record Item(@Positive long idOferta, @Positive @Max(1000) int quantidade) {
    }

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static CompraPedidoDTO doJson(JsonNode dados) {
        if (!dados.isObject() || dados.size() != 1 || !dados.path("itens").isArray()) {
            return new CompraPedidoDTO(null, false);
        }
        JsonNode itens = dados.path("itens");
        if (itens.size() > MAX_ITENS) {
            return new CompraPedidoDTO(null, false);
        }
        if (!itens.valueStream().allMatch(CompraPedidoDTO::itemValido)) {
            return new CompraPedidoDTO(null, false);
        }
        return new CompraPedidoDTO(itens.valueStream()
                .map(item -> new Item(item.get("idOferta").longValue(), item.get("quantidade").intValue()))
                .toList(), true);
    }

    private static boolean itemValido(JsonNode item) {
        JsonNode idOferta = item.path("idOferta");
        JsonNode quantidade = item.path("quantidade");
        return item.isObject() && item.size() == 2
                && idOferta.isIntegralNumber() && idOferta.canConvertToLong()
                && quantidade.isIntegralNumber() && quantidade.canConvertToInt();
    }
}
