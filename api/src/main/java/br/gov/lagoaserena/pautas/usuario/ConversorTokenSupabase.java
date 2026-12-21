package br.gov.lagoaserena.pautas.usuario;

import java.util.List;
import java.util.UUID;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Transforma o JWT do Supabase no usuário da aplicação. O papel vem da tabela
 * perfis (e não de um claim editável pelo usuário), então só a Secom concede acesso.
 */
@Component
public class ConversorTokenSupabase implements Converter<Jwt, AbstractAuthenticationToken> {

    private final PerfilRepository perfis;

    public ConversorTokenSupabase(PerfilRepository perfis) {
        this.perfis = perfis;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UUID id;
        try {
            id = UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new DisabledException("Token sem usuário válido");
        }
        UsuarioAtual usuario = perfis.buscarAtivo(id)
                .map(Perfil::comoUsuario)
                .orElseThrow(() -> new DisabledException("Usuário sem perfil ativo no sistema de pautas"));
        return new AutenticacaoUsuario(usuario, jwt);
    }

    public static final class AutenticacaoUsuario extends AbstractAuthenticationToken {

        private final UsuarioAtual usuario;
        private final Jwt jwt;

        public AutenticacaoUsuario(UsuarioAtual usuario, Jwt jwt) {
            super(List.of(new SimpleGrantedAuthority("ROLE_" + usuario.papel().name())));
            this.usuario = usuario;
            this.jwt = jwt;
            setAuthenticated(true);
        }

        @Override
        public Object getCredentials() {
            return jwt;
        }

        @Override
        public UsuarioAtual getPrincipal() {
            return usuario;
        }

        @Override
        public String getName() {
            return usuario.id().toString();
        }
    }
}
