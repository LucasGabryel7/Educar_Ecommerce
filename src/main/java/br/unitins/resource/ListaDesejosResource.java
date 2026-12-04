package br.unitins.resource;

import java.util.List;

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
    @Inject
    ListaDesejosService listaDesejos;

    @GET
    public List<OfertaAulaResumoDTO> listar() {
        return listaDesejos.listar();
    }

    @POST
    @Path("/{idOferta}")
    public Response adicionar(@PathParam("idOferta") Long idOferta) {
        return Response.status(Response.Status.CREATED).entity(listaDesejos.adicionar(idOferta)).build();
    }

    @DELETE
    @Path("/{idOferta}")
    public Response remover(@PathParam("idOferta") Long idOferta) {
        listaDesejos.remover(idOferta);
        return Response.noContent().build();
    }
}
