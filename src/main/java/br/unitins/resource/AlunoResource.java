package br.unitins.resource;

import java.util.List;

import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import br.unitins.dto.AlunoDTO;
import br.unitins.dto.AlunoResponseDTO;
import br.unitins.service.AlunoService;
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

@Tag(name = "Alunos",
        description = "Cadastro e consultas de alunos pelo perfil ADMIN.")
@RolesAllowed("ADMIN")
@Path("/alunos")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AlunoResource {
    private static final Logger LOG = Logger.getLogger(AlunoResource.class);

    @Inject
    AlunoService service;

    @GET
    public List<AlunoResponseDTO> listarTodos() {
        LOG.debug("Listagem de alunos.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    @APIResponse(responseCode = "404", description = "Aluno não encontrado.")
    @APIResponse(responseCode = "200", description = "Cadastro encontrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = AlunoResponseDTO.class)))
    public AlunoResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de alunos por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/busca")
    public List<AlunoResponseDTO> buscarPorNome(@QueryParam("nome") String nome) {
        LOG.debug("Consulta de alunos por nome.");
        return service.buscarPorNome(nome);
    }

    @GET
    @Path("/cpf/{cpf}")
    public AlunoResponseDTO buscarPorCpf(@PathParam("cpf") String cpf) {
        LOG.debug("Consulta de alunos por CPF.");
        return service.buscarPorCpf(cpf);
    }

    @GET
    @Path("/email/{email}")
    public AlunoResponseDTO buscarPorEmail(@PathParam("email") String email) {
        LOG.debug("Consulta de alunos por e-mail.");
        return service.buscarPorEmail(email);
    }

    @GET
    @Path("/ativos")
    public List<AlunoResponseDTO> buscarPorAtivo(@QueryParam("ativo") Boolean ativo) {
        LOG.debug("Consulta de alunos por situação.");
        return service.buscarPorAtivo(ativo != null ? ativo : true);
    }

    @POST
    @APIResponse(responseCode = "201", description = "Aluno cadastrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = AlunoResponseDTO.class)))
    public Response cadastrar(@Valid AlunoDTO dto) {
        AlunoResponseDTO resposta = service.cadastrar(dto);
        LOG.info("Aluno cadastrado.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PUT
    @Path("/{id}")
    public AlunoResponseDTO atualizar(
            @PathParam("id") Long id,
            @Valid AlunoDTO dto) {
        AlunoResponseDTO resposta = service.atualizar(id, dto);
        LOG.info("Aluno atualizado.");
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    @APIResponse(responseCode = "204", description = "Aluno excluído.")
    @APIResponse(responseCode = "404", description = "Aluno não encontrado.")
    @APIResponse(responseCode = "409", description = "Um pedido vinculado impede a exclusão do aluno.")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.info("Aluno excluído.");
        return Response.noContent().build();
    }
}
