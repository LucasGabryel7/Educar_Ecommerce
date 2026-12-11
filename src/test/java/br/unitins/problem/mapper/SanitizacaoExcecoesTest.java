package br.unitins.problem.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.jboss.logmanager.ExtLogRecord;
import org.junit.jupiter.api.Test;

import br.unitins.problem.FiltroLogInfraestrutura;
import br.unitins.problem.ProblemDetails;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

class SanitizacaoExcecoesTest {
    private static final String SENSIVEL = "segredo-sintetico@example.test";

    @Test
    void registraDiagnosticoSemMensagemCausaBrutaOuStackTrace() {
        Logger logger = Logger.getLogger(GeneralExceptionMapper.class.getName());
        List<LogRecord> capturados = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord registro) {
                capturados.add(registro);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        logger.addHandler(handler);
        try {
            Response resposta = new GeneralExceptionMapper().toResponse(
                    new IllegalStateException(SENSIVEL, new SQLException(SENSIVEL, "23505")));

            assertEquals(500, resposta.getStatus());
            ProblemDetails problema = (ProblemDetails) resposta.getEntity();
            assertFalse(problema.getDetail().contains(SENSIVEL));
            assertEquals(1, capturados.size());
            LogRecord registro = capturados.getFirst();
            assertNull(registro.getThrown());
            String mensagem = ((ExtLogRecord) registro).getFormattedMessage();
            assertFalse(mensagem.contains(SENSIVEL));
            assertTrue(mensagem.contains("java.lang.IllegalStateException"));
            assertTrue(mensagem.contains("java.sql.SQLException"));
            assertTrue(mensagem.contains("sqlState=23505"));
            assertTrue(mensagem.contains(problema.getInstance().toString()));
        } finally {
            logger.removeHandler(handler);
        }
    }

    @Test
    void omiteDetalhesNaoPublicosEPreservaStatusECabecalhos() {
        Response badRequest = new BadRequestExceptionMapper().toResponse(new BadRequestException(SENSIVEL));
        Response notFound = new NotFoundExceptionMapper().toResponse(new NotFoundException(SENSIVEL));
        WebApplicationExceptionMapper mapper = new WebApplicationExceptionMapper();
        Response method = mapper.toResponse(new WebApplicationException(SENSIVEL,
                Response.status(405).header("Allow", "GET").build()));
        Response tooMany = mapper.toResponse(new WebApplicationException(SENSIVEL,
                Response.status(429).header("Retry-After", "30").build()));
        for (Response resposta : List.of(badRequest, notFound, method, tooMany)) {
            assertEquals("application/problem+json", resposta.getMediaType().toString());
            ProblemDetails problema = (ProblemDetails) resposta.getEntity();
            assertEquals(resposta.getStatus(), problema.getStatus());
            assertFalse(problema.getDetail().contains(SENSIVEL));
        }
        assertEquals("GET", method.getHeaderString("Allow"));
        assertEquals("30", tooMany.getHeaderString("Retry-After"));
    }

    @Test
    void mantemCodigoDeInfraestruturaSemFormatarDadosBrutos() {
        var registro = new ExtLogRecord(org.jboss.logmanager.Level.WARN,
                "ARJUNA012125: falha %s " + SENSIVEL, ExtLogRecord.FormatStyle.PRINTF, getClass().getName());
        registro.setLoggerName("com.arjuna.ats.arjuna");
        registro.setParameters(new Object[] {SENSIVEL});
        registro.setThrown(new SQLException(SENSIVEL, "23505"));

        FiltroLogInfraestrutura filtro = new FiltroLogInfraestrutura();
        assertTrue(filtro.isLoggable(registro));
        assertTrue(filtro.isLoggable(registro));
        String mensagem = registro.getFormattedMessage();
        assertTrue(mensagem.contains("ARJUNA012125"));
        assertTrue(mensagem.contains("sqlState=23505"));
        assertFalse(mensagem.contains(SENSIVEL));
        assertNull(registro.getThrown());
        assertNull(registro.getParameters());
    }
}
