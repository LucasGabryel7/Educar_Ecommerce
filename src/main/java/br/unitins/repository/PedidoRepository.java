package br.unitins.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import br.unitins.dto.ItemPedidoResponseDTO;
import br.unitins.dto.PedidoClienteResponseDTO;
import br.unitins.model.Pedido;
import br.unitins.model.StatusPedido;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class PedidoRepository implements PanacheRepository<Pedido> {
    private static final String PEDIDO_COM_ITENS_DO_ALUNO = """
            select pedido.id, pedido.dataCriacao, pedido.status, pedido.valorTotal,
                   item.id, oferta.id, item.nomeOferta, item.precoUnitario, item.quantidade, item.subtotal
            from Pedido pedido left join pedido.itens item
            left join item.oferta oferta
            where pedido.aluno.id = :idAluno
            """;
    private static final String ORDEM_HISTORICO =
            " order by pedido.dataCriacao desc nulls last, pedido.id desc, item.id";

    public List<PedidoClienteResponseDTO> listarCompras(Long idAluno) {
        return consultarCompras(PEDIDO_COM_ITENS_DO_ALUNO, Map.of("idAluno", idAluno));
    }

    public Optional<PedidoClienteResponseDTO> buscarCompra(Long idAluno, Long idPedido) {
        return consultarCompras(PEDIDO_COM_ITENS_DO_ALUNO + " and pedido.id = :idPedido",
                Map.of("idAluno", idAluno, "idPedido", idPedido)).stream().findFirst();
    }

    private List<PedidoClienteResponseDTO> consultarCompras(String hql, Map<String, Long> parametros) {
        var consulta = getEntityManager().createQuery(hql + ORDEM_HISTORICO, LinhaCompra.class);
        parametros.forEach(consulta::setParameter);
        return consulta.getResultList().stream()
                .collect(Collectors.groupingBy(LinhaCompra::idPedido, LinkedHashMap::new, Collectors.toList()))
                .values().stream().map(linhas -> linhas.getFirst().paraPedido(linhas)).toList();
    }

    private record LinhaCompra(Long idPedido, LocalDateTime dataCriacao, StatusPedido status, BigDecimal valorTotal,
            Long idItem, Long idOferta, String nomeOferta, BigDecimal precoUnitario, Integer quantidade,
            BigDecimal subtotal) {
        PedidoClienteResponseDTO paraPedido(List<LinhaCompra> linhas) {
            List<ItemPedidoResponseDTO> itens = linhas.stream().filter(linha -> linha.idItem() != null)
                    .map(linha -> new ItemPedidoResponseDTO(linha.idItem(), linha.idOferta(), linha.nomeOferta(),
                            linha.precoUnitario(), linha.quantidade(), linha.subtotal()))
                    .toList();
            return new PedidoClienteResponseDTO(idPedido, dataCriacao, status, valorTotal, itens);
        }
    }

    public boolean existeParaAluno(Long idAluno) {
        return count("aluno.id", idAluno) > 0;
    }

    public List<Pedido> findByAluno(Long alunoId) {
        return find("aluno.id", alunoId).list();
    }

    public List<Pedido> findByStatus(StatusPedido status) {
        return find("status", status).list();
    }
}
