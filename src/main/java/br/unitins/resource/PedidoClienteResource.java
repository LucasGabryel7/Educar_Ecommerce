package br.unitins.resource;

import java.util.List;

import org.jboss.logging.Logger;

import br.unitins.dto.CompraPedidoDTO;
import br.unitins.dto.PedidoClienteResponseDTO;
import br.unitins.service.PedidoService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

@Path("/usuarios/me/pedidos")
@RolesAllowed("CLIENTE")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PedidoClienteResource {

    private static final Logger LOG = Logger.getLogger(PedidoClienteResource.class);

    @Inject
    PedidoService pedidos;

    @POST
    public Response comprar(@NotNull @Valid CompraPedidoDTO dto, @Context UriInfo uriInfo) {
        PedidoClienteResponseDTO pedido = pedidos.comprar(dto);
        LOG.infof("Pedido de compra do cliente criado (id=%d).", pedido.id());
        return Response.created(uriInfo.getAbsolutePathBuilder().path(pedido.id().toString()).build())
                .entity(pedido).build();
    }

    @GET
    public List<PedidoClienteResponseDTO> listar() {
        LOG.debug("Consulta do histórico de compras do cliente.");
        return pedidos.listarCompras();
    }

    @GET
    @Path("/{id}")
    public PedidoClienteResponseDTO buscar(@PathParam("id") Long id) {
        LOG.debug("Consulta de pedido do histórico de compras por ID.");
        return pedidos.buscarCompra(id);
    }
}
