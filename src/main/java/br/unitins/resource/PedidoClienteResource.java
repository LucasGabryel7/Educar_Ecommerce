package br.unitins.resource;

import java.util.List;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.headers.Header;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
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

@Tag(name = "Compras e histórico",
        description = "Registro e consultas de compras pelo perfil CLIENTE.")
@Path("/usuarios/me/pedidos")
@RolesAllowed("CLIENTE")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PedidoClienteResource {

    private static final Logger LOG = Logger.getLogger(PedidoClienteResource.class);

    @Inject
    PedidoService pedidos;

    @POST
    @Operation(summary = "Registrar uma compra",
            description = "Requer cadastro completo com aluno ativo. Aceita até 50 ofertas distintas e 1.000 unidades de cada oferta. O servidor calcula o preço e inicia o pedido em AGUARDANDO_PAGAMENTO.")
    @APIResponse(responseCode = "201", description = "Pedido de compra registrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = PedidoClienteResponseDTO.class)),
            headers = @Header(name = "Location", description = "URL para consultar o pedido criado.",
                    schema = @Schema(type = SchemaType.STRING, format = "uri")))
    @APIResponse(responseCode = "400", description = "Itens ou quantidades inválidos, itens duplicados ou valor acima do limite.")
    @APIResponse(responseCode = "404", description = "Uma das ofertas não foi encontrada.")
    @APIResponse(responseCode = "409", description = "Cadastro incompleto ou aluno inativo.")
    public Response comprar(@NotNull @Valid CompraPedidoDTO dto, @Context UriInfo uriInfo) {
        PedidoClienteResponseDTO pedido = pedidos.comprar(dto);
        LOG.infof("Pedido de compra do cliente criado (id=%d).", pedido.id());
        return Response.created(uriInfo.getAbsolutePathBuilder().path(pedido.id().toString()).build())
                .entity(pedido).build();
    }

    @GET
    @Operation(summary = "Listar o próprio histórico de compras",
            description = "Inclui todos os status. Contas sem aluno vinculado recebem uma lista vazia.")
    public List<PedidoClienteResponseDTO> listar() {
        LOG.debug("Consulta do histórico de compras do cliente.");
        return pedidos.listarCompras();
    }

    @GET
    @Path("/{id}")
    @Operation(summary = "Consultar uma compra do próprio histórico")
    @APIResponse(responseCode = "404", description = "Pedido não encontrado no histórico do titular.")
    @APIResponse(responseCode = "200", description = "Dados do pedido do titular.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = PedidoClienteResponseDTO.class)))
    public PedidoClienteResponseDTO buscar(@PathParam("id") Long id) {
        LOG.debug("Consulta de pedido do histórico de compras por ID.");
        return pedidos.buscarCompra(id);
    }
}
