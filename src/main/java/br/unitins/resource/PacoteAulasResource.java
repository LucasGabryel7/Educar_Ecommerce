package br.unitins.resource;

import java.math.BigDecimal;
import java.util.List;

import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import br.unitins.dto.PacoteAulasDTO;
import br.unitins.dto.PacoteAulasResponseDTO;
import br.unitins.service.PacoteAulasService;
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

@Tag(name = "Pacotes de aulas",
        description = "Gestão administrativa da composição e do preço dos pacotes. Requer ADMIN.")
@RolesAllowed("ADMIN")
@Path("/pacotes-aulas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PacoteAulasResource {
    private static final Logger LOG = Logger.getLogger(PacoteAulasResource.class);

    @Inject
    PacoteAulasService service;

    @GET
    public List<PacoteAulasResponseDTO> listarTodos() {
        LOG.debug("Listagem de pacotes de aulas.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    @APIResponse(responseCode = "404", description = "Pacote não encontrado.")
    @APIResponse(responseCode = "200", description = "Cadastro encontrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = PacoteAulasResponseDTO.class)))
    public PacoteAulasResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de pacotes de aulas por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/busca")
    public List<PacoteAulasResponseDTO> buscarPorNome(@QueryParam("nome") String nome) {
        LOG.debug("Consulta de pacotes de aulas por nome.");
        return service.buscarPorNome(nome);
    }

    @GET
    @Path("/faixa-preco")
    public List<PacoteAulasResponseDTO> buscarPorFaixaPreco(
            @QueryParam("min") BigDecimal min,
            @QueryParam("max") BigDecimal max) {
        LOG.debug("Consulta de pacotes de aulas por faixa de preço.");
        return service.buscarPorFaixaPreco(min, max);
    }

    @POST
    @APIResponse(responseCode = "201", description = "Pacote cadastrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = PacoteAulasResponseDTO.class)))
    public Response cadastrar(@Valid PacoteAulasDTO dto) {
        PacoteAulasResponseDTO resposta = service.cadastrar(dto);
        LOG.info("Pacote de aulas cadastrado.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PUT
    @Path("/{id}")
    public PacoteAulasResponseDTO atualizar(@PathParam("id") Long id, @Valid PacoteAulasDTO dto) {
        PacoteAulasResponseDTO resposta = service.atualizar(id, dto);
        LOG.info("Pacote de aulas atualizado.");
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    @APIResponse(responseCode = "204", description = "Pacote excluído.")
    @APIResponse(responseCode = "404", description = "Pacote não encontrado.")
    @APIResponse(responseCode = "409", description = "Uma referência à oferta impede sua exclusão.")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.info("Pacote de aulas excluído.");
        return Response.noContent().build();
    }
}
