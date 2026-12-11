package br.unitins.resource;

import java.util.List;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import br.unitins.dto.OfertaAulaResumoDTO;
import br.unitins.service.ListaDesejosService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Tag(name = "Lista de desejos",
        description = "Favoritos da própria conta CLIENTE, inclusive com cadastro simples.")
@Path("/usuarios/me/lista-desejos")
@RolesAllowed("CLIENTE")
@Produces(MediaType.APPLICATION_JSON)
public class ListaDesejosResource {

    private static final Logger LOG = Logger.getLogger(ListaDesejosResource.class);

    @Inject
    ListaDesejosService listaDesejos;

    @GET
    @Operation(summary = "Listar os favoritos da própria conta",
            description = "Retorna dados atuais das ofertas, a partir do favorito mais recente.")
    public List<OfertaAulaResumoDTO> listar() {
        LOG.debug("Consulta da lista de desejos.");
        return listaDesejos.listar();
    }

    @POST
    @Path("/{idOferta}")
    @Operation(summary = "Adicionar uma oferta aos favoritos")
    @APIResponse(responseCode = "201", description = "Oferta adicionada.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = OfertaAulaResumoDTO.class)))
    @APIResponse(responseCode = "404", description = "Oferta de aula não encontrada.")
    @APIResponse(responseCode = "409", description = "Oferta já adicionada à lista.")
    public Response adicionar(@PathParam("idOferta") Long idOferta) {
        OfertaAulaResumoDTO oferta = listaDesejos.adicionar(idOferta);
        LOG.info("Oferta adicionada à lista de desejos.");
        return Response.status(Response.Status.CREATED).entity(oferta).build();
    }

    @DELETE
    @Path("/{idOferta}")
    @Operation(summary = "Remover uma oferta dos favoritos")
    @APIResponse(responseCode = "204", description = "Operação concluída, inclusive quando a oferta já estava fora da lista.")
    public Response remover(@PathParam("idOferta") Long idOferta) {
        listaDesejos.remover(idOferta);
        LOG.debug("Operação de remoção na lista de desejos concluída.");
        return Response.noContent().build();
    }
}
