package br.unitins.resource;

import java.time.LocalDate;
import java.util.List;

import org.jboss.logging.Logger;

import br.unitins.dto.AgendamentoAulaDTO;
import br.unitins.dto.AgendamentoAulaResponseDTO;
import br.unitins.model.StatusAgendamento;
import br.unitins.service.AgendamentoAulaService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@RolesAllowed("ADMIN")
@Path("/agendamentos-aulas")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AgendamentoAulaResource {
    private static final Logger LOG = Logger.getLogger(AgendamentoAulaResource.class);

    @Inject
    AgendamentoAulaService service;

    @GET
    public List<AgendamentoAulaResponseDTO> listarTodos() {
        LOG.debug("Listagem de agendamentos.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    public AgendamentoAulaResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de agendamentos por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/aluno/{idAluno}")
    public List<AgendamentoAulaResponseDTO> buscarPorAluno(@PathParam("idAluno") Long idAluno) {
        LOG.debug("Consulta de agendamentos por aluno.");
        return service.buscarPorAluno(idAluno);
    }

    @GET
    @Path("/instrutor/{idInstrutor}")
    public List<AgendamentoAulaResponseDTO> buscarPorInstrutor(@PathParam("idInstrutor") Long idInstrutor) {
        LOG.debug("Consulta de agendamentos por instrutor.");
        return service.buscarPorInstrutor(idInstrutor);
    }

    @GET
    @Path("/veiculo/{idVeiculo}")
    public List<AgendamentoAulaResponseDTO> buscarPorVeiculo(@PathParam("idVeiculo") Long idVeiculo) {
        LOG.debug("Consulta de agendamentos por veículo.");
        return service.buscarPorVeiculo(idVeiculo);
    }

    @GET
    @Path("/data/{data}")
    public List<AgendamentoAulaResponseDTO> buscarPorData(@PathParam("data") String data) {
        LOG.debug("Consulta de agendamentos por data.");
        return service.buscarPorData(LocalDate.parse(data));
    }

    @GET
    @Path("/status/{status}")
    public List<AgendamentoAulaResponseDTO> buscarPorStatus(@PathParam("status") StatusAgendamento status) {
        LOG.debug("Consulta de agendamentos por status.");
        return service.buscarPorStatus(status);
    }

    @POST
    public Response cadastrar(@Valid AgendamentoAulaDTO dto) {
        AgendamentoAulaResponseDTO resposta = service.cadastrar(dto);
        LOG.info("Agendamento criado.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PUT
    @Path("/{id}")
    public AgendamentoAulaResponseDTO atualizar(
            @PathParam("id") Long id,
            @Valid AgendamentoAulaDTO dto) {
        AgendamentoAulaResponseDTO resposta = service.atualizar(id, dto);
        LOG.info("Agendamento atualizado.");
        return resposta;
    }

    @PATCH
    @Path("/{id}/status")
    public AgendamentoAulaResponseDTO atualizarStatus(
            @PathParam("id") Long id,
            @QueryParam("status") StatusAgendamento status) {
        AgendamentoAulaResponseDTO resposta = service.atualizarStatus(id, status);
        LOG.info("Atualização de status do agendamento concluída.");
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.info("Agendamento excluído.");
        return Response.noContent().build();
    }
}
