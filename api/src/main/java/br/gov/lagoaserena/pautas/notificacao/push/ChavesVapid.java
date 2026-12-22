package br.gov.lagoaserena.pautas.notificacao.push;

import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

import br.gov.lagoaserena.pautas.config.AppProperties;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Par de chaves VAPID do servidor. Vem de VAPID_PUBLIC_KEY/VAPID_PRIVATE_KEY quando
 * configurado; senão é gerado uma vez e guardado no banco (tabela sem acesso público),
 * para que as inscrições dos aparelhos continuem válidas entre os deploys.
 */
@Component
public class ChavesVapid {

    private static final String PUBLICA = "vapid_publica";
    private static final String PRIVADA = "vapid_privada";

    private final JdbcClient jdbc;
    private final AppProperties.Push config;
    private volatile KeyPair par;
    /** Lock em vez de synchronized: o carregamento acessa o banco e roda em virtual threads. */
    private final ReentrantLock trava = new ReentrantLock();

    public ChavesVapid(JdbcClient jdbc, AppProperties props) {
        this.jdbc = jdbc;
        this.config = props.push();
    }

    public String publica() {
        return CriptografiaWebPush.codificar(publicaCrua());
    }

    public byte[] publicaCrua() {
        return CriptografiaWebPush.publicaCrua((ECPublicKey) par().getPublic());
    }

    public ECPrivateKey privada() {
        return (ECPrivateKey) par().getPrivate();
    }

    private KeyPair par() {
        KeyPair p = par;
        if (p == null) {
            trava.lock();
            try {
                if (par == null) {
                    par = carregar();
                }
                p = par;
            } finally {
                trava.unlock();
            }
        }
        return p;
    }

    private KeyPair carregar() {
        if (StringUtils.hasText(config.chavePublica()) && StringUtils.hasText(config.chavePrivada())) {
            return CriptografiaWebPush.parDe(CriptografiaWebPush.decodificar(config.chavePublica()),
                    CriptografiaWebPush.decodificar(config.chavePrivada()));
        }
        Map<String, String> salvas = lerDoBanco();
        if (!salvas.containsKey(PUBLICA) || !salvas.containsKey(PRIVADA)) {
            KeyPair novo = CriptografiaWebPush.novoParDeChaves();
            // Se duas instâncias subirem juntas, a primeira grava e a outra relê a mesma chave.
            jdbc.sql("""
                    INSERT INTO chaves_servidor (nome, valor) VALUES (:pub, :vpub), (:priv, :vpriv)
                    ON CONFLICT (nome) DO NOTHING
                    """)
                    .param("pub", PUBLICA)
                    .param("vpub", CriptografiaWebPush.codificar(CriptografiaWebPush.publicaCrua((ECPublicKey) novo.getPublic())))
                    .param("priv", PRIVADA)
                    .param("vpriv", CriptografiaWebPush.codificar(CriptografiaWebPush.privadaCrua((ECPrivateKey) novo.getPrivate())))
                    .update();
            salvas = lerDoBanco();
        }
        return CriptografiaWebPush.parDe(CriptografiaWebPush.decodificar(salvas.get(PUBLICA)),
                CriptografiaWebPush.decodificar(salvas.get(PRIVADA)));
    }

    private Map<String, String> lerDoBanco() {
        return jdbc.sql("SELECT nome, valor FROM chaves_servidor WHERE nome IN (:pub, :priv)")
                .param("pub", PUBLICA)
                .param("priv", PRIVADA)
                .query((rs, n) -> Map.entry(rs.getString("nome"), rs.getString("valor")))
                .list().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
