package br.unitins.service;

import org.eclipse.microprofile.config.Config;

import br.unitins.dto.LoginDTO;
import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.repository.UsuarioRepository;
import io.quarkus.runtime.LaunchMode;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.validation.Validator;

@ApplicationScoped
public class UsuarioInicialService {
    @Inject
    Config config;

    @Inject
    Validator validator;

    @Inject
    UsuarioRepository usuarios;

    @Inject
    SenhaService senhas;

    @Transactional
    void inicializar(@Observes StartupEvent evento) {
        if (LaunchMode.current() == LaunchMode.TEST) {
            return;
        }
        String admin = "educar.bootstrap.admin";
        if (habilitado(admin)) {
            criarPrimeiroAdmin(valor(admin, "email"), valor(admin, "password"));
        }
        if (LaunchMode.current() == LaunchMode.DEVELOPMENT) {
            String demo = "educar.bootstrap.demo";
            if (habilitado(demo)) {
                criarContaSeAusente("Usuário de demonstração", valor(demo, "email"),
                        valor(demo, "password"), PerfilUsuario.CLIENTE);
            }
        }
    }

    @Transactional
    void criarPrimeiroAdmin(String email, String senha) {
        usuarios.bloquearCriacaoInicial();
        if (usuarios.count("perfil", PerfilUsuario.ADMIN) == 0) {
            criarContaSeAusente("Administrador", email, senha, PerfilUsuario.ADMIN);
        }
    }

    private boolean habilitado(String prefixo) {
        return config.getOptionalValue(prefixo + ".enabled", Boolean.class).orElse(false);
    }

    private String valor(String prefixo, String campo) {
        return config.getOptionalValue(prefixo + "." + campo, String.class).orElse("");
    }

    private void criarContaSeAusente(String nome, String email, String senha, PerfilUsuario perfil) {
        if (!validator.validate(new LoginDTO(email, senha)).isEmpty() || !senhas.entradaValida(senha)) {
            throw new IllegalStateException("Credenciais de inicialização ausentes ou inválidas.");
        }
        if (usuarios.buscarPorEmail(email).isEmpty()) {
            usuarios.persist(new Usuario(nome, email, senhas.gerarHash(senha), perfil, true, null));
        }
    }
}
