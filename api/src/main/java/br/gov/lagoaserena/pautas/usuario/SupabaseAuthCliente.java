package br.gov.lagoaserena.pautas.usuario;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.gov.lagoaserena.pautas.config.AppProperties;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

/** Chamadas à API administrativa do Supabase Auth: cadastro da equipe, senhas e modo demonstração. */
@Component
public class SupabaseAuthCliente {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Usuario(UUID id, String email) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ListaUsuarios(List<Usuario> users) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Sessao(@JsonProperty("access_token") String accessToken,
                         @JsonProperty("refresh_token") String refreshToken,
                         @JsonProperty("expires_in") long expiresIn) {
    }

    private final RestClient http;
    private final AppProperties.Supabase config;

    public SupabaseAuthCliente(AppProperties props) {
        this.config = props.supabase();
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(5));
        fabrica.setReadTimeout(Duration.ofSeconds(15));
        this.http = RestClient.builder()
                .baseUrl(StringUtils.hasText(config.url()) ? config.url() + "/auth/v1" : "http://localhost")
                .requestFactory(fabrica)
                .build();
    }

    public boolean configurado() {
        return StringUtils.hasText(config.url()) && StringUtils.hasText(config.serviceRoleKey());
    }

    /** Todos os usuários do Auth, por e-mail (o volume do sistema cabe em poucas páginas). */
    public Map<String, UUID> usuariosPorEmail() {
        Map<String, UUID> mapa = new HashMap<>();
        for (int pagina = 1; pagina <= 10; pagina++) {
            ListaUsuarios lista = http.get()
                    .uri("/admin/users?page={p}&per_page=200", pagina)
                    .headers(h -> admin(h))
                    .retrieve()
                    .body(ListaUsuarios.class);
            if (lista == null || lista.users() == null || lista.users().isEmpty()) {
                break;
            }
            lista.users().forEach(u -> mapa.put(u.email().toLowerCase(), u.id()));
            if (lista.users().size() < 200) {
                break;
            }
        }
        return mapa;
    }

    public UUID criarUsuario(String email, String senha, String nome) {
        Usuario criado = http.post()
                .uri("/admin/users")
                .headers(h -> admin(h))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", senha, "email_confirm", true,
                        "user_metadata", Map.of("nome", nome)))
                .retrieve()
                .body(Usuario.class);
        return criado.id();
    }

    public void definirSenha(UUID id, String senha) {
        http.put()
                .uri("/admin/users/{id}", id)
                .headers(h -> admin(h))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("password", senha))
                .retrieve()
                .toBodilessEntity();
    }

    /**
     * Bloqueia (ou libera) o login no próprio Supabase. Hoje só liberamos: a desativação troca
     * a senha por uma aleatória, porque o Supabase confere o bloqueio antes da senha e revelaria,
     * a quem soubesse só o e-mail, que a conta existe.
     */
    public void bloquear(UUID id, boolean bloqueado) {
        http.put()
                .uri("/admin/users/{id}", id)
                .headers(h -> admin(h))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ban_duration", bloqueado ? "876000h" : "none"))
                .retrieve()
                .toBodilessEntity();
    }

    public Sessao entrar(String email, String senha) {
        String chave = StringUtils.hasText(config.anonKey()) ? config.anonKey() : config.serviceRoleKey();
        return http.post()
                .uri("/token?grant_type=password")
                .header("apikey", chave)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "password", senha))
                .retrieve()
                .body(Sessao.class);
    }

    /**
     * Aceita os dois formatos de chave do Supabase: a "service_role" antiga é um JWT e vai também
     * no Bearer; a nova "sb_secret_..." não é JWT e só pode ir no cabeçalho apikey (o gateway a
     * troca por um token de serviço).
     */
    private void admin(org.springframework.http.HttpHeaders h) {
        String chave = config.serviceRoleKey();
        h.set("apikey", chave);
        if (chave != null && chave.startsWith("eyJ")) {
            h.setBearerAuth(chave);
        }
    }
}
