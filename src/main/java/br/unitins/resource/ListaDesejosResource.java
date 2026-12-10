package br.unitins.resource;

import java.util.List;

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

@Path("/usuarios/me/lista-desejos")
@RolesAllowed("CLIENTE")
@Produces(MediaType.APPLICATION_JSON)
public class ListaDesejosResource {

    private static final Logger LOG = Logger.getLogger(ListaDesejosResource.class);

    @Inject
    ListaDesejosService listaDesejos;

    @GET
    public List<OfertaAulaResumoDTO> listar() {
        LOG.debug("Consulta da lista de desejos.");
        return listaDesejos.listar();
    }

    @POST
    @Path("/{idOferta}")
    public Response adicionar(@PathParam("idOferta") Long idOferta) {
        OfertaAulaResumoDTO oferta = listaDesejos.adicionar(idOferta);
        LOG.info("Oferta adicionada à lista de desejos.");
        return Response.status(Response.Status.CREATED).entity(oferta).build();
    }

    @DELETE
    @Path("/{idOferta}")
    public Response remover(@PathParam("idOferta") Long idOferta) {
        listaDesejos.remover(idOferta);
        LOG.debug("Operação de remoção na lista de desejos concluída.");
        return Response.noContent().build();
    }
}
