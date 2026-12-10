package br.unitins.problem;

import java.sql.SQLException;
import java.util.regex.Pattern;

public final class DiagnosticoExcecao {
    private static final Pattern SQL_STATE = Pattern.compile("[0-9A-Z]{5}");

    private DiagnosticoExcecao() {
    }

    public static String descrever(Throwable erro) {
        if (erro == null) {
            return "";
        }
        String descricao = "tipo=" + erro.getClass().getName() + ", origem=" + origem(erro);
        Throwable causa = erro;
        for (int nivel = 0; nivel < 12 && causa.getCause() != null; nivel++) {
            if (causa instanceof SQLException) {
                break;
            }
            causa = causa.getCause();
        }
        if (causa != erro) {
            descricao += ", causa=" + causa.getClass().getName() + ", origemCausa=" + origem(causa);
        }
        if (causa instanceof SQLException sql && sql.getSQLState() != null
                && SQL_STATE.matcher(sql.getSQLState()).matches()) {
            descricao += ", sqlState=" + sql.getSQLState();
        }
        return descricao;
    }

    private static String origem(Throwable erro) {
        StackTraceElement[] frames = erro.getStackTrace();
        if (frames.length == 0) {
            return "indisponível";
        }
        StackTraceElement primeiro = frames[0];
        return primeiro.getClassName() + "." + primeiro.getMethodName() + ":" + primeiro.getLineNumber();
    }
}
