package br.unitins.problem.mapper;

import com.fasterxml.jackson.databind.exc.MismatchedInputException;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class JsonInvalidoExceptionMapper extends BaseExceptionMapper
        implements ExceptionMapper<MismatchedInputException> {

    @Override
    public Response toResponse(MismatchedInputException exception) {
        return buildResponse(Response.Status.BAD_REQUEST, BadRequestExceptionMapper.TYPE_URI,
                BadRequestExceptionMapper.TITLE, "A requisição contém JSON inválido.");
    }
}
