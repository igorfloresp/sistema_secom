package br.gov.lagoaserena.pautas.pauta;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import br.gov.lagoaserena.pautas.config.AppProperties;
import br.gov.lagoaserena.pautas.config.DominioConfig;
import br.gov.lagoaserena.pautas.config.SecurityConfig;
import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.usuario.ConversorTokenSupabase;
import br.gov.lagoaserena.pautas.usuario.ConversorTokenSupabase.AutenticacaoUsuario;
import br.gov.lagoaserena.pautas.usuario.PerfilRepository;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(PautaController.class)
@Import({SecurityConfig.class, DominioConfig.class, ConversorTokenSupabase.class, PautaControllerSegurancaTest.Propriedades.class})
@TestPropertySource(properties = "app.supabase.url=https://exemplo.supabase.co")
class PautaControllerSegurancaTest {

    /** O fatiamento do @WebMvcTest não aplica o @ConfigurationPropertiesScan da aplicação. */
    @TestConfiguration
    @EnableConfigurationProperties(AppProperties.class)
    static class Propriedades {
    }

    @Autowired
    MockMvc mvc;

    @MockitoBean
    PautaService service;

    @MockitoBean
    PerfilRepository perfis;

    private final UUID pauta = UUID.randomUUID();

    static RequestPostProcessor como(Papel papel) {
        var u = new UsuarioAtual(UUID.randomUUID(), "Teste", "t@exemplo.com", papel, papel == Papel.SECRETARIA ? 1 : null);
        var jwt = Jwt.withTokenValue("t").header("alg", "none").subject(u.id().toString()).build();
        return authentication(new AutenticacaoUsuario(u, jwt));
    }

    @Test
    void semTokenRecebe401() throws Exception {
        mvc.perform(get("/api/pautas")).andExpect(status().isUnauthorized());
    }

    @Test
    void secretariaNaoPodeAprovar() throws Exception {
        mvc.perform(post("/api/pautas/{id}/aprovacao", pauta).with(como(Papel.SECRETARIA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jornalistaId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isForbidden());
        verify(service, never()).aprovar(any(), any(), any());
    }

    @Test
    void editorPodeAprovar() throws Exception {
        mvc.perform(post("/api/pautas/{id}/aprovacao", pauta).with(como(Papel.EDITOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jornalistaId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isOk());
        verify(service).aprovar(any(), any(), any());
    }

    @Test
    void jornalistaNaoSugerePauta() throws Exception {
        mvc.perform(post("/api/pautas").with(como(Papel.JORNALISTA))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void corpoInvalidoDevolveCamposComErro() throws Exception {
        mvc.perform(post("/api/pautas").with(como(Papel.SECRETARIA))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tipo\":\"EVENTO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.titulo").exists());
    }

    @Test
    void linkDePublicacaoPrecisaSerHttps() throws Exception {
        mvc.perform(post("/api/pautas/{id}/publicacao", pauta).with(como(Papel.JORNALISTA))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"link\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest());
    }
}
