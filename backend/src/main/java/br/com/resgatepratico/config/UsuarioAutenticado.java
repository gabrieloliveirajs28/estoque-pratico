package br.com.resgatepratico.config;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import br.com.resgatepratico.model.Usuario;

// Cópia dos dados de acesso no momento do login, separada da entidade mutável.
public class UsuarioAutenticado extends User {
    private final Long id;
    private final long versaoAcesso;

    public UsuarioAutenticado(Usuario usuario) {
        super(usuario.getEmail(), usuario.getSenhaHash(), usuario.isAtivo(), true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getPerfil().name())));
        id = usuario.getId();
        versaoAcesso = usuario.getVersaoAcesso();
    }

    public Long getId() { return id; }
    public long getVersaoAcesso() { return versaoAcesso; }
}
