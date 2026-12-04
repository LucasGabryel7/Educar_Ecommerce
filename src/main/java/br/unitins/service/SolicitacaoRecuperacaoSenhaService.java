package br.unitins.service;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.jboss.logging.Logger;

import br.unitins.service.RecuperacaoSenhaService.Emissao;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.Mailer;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class SolicitacaoRecuperacaoSenhaService {
    private static final Logger LOG = Logger.getLogger(SolicitacaoRecuperacaoSenhaService.class);
    private static final String ASSUNTO = "Recuperação de senha do Educar";

    private final ThreadPoolExecutor fila = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(64), Thread.ofPlatform().daemon().name("educar-recuperacao-senha").factory());

    @Inject
    RecuperacaoSenhaService recuperacao;
    @Inject
    Mailer mailer;

    public void solicitar(String email) {
        try {
            fila.execute(() -> processar(email));
        } catch (RejectedExecutionException e) {
            // Mantenha a mesma resposta pública quando a capacidade de processamento for atingida.
        }
    }

    private void processar(String email) {
        try {
            recuperacao.emitir(email).filter(recuperacao::podeEnviar).ifPresent(this::entregar);
        } catch (RuntimeException e) {
            LOG.warn("Falha ao processar uma solicitação de recuperação de senha.");
        }
    }

    private void entregar(Emissao emissao) {
        try {
            enviar(emissao.email(), emissao.token());
        } catch (RuntimeException e) {
            LOG.warn("Falha ao enviar uma instrução de recuperação de senha.");
            recuperacao.cancelarEnvio(emissao);
        }
    }

    protected void enviar(String email, String token) {
        mailer.send(Mail.withText(email, ASSUNTO, """
                Use o código abaixo para redefinir sua senha no Educar:

                %s

                Se você não solicitou a recuperação, ignore esta mensagem.
                """.formatted(token)));
    }

    @PreDestroy
    void encerrar() {
        fila.shutdownNow();
    }
}
