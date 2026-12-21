package br.gov.lagoaserena.pautas.notificacao.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;
import br.gov.lagoaserena.pautas.pauta.PautaService;
import br.gov.lagoaserena.pautas.pauta.dto.Requests;
import br.gov.lagoaserena.pautas.suporte.TesteIntegracao;
import br.gov.lagoaserena.pautas.usuario.ConversorTokenSupabase.AutenticacaoUsuario;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import com.sun.net.httpserver.HttpServer;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Do clique do editor à notificação cifrada chegando no "celular" da assessora. */
class PushIntegracaoTest extends TesteIntegracao {

    record Recebido(String caminho, Map<String, List<String>> cabecalhos, byte[] corpo) {
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    PautaService service;

    HttpServer servicoDePush;
    final List<Recebido> recebidos = new CopyOnWriteArrayList<>();
    volatile int respostaDoServico = 201;

    UsuarioAtual saude;
    UsuarioAtual editor;
    UsuarioAtual jornalista;
    KeyPair celular;
    byte[] auth;

    @BeforeEach
    void preparar() throws Exception {
        limparBanco();
        servicoDePush = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        servicoDePush.createContext("/", troca -> {
            recebidos.add(new Recebido(troca.getRequestURI().getPath(), Map.copyOf(troca.getRequestHeaders()),
                    troca.getRequestBody().readAllBytes()));
            troca.sendResponseHeaders(respostaDoServico, -1);
            troca.close();
        });
        servicoDePush.start();

        saude = usuario("Marina", Papel.SECRETARIA, 1);
        editor = usuario("Ricardo", Papel.EDITOR, null);
        jornalista = usuario("Paula", Papel.JORNALISTA, null);
        celular = CriptografiaWebPush.novoParDeChaves();
        auth = new byte[16];
        new java.security.SecureRandom().nextBytes(auth);
    }

    @AfterEach
    void encerrar() {
        servicoDePush.stop(0);
    }

    private String endpoint(String id) {
        return "http://localhost:" + servicoDePush.getAddress().getPort() + "/push/" + id;
    }

    private String inscricao(String endpoint) {
        return """
                {"endpoint":"%s","keys":{"p256dh":"%s","auth":"%s"},"dispositivo":"Android · Chrome"}
                """.formatted(endpoint, CriptografiaWebPush.codificar(CriptografiaWebPush.publicaCrua((ECPublicKey) celular.getPublic())),
                CriptografiaWebPush.codificar(auth));
    }

    static RequestPostProcessor como(UsuarioAtual u) {
        var jwt = Jwt.withTokenValue("t").header("alg", "none").subject(u.id().toString()).build();
        return authentication(new AutenticacaoUsuario(u, jwt));
    }

    @Test
    @DisplayName("Assessora ativa os avisos; ao aprovar, a notificação chega cifrada e com o link da pauta")
    void avisoChegaNoCelular() throws Exception {
        mvc.perform(get("/api/push").with(como(saude)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.habilitado").value(true))
                .andExpect(jsonPath("$.aparelhos").value(0));
        mvc.perform(post("/api/push/inscricoes").with(como(saude)).contentType(MediaType.APPLICATION_JSON)
                .content(inscricao(endpoint("marina")))).andExpect(status().isNoContent());
        mvc.perform(get("/api/push").with(como(saude))).andExpect(jsonPath("$.aparelhos").value(1));

        relogio.em("2026-03-02T09:00");
        UUID pauta = service.criar(pedido(TipoPauta.CAMPANHA, "Vacinação contra a gripe", LocalDate.of(2026, 3, 20)), saude);
        service.aprovar(pauta, new Requests.Aprovacao(jornalista.id(), null), editor);

        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(() -> recebidos.stream().anyMatch(r -> r.caminho().equals("/push/marina")));
        Recebido r = recebidos.stream().filter(x -> x.caminho().equals("/push/marina")).findFirst().orElseThrow();

        assertThat(cabecalho(r, "Content-Encoding")).isEqualTo("aes128gcm");
        assertThat(cabecalho(r, "Authorization")).startsWith("vapid t=");
        assertThat(cabecalho(r, "Ttl")).isEqualTo("86400");

        String json = new String(CriptografiaWebPushTest.decifrar(r.corpo(), celular, auth), StandardCharsets.UTF_8);
        assertThat(json).contains("\"titulo\":\"Sua pauta foi aprovada\"").contains("\"url\":\"/pautas/" + pauta + "\"");
    }

    @Test
    @DisplayName("Quem fez a ação não é avisado, e ninguém recebe aviso de pauta alheia")
    void soQuemDeveSaber() throws Exception {
        UsuarioAtual obras = usuario("Carlos", Papel.SECRETARIA, 3);
        mvc.perform(post("/api/push/inscricoes").with(como(obras)).contentType(MediaType.APPLICATION_JSON)
                .content(inscricao(endpoint("carlos")))).andExpect(status().isNoContent());
        mvc.perform(post("/api/push/inscricoes").with(como(saude)).contentType(MediaType.APPLICATION_JSON)
                .content(inscricao(endpoint("marina")))).andExpect(status().isNoContent());

        relogio.em("2026-03-02T09:00");
        UUID pauta = service.criar(pedido(TipoPauta.CAMPANHA, "Vacinação contra a gripe", LocalDate.of(2026, 3, 20)), saude);
        service.perguntar(pauta, new Requests.Texto("Qual o público?"), editor);

        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(() -> recebidos.stream().anyMatch(r -> r.caminho().equals("/push/marina")));
        Thread.sleep(500);
        assertThat(recebidos).noneMatch(r -> r.caminho().equals("/push/carlos"));
    }

    @Test
    @DisplayName("Inscrição expirada (410) é apagada no primeiro envio")
    void inscricaoExpiradaSome() throws Exception {
        mvc.perform(post("/api/push/inscricoes").with(como(saude)).contentType(MediaType.APPLICATION_JSON)
                .content(inscricao(endpoint("antigo")))).andExpect(status().isNoContent());
        respostaDoServico = 410;
        mvc.perform(post("/api/push/teste").with(como(saude))).andExpect(status().isAccepted());
        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(() ->
                jdbc.sql("SELECT count(*) FROM inscricoes_push").query(Long.class).single() == 0);
    }

    @Test
    @DisplayName("Recusa endereços fora dos serviços de push (proteção contra SSRF) e chaves inválidas")
    void recusaEnderecosArbitrarios() throws Exception {
        for (String alvo : List.of("http://169.254.169.254/latest/meta-data", "https://intranet.prefeitura.local/x",
                "http://fcm.googleapis.com/fcm/send/abc", "https://user@fcm.googleapis.com/x", "https://fcm.googleapis.com.evil.com/x")) {
            mvc.perform(post("/api/push/inscricoes").with(como(saude)).contentType(MediaType.APPLICATION_JSON)
                    .content(inscricao(alvo))).andExpect(status().isUnprocessableEntity());
        }
        mvc.perform(post("/api/push/inscricoes").with(como(saude)).contentType(MediaType.APPLICATION_JSON)
                        .content(inscricao(endpoint("x")).replaceAll("\"p256dh\":\"[^\"]+\"", "\"p256dh\":\"AAAA\"")))
                .andExpect(status().isUnprocessableEntity());
        assertThat(jdbc.sql("SELECT count(*) FROM inscricoes_push").query(Long.class).single()).isZero();
    }

    private static String cabecalho(Recebido r, String nome) {
        return r.cabecalhos().entrySet().stream()
                .filter(e -> e.getKey().equalsIgnoreCase(nome))
                .map(e -> e.getValue().getFirst())
                .findFirst().orElse(null);
    }
}
