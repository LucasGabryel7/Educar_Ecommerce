package br.unitins.problem.mapper;

import java.net.URI;
import java.util.UUID;

import br.unitins.problem.DetalheHttpPublico;
import br.unitins.problem.ProblemDetails;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.StatusType;

/**
 * Classe base abstrata para ExceptionMappers, centralizando a construção de respostas RFC 9457.
 */
public abstract class BaseExceptionMapper {

    /**
     * Identifica a ocorrência sem copiar caminhos ou parâmetros da requisição.
     */
    protected URI getRequestInstance() {
        return URI.create("urn:uuid:" + UUID.randomUUID());
    }

    protected String detalhePublico(Throwable exception, String padrao) {
        return exception instanceof DetalheHttpPublico publico ? publico.getMessage() : padrao;
    }

    /**
     * Constrói uma resposta padronizada com Content-Type application/problem+json.
     */
    protected Response buildResponse(StatusType status, String typeUrn, String title, String detail) {
        return buildResponse(status, typeUrn, title, detail, getRequestInstance());
    }

    protected Response buildResponse(StatusType status, String typeUrn, String title, String detail, URI instance) {
        ProblemDetails problem = ProblemDetails.builder()
                .type(typeUrn != null ? URI.create(typeUrn) : URI.create("about:blank"))
                .title(title)
                .status(status.getStatusCode())
                .detail(detail)
                .instance(instance)
                .build();

        return buildResponse(status, problem);
    }

    /**
     * Constrói uma resposta com a entidade ProblemDetails especificada e media type application/problem+json.
     */
    protected Response buildResponse(StatusType status, ProblemDetails problem) {
        return Response.status(status)
                .type(ProblemDetails.MEDIA_TYPE)
                .entity(problem)
                .build();
    }
}
