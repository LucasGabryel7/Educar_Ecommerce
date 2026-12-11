package br.unitins.problem.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Mapeador global para outras exceções Jakarta REST (WebApplicationException).
 * Garante que status como 405 (Method Not Allowed), 415 (Unsupported Media Type), etc.
 * também sigam o padrão RFC 9457 com application/problem+json.
 */
@Provider
@Priority(Priorities.USER)
public class WebApplicationExceptionMapper extends BaseExceptionMapper
        implements ExceptionMapper<WebApplicationException> {

    @Override
    public Response toResponse(WebApplicationException exception) {
        int statusCode = exception.getResponse() != null
                ? exception.getResponse().getStatus()
                : Response.Status.INTERNAL_SERVER_ERROR.getStatusCode();

        Response.StatusType status = Response.Status.fromStatusCode(statusCode);
        if (status == null) {
            status = Response.status(statusCode).build().getStatusInfo();
        }
        String title = statusCode == 429 ? "Muitas tentativas" : status.getReasonPhrase();
        if (title.isBlank()) {
            title = "Erro HTTP";
        }

        String detail = statusCode == 400 && exception.getCause() instanceof JsonProcessingException
                ? "A requisição contém JSON inválido."
                : detalhePublico(exception, "Ocorreu um erro ao processar a requisição HTTP.");

        String typeUrn = "urn:problem-type:http-" + statusCode;

        Response resposta = buildResponse(status, typeUrn, title, detail);
        String cabecalho = switch (statusCode) {
            case 401 -> HttpHeaders.WWW_AUTHENTICATE;
            case 405 -> HttpHeaders.ALLOW;
            case 429, 503 -> HttpHeaders.RETRY_AFTER;
            default -> null;
        };
        Response original = exception.getResponse();
        if (cabecalho == null || original == null || !original.getHeaders().containsKey(cabecalho)) {
            return resposta;
        }
        Response.ResponseBuilder builder = Response.fromResponse(resposta);
        original.getHeaders().get(cabecalho).forEach(valor -> builder.header(cabecalho, valor));
        return builder.build();
    }
}
