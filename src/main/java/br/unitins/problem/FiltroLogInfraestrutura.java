package br.unitins.problem;

import java.util.logging.Filter;
import java.util.logging.LogRecord;
import java.util.regex.Pattern;

import org.jboss.logmanager.ExtLogRecord;

import io.quarkus.logging.LoggingFilter;

@LoggingFilter(name = "infraestrutura-sanitizada")
public class FiltroLogInfraestrutura implements Filter {
    private static final Pattern CODIGO = Pattern.compile("^(?:HHH[0-9]{6}|ARJUNA[0-9]{6})(?=[: ])");
    private static final Pattern ESTADO = Pattern.compile("\\bSQLState: ([0-9A-Z]{5})(?:$|[, ])");
    private static final String FILTRADO = "educar.infraestrutura.sanitizada";

    @Override
    public boolean isLoggable(LogRecord registro) {
        String logger = registro.getLoggerName();
        String original = registro.getMessage();
        if (logger == null || !categoriaSensivel(logger)
                || registro instanceof ExtLogRecord estendido && estendido.getMdc(FILTRADO) != null) {
            return true;
        }

        // Códigos gerados pelo catálogo de mensagens e estados SQL têm formato restrito.
        String mensagem = "Evento de infraestrutura";
        if (original != null) {
            var codigo = CODIGO.matcher(original);
            if (codigo.find()) {
                mensagem += " código=" + codigo.group();
            }
            Object[] parametros = registro.getParameters();
            if ("org.hibernate.orm.jdbc.error".equals(logger)) {
                var estado = ESTADO.matcher(original);
                if (estado.find()) {
                    mensagem += ", sqlState=" + estado.group(1);
                } else if (codigo.hasMatch() && parametros != null && parametros.length == 2
                        && parametros[0] instanceof Number && parametros[1] instanceof String sqlState
                        && sqlState.matches("[0-9A-Z]{5}")) {
                    mensagem += ", sqlState=" + sqlState;
                }
            }
        }
        if (registro.getThrown() != null) {
            mensagem += ", " + DiagnosticoExcecao.descrever(registro.getThrown());
        }
        if (registro instanceof ExtLogRecord estendido) {
            estendido.setMessage(mensagem, ExtLogRecord.FormatStyle.NO_FORMAT);
            estendido.putMdc(FILTRADO, "true");
        } else {
            registro.setMessage(mensagem);
        }
        registro.setParameters(null);
        registro.setThrown(null);
        return true;
    }

    private boolean categoriaSensivel(String categoria) {
        return categoria.startsWith("org.hibernate.orm.jdbc.error")
                || categoria.startsWith("org.hibernate.orm.jdbc.warn")
                || categoria.equals("org.hibernate.tool.schema.internal.ExceptionHandlerLoggedImpl")
                || categoria.startsWith("org.postgresql")
                || categoria.startsWith("com.arjuna.");
    }
}
