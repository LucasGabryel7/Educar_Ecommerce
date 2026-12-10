package br.unitins.service;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import br.unitins.problem.DetalheHttpPublico;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;

@ApplicationScoped
public class LimitadorLogin {
    private static final long INTERVALO_LIMPEZA = TimeUnit.MINUTES.toNanos(1);

    private final int maxFalhas;
    private final int maxOrigens;
    private final long janela;
    private final long bloqueio;
    private final LongSupplier relogio;
    private final Map<String, Tentativas> origens = new HashMap<>();
    private long ultimaLimpeza;

    @Inject
    public LimitadorLogin(@ConfigProperty(name = "educar.login.max-falhas") int maxFalhas,
            @ConfigProperty(name = "educar.login.max-origens") int maxOrigens,
            @ConfigProperty(name = "educar.login.janela") Duration janela,
            @ConfigProperty(name = "educar.login.bloqueio") Duration bloqueio) {
        this(maxFalhas, maxOrigens, janela, bloqueio, System::nanoTime);
    }

    LimitadorLogin(int maxFalhas, int maxOrigens, Duration janela, Duration bloqueio, LongSupplier relogio) {
        if (maxFalhas <= 0 || maxOrigens <= 0 || janela.isZero() || janela.isNegative()
                || bloqueio.isZero() || bloqueio.isNegative()) {
            throw new IllegalArgumentException("Os parâmetros do limitador de login devem ser positivos.");
        }
        this.maxFalhas = maxFalhas;
        this.maxOrigens = maxOrigens;
        this.janela = janela.toNanos();
        this.bloqueio = bloqueio.toNanos();
        this.relogio = relogio;
        this.ultimaLimpeza = relogio.getAsLong();
    }

    public <T> T executar(String origem, Supplier<T> autenticar) {
        Tentativas tentativas = reservar(origem);
        boolean recusada = false;
        try {
            return autenticar.get();
        } catch (NotAuthorizedException exception) {
            recusada = true;
            throw exception;
        } finally {
            concluir(origem, tentativas, recusada);
        }
    }

    private synchronized Tentativas reservar(String origem) {
        long agora = relogio.getAsLong();
        if (agora - ultimaLimpeza >= INTERVALO_LIMPEZA) {
            origens.values().removeIf(t -> t.emAndamento == 0 && expirou(t, agora));
            ultimaLimpeza = agora;
        }
        Tentativas tentativas = origens.get(origem);
        if (tentativas == null) {
            if (origens.size() >= maxOrigens) {
                throw new MuitasTentativas(INTERVALO_LIMPEZA - (agora - ultimaLimpeza));
            }
            tentativas = new Tentativas();
            origens.put(origem, tentativas);
        }
        expirarFalhas(tentativas, agora);
        if (tentativas.falhas >= maxFalhas) {
            throw new MuitasTentativas(tentativas.prazo - agora);
        }
        if (tentativas.emAndamento >= maxFalhas - tentativas.falhas) {
            throw new MuitasTentativas(TimeUnit.SECONDS.toNanos(1));
        }
        tentativas.emAndamento++;
        return tentativas;
    }

    private synchronized void concluir(String origem, Tentativas tentativas, boolean recusada) {
        long agora = relogio.getAsLong();
        tentativas.emAndamento--;
        expirarFalhas(tentativas, agora);
        if (recusada) {
            tentativas.falhas++;
            if (tentativas.falhas == 1) {
                tentativas.prazo = agora + janela;
            }
            if (tentativas.falhas == maxFalhas) {
                tentativas.prazo = agora + bloqueio;
            }
        }
        if (tentativas.emAndamento == 0 && tentativas.falhas == 0) {
            origens.remove(origem);
        }
    }

    private static void expirarFalhas(Tentativas tentativas, long agora) {
        if (expirou(tentativas, agora)) {
            tentativas.falhas = 0;
        }
    }

    private static boolean expirou(Tentativas tentativas, long agora) {
        return tentativas.falhas != 0 && agora - tentativas.prazo >= 0;
    }

    private static final class Tentativas {
        int falhas;
        int emAndamento;
        long prazo;
    }

    private static final class MuitasTentativas extends WebApplicationException implements DetalheHttpPublico {
        private MuitasTentativas(long nanos) {
            super("Muitas tentativas de autenticação. Aguarde e tente novamente.",
                    Response.status(429).header(HttpHeaders.RETRY_AFTER,
                            1 + TimeUnit.NANOSECONDS.toSeconds(nanos - 1)).build());
        }
    }
}
