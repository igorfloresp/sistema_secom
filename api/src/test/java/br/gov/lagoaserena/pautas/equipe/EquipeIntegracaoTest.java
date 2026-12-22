package br.gov.lagoaserena.pautas.equipe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;
import br.gov.lagoaserena.pautas.pauta.PautaService;
import br.gov.lagoaserena.pautas.pauta.dto.Requests;
import br.gov.lagoaserena.pautas.suporte.TesteIntegracao;
import br.gov.lagoaserena.pautas.usuario.ConversorTokenSupabase;
import br.gov.lagoaserena.pautas.usuario.ConversorTokenSupabase.AutenticacaoUsuario;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Tela Equipe: quem pode cadastrar quem, senha provisória e acesso cortado na hora. */
class EquipeIntegracaoTest extends TesteIntegracao {

    private static final String PADRAO_SENHA = "^[A-Za-z0-9]{4}-[A-Za-z0-9]{4}-[A-Za-z0-9]{4}$";

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Autowired
    PautaService pautas;

    @Autowired
    ConversorTokenSupabase conversor;

    UsuarioAtual gestor;
    UsuarioAtual editor;
    UsuarioAtual jornalista;
    UsuarioAtual assessora;

    static Jwt jwtDe(UUID id) {
        return Jwt.withTokenValue("t").header("alg", "none").subject(id.toString()).build();
    }

    static RequestPostProcessor como(UsuarioAtual u) {
        return authentication(new AutenticacaoUsuario(u, jwtDe(u.id())));
    }

    @BeforeEach
    void preparar() {
        limparBanco();
        gestor = usuario("Fernando", Papel.GESTOR, null);
        editor = usuario("Ricardo", Papel.EDITOR, null);
        jornalista = usuario("Paula", Papel.JORNALISTA, null);
        assessora = usuario("Marina", Papel.SECRETARIA, 1);
        when(auth.configurado()).thenReturn(true);
        when(auth.usuariosPorEmail()).thenReturn(Map.of());
        when(auth.criarUsuario(anyString(), anyString(), anyString())).thenAnswer(i -> UUID.randomUUID());
    }

    private String corpo(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    private JsonNode cadastrar(UsuarioAtual quem, Map<String, Object> dados) throws Exception {
        String resposta = mvc.perform(post("/api/equipe").with(como(quem))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo(dados)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(resposta);
    }

    private UsuarioAtual comoUsuario(JsonNode membro) {
        return new UsuarioAtual(UUID.fromString(membro.get("id").asText()), membro.get("nome").asText(),
                membro.get("email").asText(), Papel.valueOf(membro.get("papel").asText()),
                membro.get("secretaria").isNull() ? null : membro.get("secretaria").get("id").asInt());
    }

    @Test
    @DisplayName("Gestor cadastra uma assessora; ela entra com a senha provisória e cria a própria")
    void cadastroCompleto() throws Exception {
        JsonNode r = cadastrar(gestor, Map.of("nome", " Joana Prado ", "email", "Joana.Prado@LagoaSerena.gov.br",
                "papel", "SECRETARIA", "secretariaId", 2, "cargo", "Assessora de comunicação", "telefone", "11987654321"));

        String senha = r.get("senhaProvisoria").asText();
        assertThat(senha).matches(PADRAO_SENHA);
        JsonNode m = r.get("membro");
        assertThat(m.get("nome").asText()).isEqualTo("Joana Prado");
        assertThat(m.get("email").asText()).isEqualTo("joana.prado@lagoaserena.gov.br");
        assertThat(m.get("secretaria").get("sigla").asText()).isEqualTo("SME");
        assertThat(m.get("telefone").asText()).isEqualTo("(11) 98765-4321");
        assertThat(m.get("senhaProvisoria").asBoolean()).isTrue();
        assertThat(m.get("ativo").asBoolean()).isTrue();
        verify(auth).criarUsuario("joana.prado@lagoaserena.gov.br", senha, "Joana Prado");

        UsuarioAtual joana = comoUsuario(m);
        mvc.perform(get("/api/me").with(como(joana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.senhaProvisoria").value(true))
                .andExpect(jsonPath("$.demonstracao").value(false));

        mvc.perform(post("/api/me/senha").with(como(joana)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("senha", "curta"))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/me/senha").with(como(joana)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("senha", "aaaaaaaaaa"))))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/me/senha").with(como(joana)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("senha", "Lagoa-Serena-2026"))))
                .andExpect(status().isNoContent());
        verify(auth).definirSenha(joana.id(), "Lagoa-Serena-2026");
        mvc.perform(get("/api/me").with(como(joana)))
                .andExpect(jsonPath("$.senhaProvisoria").value(false));
    }

    @Test
    @DisplayName("Quem já tinha login no Supabase é reaproveitado, sem criar outro")
    void reaproveitaLoginExistente() throws Exception {
        UUID existente = UUID.randomUUID();
        when(auth.usuariosPorEmail()).thenReturn(Map.of("bruno@lagoaserena.gov.br", existente));

        JsonNode r = cadastrar(gestor, Map.of("nome", "Bruno Lima", "email", "bruno@lagoaserena.gov.br", "papel", "JORNALISTA"));

        assertThat(r.get("membro").get("id").asText()).isEqualTo(existente.toString());
        verify(auth, never()).criarUsuario(any(), any(), any());
        verify(auth).definirSenha(existente, r.get("senhaProvisoria").asText());
        verify(auth).bloquear(existente, false);
    }

    @Test
    @DisplayName("Editor cadastra assessorias e jornalistas, mas não editores nem gestores")
    void editorTemLimite() throws Exception {
        cadastrar(editor, Map.of("nome", "Bruno Lima", "email", "bruno@lagoaserena.gov.br", "papel", "JORNALISTA"));

        for (String papel : new String[] {"EDITOR", "GESTOR"}) {
            mvc.perform(post("/api/equipe").with(como(editor)).contentType(MediaType.APPLICATION_JSON)
                            .content(corpo(Map.of("nome", "Alguém Novo", "email", "novo-" + papel + "@x.gov.br", "papel", papel))))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.detail").value(containsString("Peça a um gestor")));
        }
        // Nem promover uma assessora, nem desativar o gestor
        mvc.perform(put("/api/equipe/" + assessora.id()).with(como(editor)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("nome", "Marina", "papel", "GESTOR"))))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/equipe/" + gestor.id() + "/desativacao").with(como(editor)))
                .andExpect(status().isUnprocessableEntity());

        // Na listagem, o editor vê o gestor, mas sem poder mexer nele
        mvc.perform(get("/api/equipe").with(como(editor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'Fernando')].gerenciavel").value(false))
                .andExpect(jsonPath("$[?(@.nome == 'Paula')].gerenciavel").value(true));
    }

    @Test
    @DisplayName("Secretaria e jornalista não chegam à tela Equipe")
    void foraDaSecomNaoAcessa() throws Exception {
        for (UsuarioAtual u : new UsuarioAtual[] {assessora, jornalista}) {
            mvc.perform(get("/api/equipe").with(como(u))).andExpect(status().isForbidden());
            mvc.perform(post("/api/equipe").with(como(u)).contentType(MediaType.APPLICATION_JSON)
                            .content(corpo(Map.of("nome", "Intrusa", "email", "intrusa@x.gov.br", "papel", "GESTOR"))))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/equipe/" + gestor.id() + "/desativacao").with(como(u)))
                    .andExpect(status().isForbidden());
        }
        verify(auth, never()).criarUsuario(any(), any(), any());
    }

    @Test
    @DisplayName("Validações: secretaria obrigatória, e-mail único (sem diferenciar maiúsculas), telefone")
    void validacoes() throws Exception {
        mvc.perform(post("/api/equipe").with(como(gestor)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("nome", "Sem Secretaria", "email", "sem@x.gov.br", "papel", "SECRETARIA"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("secretaria")));
        mvc.perform(post("/api/equipe").with(como(gestor)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("nome", "E-mail Ruim", "email", "nao-e-email", "papel", "JORNALISTA"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.email").value("E-mail inválido"));
        mvc.perform(post("/api/equipe").with(como(gestor)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("nome", "Paula Repetida", "email", jornalista.email().toUpperCase(), "papel", "JORNALISTA"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("Já existe")));
        mvc.perform(post("/api/equipe").with(como(gestor)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("nome", "Telefone Ruim", "email", "tel@x.gov.br", "papel", "JORNALISTA", "telefone", "123"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("Telefone")));
        verify(auth, never()).criarUsuario(any(), any(), any());
    }

    @Test
    @DisplayName("Desativar corta o acesso na hora, descarta a senha e mantém o histórico; reativar gera senha provisória")
    void desativarEReativar() throws Exception {
        UsuarioAtual secretariaObras = usuario("Carlos", Papel.SECRETARIA, 3);
        relogio.em("2026-03-02T09:00");
        UUID pauta = pautas.criar(pedido(TipoPauta.EVENTO, "Entrega do viaduto", LocalDate.of(2026, 3, 20)), secretariaObras);
        pautas.aprovar(pauta, new Requests.Aprovacao(jornalista.id(), null), editor);

        mvc.perform(get("/api/equipe").with(como(editor)))
                .andExpect(jsonPath("$[?(@.nome == 'Paula')].pautasEmProducao").value(1));

        assertThat(perfis.buscarAtivo(jornalista.id())).isPresent(); // fica no cache
        mvc.perform(post("/api/equipe/" + jornalista.id() + "/desativacao").with(como(editor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.desativadoEm").isNotEmpty());

        // A senha vira uma aleatória que ninguém conhece; sem "ban", que revelaria a conta no login
        var descartada = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(auth).definirSenha(eq(jornalista.id()), descartada.capture());
        assertThat(descartada.getValue()).hasSizeGreaterThanOrEqualTo(40).doesNotMatch(PADRAO_SENHA);
        verify(auth, never()).bloquear(any(), org.mockito.ArgumentMatchers.eq(true));
        assertThat(perfis.buscarAtivo(jornalista.id())).isEmpty();
        assertThatThrownBy(() -> conversor.convert(jwtDe(jornalista.id()))).isInstanceOf(DisabledException.class);
        mvc.perform(get("/api/jornalistas").with(como(editor)))
                .andExpect(jsonPath("$[*].nome", not(hasItem("Paula"))));
        // O histórico continua: a pauta segue com ela, e ela segue na lista (desativada)
        assertThat(jdbc.sql("SELECT jornalista_id FROM pautas WHERE id = ?").param(pauta).query(UUID.class).single())
                .isEqualTo(jornalista.id());

        mvc.perform(post("/api/equipe/" + jornalista.id() + "/senha-provisoria").with(como(editor)))
                .andExpect(status().isUnprocessableEntity());

        // Reativar devolve o acesso com uma senha provisória nova, como no cadastro
        String resposta = mvc.perform(post("/api/equipe/" + jornalista.id() + "/reativacao").with(como(editor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.membro.ativo").value(true))
                .andExpect(jsonPath("$.membro.senhaProvisoria").value(true))
                .andExpect(jsonPath("$.senhaProvisoria").value(matchesPattern(PADRAO_SENHA)))
                .andReturn().getResponse().getContentAsString();
        verify(auth).definirSenha(jornalista.id(), json.readTree(resposta).get("senhaProvisoria").asText());
        verify(auth).bloquear(jornalista.id(), false); // limpa bloqueio de versões antigas
        assertThat(conversor.convert(jwtDe(jornalista.id()))).isNotNull();

        mvc.perform(post("/api/equipe/" + jornalista.id() + "/reativacao").with(como(editor)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Esta pessoa já está ativa."));
    }

    @Test
    @DisplayName("Ninguém se desativa nem muda o próprio papel; mudar o próprio nome pode")
    void naoMexeEmSiMesmo() throws Exception {
        mvc.perform(post("/api/equipe/" + gestor.id() + "/desativacao").with(como(gestor)))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/equipe/" + gestor.id() + "/senha-provisoria").with(como(gestor)))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(put("/api/equipe/" + gestor.id()).with(como(gestor)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("nome", "Fernando", "papel", "EDITOR"))))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(put("/api/equipe/" + gestor.id()).with(como(gestor)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("nome", "Fernando Castro", "papel", "GESTOR", "cargo", "Secretário de Comunicação"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Fernando Castro"))
                .andExpect(jsonPath("$.eu").value(true));
    }

    @Test
    @DisplayName("Mudar o papel vale na próxima requisição (o cache do perfil é limpo)")
    void mudarPapelValeNaHora() throws Exception {
        assertThat(perfis.buscarAtivo(assessora.id())).get().extracting(p -> p.secretariaId()).isEqualTo(1);
        mvc.perform(put("/api/equipe/" + assessora.id()).with(como(gestor)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("nome", "Marina Lopes", "papel", "SECRETARIA", "secretariaId", 5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secretaria.sigla").value("SMAS"));
        assertThat(perfis.buscarAtivo(assessora.id())).get().extracting(p -> p.secretariaId()).isEqualTo(5);

        // Virar Secom tira a secretaria de origem
        mvc.perform(put("/api/equipe/" + assessora.id()).with(como(gestor)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("nome", "Marina Lopes", "papel", "JORNALISTA", "secretariaId", 5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secretaria").doesNotExist());
        assertThat(perfis.buscarAtivo(assessora.id())).get().extracting(p -> p.papel()).isEqualTo(Papel.JORNALISTA);
    }

    @Test
    @DisplayName("Nova senha provisória: gera outra, avisa que é provisória e troca no Supabase")
    void novaSenhaProvisoria() throws Exception {
        mvc.perform(post("/api/equipe/" + assessora.id() + "/senha-provisoria").with(como(editor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.senhaProvisoria").value(matchesPattern(PADRAO_SENHA)))
                .andExpect(jsonPath("$.membro.senhaProvisoria").value(true));
        verify(auth).definirSenha(eq(assessora.id()), anyString());
    }

    @Test
    @DisplayName("Sem a chave de serviço do Supabase, o cadastro avisa o que falta")
    void semSupabaseConfigurado() throws Exception {
        when(auth.configurado()).thenReturn(false);
        mvc.perform(post("/api/equipe").with(como(gestor)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(Map.of("nome", "Bruno Lima", "email", "bruno@x.gov.br", "papel", "JORNALISTA"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("SUPABASE_SERVICE_ROLE_KEY")));
    }

    @Test
    @DisplayName("Senha provisória: 12 caracteres sem ambíguos (0/O, 1/l/I) e sempre diferente")
    void formatoDaSenha() {
        var senhas = new java.util.HashSet<String>();
        for (int i = 0; i < 200; i++) {
            String s = EquipeService.senhaProvisoria();
            assertThat(s).matches(PADRAO_SENHA).doesNotContain("0", "O", "1", "l", "I");
            senhas.add(s);
        }
        assertThat(senhas).hasSize(200);
    }
}
