package br.gov.lagoaserena.pautas.seguranca;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;
import br.gov.lagoaserena.pautas.pauta.PautaService;
import br.gov.lagoaserena.pautas.pauta.dto.Requests;
import br.gov.lagoaserena.pautas.suporte.TesteIntegracao;
import br.gov.lagoaserena.pautas.usuario.ConversorTokenSupabase.AutenticacaoUsuario;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** O mesmo isolamento, agora pela API: listagem, detalhe, ações, agenda e relatório. */
class IsolamentoApiTest extends TesteIntegracao {

    @Autowired
    MockMvc mvc;

    @Autowired
    PautaService service;

    UsuarioAtual saude;
    UsuarioAtual obras;
    UsuarioAtual editor;
    UsuarioAtual jornalista;
    UsuarioAtual outroJornalista;
    UUID pautaSaude;
    UUID pautaObras;

    static RequestPostProcessor como(UsuarioAtual u) {
        var jwt = Jwt.withTokenValue("t").header("alg", "none").subject(u.id().toString()).build();
        return authentication(new AutenticacaoUsuario(u, jwt));
    }

    @BeforeEach
    void preparar() {
        limparBanco();
        saude = usuario("Marina", Papel.SECRETARIA, 1);
        obras = usuario("Carlos", Papel.SECRETARIA, 3);
        editor = usuario("Ricardo", Papel.EDITOR, null);
        jornalista = usuario("Paula", Papel.JORNALISTA, null);
        outroJornalista = usuario("Bruno", Papel.JORNALISTA, null);
        relogio.em("2026-03-02T09:00");
        pautaSaude = service.criar(pedido(TipoPauta.EVENTO, "Inauguração da UBS Centro", LocalDate.of(2026, 3, 20)), saude);
        pautaObras = service.criar(pedido(TipoPauta.EVENTO, "Entrega do viaduto", LocalDate.of(2026, 3, 20)), obras);
        service.aprovar(pautaObras, new Requests.Aprovacao(jornalista.id(), null), editor);
    }

    @Test
    @DisplayName("Listagem: a secretaria recebe só as suas, mesmo pedindo o filtro de outra")
    void listagem() throws Exception {
        mvc.perform(get("/api/pautas").with(como(saude)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].id").value(pautaSaude.toString()));
        mvc.perform(get("/api/pautas").param("secretariaId", "3").with(como(saude)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(0)));
    }

    @Test
    @DisplayName("Detalhe e ações em pauta de outra secretaria respondem 404 (nem confirmam que ela existe)")
    void detalheEAcoes() throws Exception {
        mvc.perform(get("/api/pautas/{id}", pautaObras).with(como(saude))).andExpect(status().isNotFound());
        mvc.perform(post("/api/pautas/{id}/cancelamento", pautaObras).with(como(saude))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isNotFound());
        mvc.perform(post("/api/pautas/{id}/respostas", pautaObras).with(como(saude))
                .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"oi\"}")).andExpect(status().isNotFound());
        mvc.perform(put("/api/pautas/{id}", pautaObras).with(como(saude))
                .contentType(MediaType.APPLICATION_JSON).content(corpoValido(0))).andExpect(status().isNotFound());
        mvc.perform(get("/api/pautas/{id}", UUID.randomUUID()).with(como(saude))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Agenda: a secretaria vê só os próprios eventos; o editor vê todos")
    void agenda() throws Exception {
        mvc.perform(get("/api/calendario").param("inicio", "2026-03-01").param("fim", "2026-03-31").with(como(saude)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventos[*].id", hasItem(pautaSaude.toString())))
                .andExpect(jsonPath("$.eventos[*].id", not(hasItem(pautaObras.toString()))));
        mvc.perform(get("/api/calendario").param("inicio", "2026-03-01").param("fim", "2026-03-31").with(como(editor)))
                .andExpect(jsonPath("$.eventos", hasSize(2)));
    }

    @Test
    @DisplayName("Jornalista só abre as pautas que são dele")
    void jornalista() throws Exception {
        mvc.perform(get("/api/pautas/{id}", pautaObras).with(como(jornalista))).andExpect(status().isOk());
        mvc.perform(get("/api/pautas/{id}", pautaObras).with(como(outroJornalista))).andExpect(status().isNotFound());
        mvc.perform(get("/api/pautas/{id}", pautaSaude).with(como(jornalista))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Relatório e lista de jornalistas são só da Secom")
    void areasDaSecom() throws Exception {
        mvc.perform(get("/api/relatorios/mensal").with(como(saude))).andExpect(status().isForbidden());
        mvc.perform(get("/api/jornalistas").with(como(saude))).andExpect(status().isForbidden());
        mvc.perform(get("/api/relatorios/mensal").param("mes", "2026-03").with(como(editor))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Secretaria cria a pauta sempre na própria secretaria e recebe 422 com texto de modelo")
    void criacao() throws Exception {
        mvc.perform(post("/api/pautas").with(como(saude)).contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(null).replace("(11) 98765-4321", "[telefone]")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("campo do modelo")));
        mvc.perform(post("/api/pautas").with(como(saude)).contentType(MediaType.APPLICATION_JSON).content(corpoValido(null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resumo.secretaria.id").value(1));
    }

    private static String corpoValido(Integer versao) {
        return """
                {"tipo":"EVENTO","titulo":"Mutirão de mamografias","descricao":"Carreta da saúde da mulher com 300 exames gratuitos.",
                 "dataEvento":"2026-03-25","horaEvento":"09:00","local":"Praça do Centro","portaVozNome":"Ana Souza",
                 "portaVozCargo":"Secretária","contatoNome":"Bruno","contatoTelefone":"(11) 98765-4321","sigilosa":false,
                 "versao":%s}
                """.formatted(versao);
    }
}
