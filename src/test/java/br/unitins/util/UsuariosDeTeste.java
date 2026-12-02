package br.unitins.util;

import java.util.UUID;

import br.unitins.model.Aluno;
import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.repository.UsuarioRepository;
import br.unitins.service.SenhaService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class UsuariosDeTeste {
    public static final String SENHA = " senha fictícia para teste ";

    @Inject
    UsuarioRepository usuarios;

    @Inject
    EntityManager entityManager;

    @Inject
    SenhaService senhas;

    @Transactional
    public Usuario criar(PerfilUsuario perfil, boolean ativo, boolean vincularAluno) {
        confirmarBanco();
        Aluno aluno = null;
        if (vincularAluno) {
            aluno = new Aluno();
            aluno.setNome("Aluno da autenticação");
            aluno.setCpf("80952965087");
            aluno.setEmail("aluno.jwt@example.test");
            aluno.setTelefone("0000-0000");
            entityManager.persist(aluno);
        }
        Usuario usuario = new Usuario("Conta de teste", UUID.randomUUID() + "@example.test",
                senhas.gerarHash(SENHA), perfil, ativo, aluno);
        usuarios.persist(usuario);
        return usuario;
    }

    @Transactional
    public void desativar(Long id) {
        confirmarBanco();
        usuarios.update("ativo = false where id = ?1", id);
    }

    @Transactional
    public void mudarPerfil(Long id, PerfilUsuario perfil) {
        confirmarBanco();
        usuarios.update("perfil = ?1 where id = ?2", perfil, id);
    }

    @Transactional
    public void excluir(Long id) {
        confirmarBanco();
        usuarios.findByIdOptional(id).ifPresent(usuario -> {
            Aluno aluno = usuario.getAluno();
            usuarios.delete(usuario);
            usuarios.flush();
            if (aluno != null) {
                entityManager.remove(aluno);
            }
        });
    }

    private void confirmarBanco() {
        Object banco = entityManager.createNativeQuery("select current_database()").getSingleResult();
        if (!"autoescola_test".equals(banco)) {
            throw new IllegalStateException("A preparação requer o banco autoescola_test.");
        }
    }
}
