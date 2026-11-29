package br.com.resgatepratico.dto;

import br.com.resgatepratico.model.Perfil;
import br.com.resgatepratico.model.Usuario;

public record UsuarioResumo(Long id, String nome, String email, Perfil perfil, boolean ativo) {

    public static UsuarioResumo de(Usuario usuario) {
        return new UsuarioResumo(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getPerfil(),
                usuario.isAtivo()
        );
    }
}

