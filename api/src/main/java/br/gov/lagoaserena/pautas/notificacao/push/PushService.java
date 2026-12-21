package br.gov.lagoaserena.pautas.notificacao.push;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

import br.gov.lagoaserena.pautas.config.AppProperties;
import br.gov.lagoaserena.pautas.dominio.RegraNegocioException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Envia as notificações também para o celular (Web Push), mesmo com o app fechado.
 *
 * <p>O envio acontece só depois do commit (nada de avisar sobre uma ação desfeita) e
 * fora da thread da requisição. Endereços que o serviço de push dá como expirados
 * (404/410) são apagados.
 */
@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);
    private static final ThreadLocal<Boolean> SILENCIO = ThreadLocal.withInitial(() -> false);

    public record Mensagem(String titulo, String mensagem, String url, String tag) {
    }

    record Inscricao(long id, String endpoint, String p256dh, String auth) {
    }

    private final JdbcClient jdbc;
    private final ChavesVapid chaves;
    private final AppProperties.Push config;
    private final ObjectMapper json;
    private final Clock clock;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .executor(Executors.newVirtualThreadPerTaskExecutor())
            .build();

    public PushService(JdbcClient jdbc, ChavesVapid chaves, AppProperties props, ObjectMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.chaves = chaves;
        this.config = props.push();
        this.json = json;
        this.clock = clock;
    }

    public boolean habilitado() {
        return config != null && config.enabled();
    }

    /** Executa {@code acao} sem disparar push (ex.: geração dos dados de demonstração). */
    public static void semPush(Runnable acao) {
        boolean antes = SILENCIO.get();
        SILENCIO.set(true);
        try {
            acao.run();
        } finally {
            SILENCIO.set(antes);
        }
    }

    // ---- inscrições ------------------------------------------------------------------------------

    public void inscrever(UUID usuario, String endpoint, String p256dh, String auth, String dispositivo) {
        if (!habilitado()) {
            throw new RegraNegocioException("As notificações no celular estão desligadas neste servidor.");
        }
        URI uri = validarEndpoint(endpoint);
        validarChaves(p256dh, auth);
        jdbc.sql("""
                INSERT INTO inscricoes_push (usuario_id, endpoint, p256dh, auth, dispositivo)
                VALUES (:usuario, :endpoint, :p256dh, :auth, :dispositivo)
                ON CONFLICT (endpoint) DO UPDATE
                   SET usuario_id = EXCLUDED.usuario_id, p256dh = EXCLUDED.p256dh,
                       auth = EXCLUDED.auth, dispositivo = EXCLUDED.dispositivo
                """)
                .param("usuario", usuario)
                .param("endpoint", uri.toString())
                .param("p256dh", p256dh)
                .param("auth", auth)
                .param("dispositivo", dispositivo == null ? null : dispositivo.substring(0, Math.min(200, dispositivo.length())))
                .update();
    }

    public void cancelar(UUID usuario, String endpoint) {
        jdbc.sql("DELETE FROM inscricoes_push WHERE usuario_id = ? AND endpoint = ?").params(usuario, endpoint).update();
    }

    public int inscricoesDo(UUID usuario) {
        return jdbc.sql("SELECT count(*) FROM inscricoes_push WHERE usuario_id = ?").param(usuario).query(Integer.class).single();
    }

    /**
     * Só aceita serviços de push conhecidos e HTTPS. Sem isso, qualquer usuário logado poderia
     * fazer o servidor enviar requisições para endereços internos (SSRF).
     */
    URI validarEndpoint(String endpoint) {
        URI uri;
        try {
            uri = URI.create(endpoint == null ? "" : endpoint.trim());
        } catch (IllegalArgumentException e) {
            throw new RegraNegocioException("Endereço de notificação inválido.");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean permitido = config.hostsPermitidos().stream().anyMatch(h -> h.startsWith(".") ? host.endsWith(h) : host.equals(h));
        boolean local = host.equals("localhost") || host.equals("127.0.0.1");
        boolean esquemaOk = "https".equalsIgnoreCase(uri.getScheme()) || (local && "http".equalsIgnoreCase(uri.getScheme()));
        if (!permitido || !esquemaOk || uri.getRawUserInfo() != null) {
            throw new RegraNegocioException("Serviço de notificação não reconhecido.");
        }
        return uri;
    }

    private static void validarChaves(String p256dh, String auth) {
        try {
            byte[] publica = CriptografiaWebPush.decodificar(p256dh);
            byte[] segredo = CriptografiaWebPush.decodificar(auth);
            CriptografiaWebPush.publicaDe(publica); // confere que é um ponto válido da curva
            if (segredo.length != 16) throw new IllegalArgumentException();
        } catch (RuntimeException e) {
            throw new RegraNegocioException("Chaves de notificação inválidas.");
        }
    }

    // ---- envio -----------------------------------------------------------------------------------

    /** Agenda o envio para depois do commit da transação atual (ou envia já, se não houver). */
    public void enviarDepoisDoCommit(Collection<UUID> usuarios, Mensagem mensagem) {
        if (!habilitado() || usuarios.isEmpty() || SILENCIO.get()) {
            return;
        }
        List<UUID> destino = List.copyOf(usuarios);
        Runnable enviar = () -> Thread.ofVirtual().name("web-push").start(() -> enviar(destino, mensagem));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    enviar.run();
                }
            });
        } else {
            enviar.run();
        }
    }

    /** Envia e espera as respostas. Devolve quantos serviços aceitaram a mensagem. */
    public int enviar(Collection<UUID> usuarios, Mensagem mensagem) {
        List<Inscricao> inscricoes = jdbc.sql("SELECT id, endpoint, p256dh, auth FROM inscricoes_push WHERE usuario_id IN (:ids)")
                .param("ids", usuarios)
                .query((rs, n) -> new Inscricao(rs.getLong("id"), rs.getString("endpoint"), rs.getString("p256dh"), rs.getString("auth")))
                .list();
        if (inscricoes.isEmpty()) {
            return 0;
        }
        byte[] corpo = serializar(mensagem);
        List<CompletableFuture<Boolean>> envios = inscricoes.stream().map(i -> enviarPara(i, corpo)).toList();
        return (int) envios.stream().map(CompletableFuture::join).filter(Boolean::booleanValue).count();
    }

    private CompletableFuture<Boolean> enviarPara(Inscricao inscricao, byte[] corpo) {
        HttpRequest pedido;
        try {
            URI uri = validarEndpoint(inscricao.endpoint());
            String origem = uri.getScheme() + "://" + uri.getRawAuthority();
            pedido = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(10))
                    .header("TTL", "86400")
                    .header("Urgency", "high")
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .header("Authorization", CriptografiaWebPush.cabecalhoVapid(origem, config.assunto(),
                            clock.instant().plus(Duration.ofHours(12)), chaves.privada(), chaves.publicaCrua()))
                    .POST(HttpRequest.BodyPublishers.ofByteArray(CriptografiaWebPush.cifrar(corpo, inscricao.p256dh(), inscricao.auth())))
                    .build();
        } catch (RuntimeException e) {
            log.warn("Inscrição de push {} inválida, removida: {}", inscricao.id(), e.getMessage());
            remover(inscricao);
            return CompletableFuture.completedFuture(false);
        }
        return http.sendAsync(pedido, HttpResponse.BodyHandlers.discarding())
                .thenApply(resposta -> {
                    int status = resposta.statusCode();
                    if (status == 404 || status == 410) {
                        remover(inscricao); // o navegador desinscreveu ou a inscrição expirou
                        return false;
                    }
                    if (status >= 200 && status < 300) {
                        jdbc.sql("UPDATE inscricoes_push SET ultimo_envio_em = ? WHERE id = ?")
                                .params(OffsetDateTime.now(clock), inscricao.id()).update();
                        return true;
                    }
                    log.warn("Serviço de push respondeu {} para a inscrição {}", status, inscricao.id());
                    return false;
                })
                .exceptionally(erro -> {
                    log.warn("Falha ao enviar push para a inscrição {}: {}", inscricao.id(), erro.getMessage());
                    return false;
                });
    }

    private void remover(Inscricao inscricao) {
        jdbc.sql("DELETE FROM inscricoes_push WHERE id = ?").param(inscricao.id()).update();
    }

    private byte[] serializar(Mensagem m) {
        Map<String, String> dados = new LinkedHashMap<>();
        dados.put("titulo", m.titulo());
        dados.put("mensagem", m.mensagem());
        dados.put("url", m.url());
        dados.put("tag", m.tag());
        try {
            return json.writeValueAsString(dados).getBytes(StandardCharsets.UTF_8);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
