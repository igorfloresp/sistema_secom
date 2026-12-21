package br.gov.lagoaserena.pautas.notificacao;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import br.gov.lagoaserena.pautas.notificacao.push.PushService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notificações dentro do sistema. São gravadas no banco na mesma transação da ação;
 * o Supabase Realtime entrega cada uma ao navegador do destinatário assim que ela é confirmada.
 */
@Service
public class NotificacaoService {

    public record Notificacao(long id, UUID pautaId, String titulo, String mensagem, boolean lida, OffsetDateTime criadaEm) {
    }

    private final JdbcClient jdbc;
    private final Clock clock;
    private final PushService push;

    public NotificacaoService(JdbcClient jdbc, Clock clock, PushService push) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.push = push;
    }

    /** Notifica os destinatários, exceto quem executou a ação. */
    public void notificar(Collection<UUID> destinatarios, UUID autorDaAcao, UUID pautaId, String titulo, String mensagem) {
        Set<UUID> unicos = new LinkedHashSet<>(destinatarios);
        unicos.remove(autorDaAcao);
        unicos.remove(null);
        for (UUID usuario : unicos) {
            jdbc.sql("INSERT INTO notificacoes (usuario_id, pauta_id, titulo, mensagem, criada_em) VALUES (?, ?, ?, ?, ?)")
                    .params(usuario, pautaId, titulo, mensagem, OffsetDateTime.now(clock))
                    .update();
        }
        // Também no celular, para quem ativou os avisos (só depois do commit).
        push.enviarDepoisDoCommit(unicos, new PushService.Mensagem(titulo, mensagem,
                pautaId == null ? "/" : "/pautas/" + pautaId, pautaId == null ? null : pautaId.toString()));
    }

    public List<Notificacao> recentes(UUID usuario) {
        return jdbc.sql("SELECT * FROM notificacoes WHERE usuario_id = ? ORDER BY criada_em DESC LIMIT 30")
                .param(usuario)
                .query((rs, n) -> new Notificacao(rs.getLong("id"), rs.getObject("pauta_id", UUID.class),
                        rs.getString("titulo"), rs.getString("mensagem"), rs.getBoolean("lida"),
                        rs.getObject("criada_em", OffsetDateTime.class)))
                .list();
    }

    @Transactional
    public void marcarTodasLidas(UUID usuario) {
        jdbc.sql("UPDATE notificacoes SET lida = true WHERE usuario_id = ? AND NOT lida").param(usuario).update();
    }
}
