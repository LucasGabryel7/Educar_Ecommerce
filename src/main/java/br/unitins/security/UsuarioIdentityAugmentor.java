package br.unitins.security;

import org.eclipse.microprofile.jwt.JsonWebToken;

import br.unitins.service.UsuarioAutenticadoService;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class UsuarioIdentityAugmentor implements SecurityIdentityAugmentor {
    @Inject
    UsuarioAutenticadoService usuarios;

    @Override
    public Uni<SecurityIdentity> augment(SecurityIdentity identidade, AuthenticationRequestContext context) {
        if (!identidade.isAnonymous() && identidade.getPrincipal() instanceof JsonWebToken jwt) {
            return context.runBlocking(() -> validar(identidade, jwt));
        }
        return Uni.createFrom().item(identidade);
    }

    @ActivateRequestContext
    @Transactional
    SecurityIdentity validar(SecurityIdentity identidade, JsonWebToken jwt) {
        usuarios.exigirContaAtiva(jwt);
        return identidade;
    }
}
