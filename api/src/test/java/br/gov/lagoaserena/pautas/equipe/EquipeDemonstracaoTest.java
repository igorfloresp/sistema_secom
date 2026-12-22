package br.gov.lagoaserena.pautas.equipe;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.suporte.TesteIntegracao;
import br.gov.lagoaserena.pautas.usuario.Perfil;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Com o modo demonstração ligado, quem testa não consegue quebrar as personas da apresentação. */
@TestPropertySource(properties = {"app.demo.enabled=true", "app.demo.password=senha-da-demo"})
class EquipeDemonstracaoTest extends TesteIntegracao {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    UsuarioAtual fernando;
    UsuarioAtual marina;

    @BeforeEach
    void preparar() {
        limparBanco();
        fernando = persona("fernando.secom", "Fernando Castro", Papel.GESTOR, null);
        marina = persona("marina.saude", "Marina Lopes", Papel.SECRETARIA, 1);
        when(auth.configurado()).thenReturn(true);
        when(auth.usuariosPorEmail()).thenReturn(Map.of());
    }

    private UsuarioAtual persona(String chave, String nome, Papel papel, Integer secretaria) {
        UUID id = UUID.randomUUID();
        String email = chave + "@demo.lagoaserena.app";
        perfis.salvar(new Perfil(id, nome, email, papel, secretaria, "Cargo", null, true));
        return new UsuarioAtual(id, nome, email, papel, secretaria);
    }

    @Test
    @DisplayName("Personas não podem ser desativadas, editadas nem ter a senha trocada")
    void personasIntocadas() throws Exception {
        var como = EquipeIntegracaoTest.como(fernando);
        mvc.perform(post("/api/equipe/" + marina.id() + "/desativacao").with(como))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("demonstração")));
        mvc.perform(post("/api/equipe/" + marina.id() + "/senha-provisoria").with(como))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(put("/api/equipe/" + marina.id()).with(como).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("nome", "Outra", "papel", "SECRETARIA", "secretariaId", 1))))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/me/senha").with(EquipeIntegracaoTest.como(marina)).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("senha", "Uma-senha-nova-1"))))
                .andExpect(status().isUnprocessableEntity());
        verify(auth, never()).bloquear(any(), org.mockito.ArgumentMatchers.anyBoolean());
        verify(auth, never()).definirSenha(any(), any());

        mvc.perform(get("/api/equipe").with(como))
                .andExpect(jsonPath("$[?(@.nome == 'Marina Lopes')].protegido").value(true));
        mvc.perform(get("/api/me").with(EquipeIntegracaoTest.como(marina)))
                .andExpect(jsonPath("$.demonstracao").value(true));
    }

    @Test
    @DisplayName("Ninguém cadastra e-mail no domínio da demonstração; pessoas novas funcionam normalmente")
    void dominioReservado() throws Exception {
        var como = EquipeIntegracaoTest.como(fernando);
        mvc.perform(post("/api/equipe").with(como).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("nome", "Falsa Persona", "email", "nova@DEMO.lagoaserena.app", "papel", "GESTOR"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("reservado")));

        when(auth.criarUsuario(any(), any(), any())).thenReturn(UUID.randomUUID());
        mvc.perform(post("/api/equipe").with(como).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("nome", "Avaliadora", "email", "avaliadora@exemplo.com", "papel", "EDITOR"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.membro.protegido").value(false));
    }
}
