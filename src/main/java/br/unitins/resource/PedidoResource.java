package br.unitins.resource;

import java.util.List;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import br.unitins.dto.PedidoDTO;
import br.unitins.dto.PedidoResponseDTO;
import br.unitins.dto.StatusPedidoDTO;
import br.unitins.model.StatusPedido;
import br.unitins.service.PedidoService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Tag(name = "Pedidos administrativos",
        description = "Cadastro, consultas e gestão de status de pedidos pelo perfil ADMIN.")
@RolesAllowed("ADMIN")
@Path("/pedidos")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PedidoResource {
    private static final Logger LOG = Logger.getLogger(PedidoResource.class);

    @Inject
    PedidoService service;

    @GET
    public List<PedidoResponseDTO> listarTodos() {
        LOG.debug("Listagem de pedidos.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    @APIResponse(responseCode = "404", description = "Pedido não encontrado.")
    @APIResponse(responseCode = "200", description = "Cadastro encontrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = PedidoResponseDTO.class)))
    public PedidoResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de pedidos por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/aluno/{alunoId}")
    public List<PedidoResponseDTO> buscarPorAluno(@PathParam("alunoId") Long alunoId) {
        LOG.debug("Consulta de pedidos por aluno.");
        return service.buscarPorAluno(alunoId);
    }

    @GET
    @Path("/status/{status}")
    public List<PedidoResponseDTO> buscarPorStatus(@PathParam("status") String status) {
        LOG.debug("Consulta de pedidos por status.");
        return service.buscarPorStatus(status);
    }

    @POST
    @APIResponse(responseCode = "201", description = "Pedido cadastrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = PedidoResponseDTO.class)))
    public Response cadastrar(@Valid PedidoDTO dto) {
        PedidoResponseDTO resposta = service.cadastrar(dto);
        LOG.infof("Pedido administrativo cadastrado (id=%d).", resposta.id());
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PATCH
    @Path("/{id}/status")
    @Consumes({MediaType.APPLICATION_JSON, MediaType.WILDCARD})
    @Operation(summary = "Alterar o status de um pedido",
            description = "Informe o status pela query ou no corpo JSON. Uma query preenchida tem precedência.")
    @APIResponse(responseCode = "400", description = "Status ausente ou inválido.")
    @APIResponse(responseCode = "404", description = "Pedido não encontrado.")
    @APIResponse(responseCode = "200", description = "Status do pedido atualizado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = PedidoResponseDTO.class)))
    public PedidoResponseDTO atualizarStatus(
            @PathParam("id") Long id,
            @QueryParam("status") String statusQuery,
            @Valid StatusPedidoDTO dto) {
        PedidoResponseDTO resposta;
        if (statusQuery != null && !statusQuery.isBlank()) {
            resposta = service.atualizarStatus(id, statusQuery);
        } else {
            StatusPedido status = (dto != null) ? dto.status() : null;
            resposta = service.atualizarStatus(id, status);
        }
        LOG.infof("Atualização de status do pedido concluída (id=%d).", id);
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    @APIResponse(responseCode = "204", description = "Pedido excluído.")
    @APIResponse(responseCode = "404", description = "Pedido não encontrado.")
    @APIResponse(responseCode = "409", description = "Compras de cliente fazem parte do histórico e podem ser canceladas pelo status.")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.infof("Pedido administrativo excluído (id=%d).", id);
        return Response.noContent().build();
    }
}
