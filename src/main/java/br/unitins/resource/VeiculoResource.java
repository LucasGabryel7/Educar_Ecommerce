package br.unitins.resource;

import java.util.List;

import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import br.unitins.dto.VeiculoDTO;
import br.unitins.dto.VeiculoResponseDTO;
import br.unitins.service.VeiculoService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Tag(name = "Veículos",
        description = "Cadastro e consultas de veículos de autoescola pelo perfil ADMIN.")
@RolesAllowed("ADMIN")
@Path("/veiculos")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class VeiculoResource {
    private static final Logger LOG = Logger.getLogger(VeiculoResource.class);

    @Inject
    VeiculoService service;

    @GET
    public List<VeiculoResponseDTO> listarTodos() {
        LOG.debug("Listagem de veículos.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    @APIResponse(responseCode = "404", description = "Veículo não encontrado.")
    @APIResponse(responseCode = "200", description = "Cadastro encontrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = VeiculoResponseDTO.class)))
    public VeiculoResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de veículos por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/placa/{placa}")
    public VeiculoResponseDTO buscarPorPlaca(@PathParam("placa") String placa) {
        LOG.debug("Consulta de veículos por placa.");
        return service.buscarPorPlaca(placa);
    }

    @GET
    @Path("/categoria/{idCategoria}")
    public List<VeiculoResponseDTO> buscarPorCategoria(@PathParam("idCategoria") Long idCategoria) {
        LOG.debug("Consulta de veículos por categoria.");
        return service.buscarPorCategoria(idCategoria);
    }

    @GET
    @Path("/autoescola/{idAutoescola}")
    public List<VeiculoResponseDTO> buscarPorAutoescola(@PathParam("idAutoescola") Long idAutoescola) {
        LOG.debug("Consulta de veículos por autoescola.");
        return service.buscarPorAutoescola(idAutoescola);
    }

    @GET
    @Path("/ativos")
    public List<VeiculoResponseDTO> buscarPorAtivo(@QueryParam("ativo") Boolean ativo) {
        LOG.debug("Consulta de veículos por situação.");
        return service.buscarPorAtivo(ativo != null ? ativo : true);
    }

    @POST
    @APIResponse(responseCode = "201", description = "Veículo cadastrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = VeiculoResponseDTO.class)))
    public Response cadastrar(@Valid VeiculoDTO dto) {
        VeiculoResponseDTO resposta = service.cadastrar(dto);
        LOG.info("Veículo cadastrado.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PUT
    @Path("/{id}")
    public VeiculoResponseDTO atualizar(
            @PathParam("id") Long id,
            @Valid VeiculoDTO dto) {
        VeiculoResponseDTO resposta = service.atualizar(id, dto);
        LOG.info("Veículo atualizado.");
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    @APIResponse(responseCode = "204", description = "Veículo excluído.")
    @APIResponse(responseCode = "404", description = "Veículo não encontrado.")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.info("Veículo excluído.");
        return Response.noContent().build();
    }
}
