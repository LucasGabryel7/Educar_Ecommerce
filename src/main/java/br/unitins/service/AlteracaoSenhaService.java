package br.unitins.service;

import br.unitins.dto.AlterarSenhaDTO;
import br.unitins.model.Usuario;
import br.unitins.problem.RegraNegocioException;
import br.unitins.repository.RecuperacaoSenhaRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class AlteracaoSenhaService {
    @Inject
    UsuarioAutenticadoService usuarioAutenticado;

    @Inject
    SenhaService senhas;

    @Inject
    RecuperacaoSenhaRepository recuperacoes;

    @Transactional
    public void alterar(AlterarSenhaDTO dto) {
        senhas.validarNovaSenha(dto.novaSenha(), dto.confirmacaoNovaSenha());

        Usuario usuario = usuarioAutenticado.exigirClienteAtual(LockModeType.PESSIMISTIC_WRITE);
        if (!senhas.verificar(dto.senhaAtual(), usuario.getSenhaHash())) {
            throw new RegraNegocioException("A senha atual está incorreta.");
        }
        usuario.alterarSenhaHash(senhas.gerarHashDiferenteDaSenhaAtual(dto.novaSenha(), usuario.getSenhaHash()));
        recuperacoes.invalidarPendentes(usuario.getId());
    }
}
