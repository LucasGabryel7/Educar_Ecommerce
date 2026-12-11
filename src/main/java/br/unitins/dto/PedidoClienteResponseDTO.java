package br.unitins.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import br.unitins.model.ItemPedido;
import br.unitins.model.Pedido;
import br.unitins.model.StatusPedido;

public record PedidoClienteResponseDTO(
        Long id,
        LocalDateTime dataCriacao,
        StatusPedido status,
        BigDecimal valorTotal,
        List<ItemPedidoResponseDTO> itens
) {
    public static PedidoClienteResponseDTO fromEntity(Pedido pedido) {
        return new PedidoClienteResponseDTO(pedido.getId(), pedido.getDataCriacao(), pedido.getStatus(),
                pedido.getValorTotal(), pedido.getItens().stream()
                        .sorted(Comparator.comparing(ItemPedido::getId))
                        .map(ItemPedidoResponseDTO::fromEntity)
                        .toList());
    }
}
