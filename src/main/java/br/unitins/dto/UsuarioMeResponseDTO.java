package br.unitins.dto;

import br.unitins.model.Aluno;
import br.unitins.model.Usuario;

public record UsuarioMeResponseDTO(Long id, String nome, String email, Long idAluno,
        String cpf, String telefone, boolean cadastroCompleto) {
    public static UsuarioMeResponseDTO fromEntity(Usuario usuario) {
        Aluno aluno = usuario.getAluno();
        return new UsuarioMeResponseDTO(usuario.getId(), usuario.getNome(), usuario.getEmail(),
                aluno == null ? null : aluno.getId(), aluno == null ? null : aluno.getCpf(),
                aluno == null ? null : aluno.getTelefone(), aluno != null);
    }
}
