package br.unitins.resource;

import java.util.List;

import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import br.unitins.dto.CategoriaHabilitacaoDTO;
import br.unitins.dto.CategoriaHabilitacaoResponseDTO;
import br.unitins.service.CategoriaHabilitacaoService;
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
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Tag(name = "Categorias de habilitação",
        description = "Cadastros de categorias usados nas aulas práticas e nos recursos dos agendamentos. Requer ADMIN.")
@RolesAllowed("ADMIN")
@Path("/categorias-habilitacao")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class CategoriaHabilitacaoResource {
    private static final Logger LOG = Logger.getLogger(CategoriaHabilitacaoResource.class);

    @Inject
    CategoriaHabilitacaoService service;

    @GET
    public List<CategoriaHabilitacaoResponseDTO> listarTodos() {
        LOG.debug("Listagem de categorias de habilitação.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    @APIResponse(responseCode = "404", description = "Categoria não encontrada.")
    @APIResponse(responseCode = "200", description = "Cadastro encontrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = CategoriaHabilitacaoResponseDTO.class)))
    public CategoriaHabilitacaoResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de categorias de habilitação por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/busca")
    public List<CategoriaHabilitacaoResponseDTO> buscarPorNome(@QueryParam("nome") String nome) {
        LOG.debug("Consulta de categorias de habilitação por nome.");
        return service.buscarPorNome(nome);
    }

    @POST
    @APIResponse(responseCode = "201", description = "Categoria cadastrada.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = CategoriaHabilitacaoResponseDTO.class)))
    public Response cadastrar(@Valid CategoriaHabilitacaoDTO dto) {
        CategoriaHabilitacaoResponseDTO resposta = service.cadastrar(dto);
        LOG.info("Categoria de habilitação cadastrada.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PUT
    @Path("/{id}")
    public CategoriaHabilitacaoResponseDTO atualizar(
            @PathParam("id") Long id,
            @Valid CategoriaHabilitacaoDTO dto) {
        CategoriaHabilitacaoResponseDTO resposta = service.atualizar(id, dto);
        LOG.info("Categoria de habilitação atualizada.");
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    @APIResponse(responseCode = "204", description = "Categoria excluída.")
    @APIResponse(responseCode = "404", description = "Categoria não encontrada.")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.info("Categoria de habilitação excluída.");
        return Response.noContent().build();
    }
}
