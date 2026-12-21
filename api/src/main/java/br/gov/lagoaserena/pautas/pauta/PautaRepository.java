package br.gov.lagoaserena.pautas.pauta;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import br.gov.lagoaserena.pautas.dominio.MotivoArquivamento;
import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.StatusPauta;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PautaRepository {

    /** Colunas que o serviço pode alterar. Nomes fixos no código: nunca vêm do usuário. */
    private static final Set<String> COLUNAS_ALTERAVEIS = Set.of(
            "tipo", "titulo", "descricao", "data_evento", "hora_evento", "local", "porta_voz_nome", "porta_voz_cargo",
            "contato_nome", "contato_telefone", "publico_alvo", "materiais", "sigilosa", "embargo_ate", "status",
            "editor_id", "jornalista_id", "orientacao_editorial", "link_publicacao", "motivo_categoria",
            "motivo_arquivamento", "antecedencia_dias_uteis", "fora_do_prazo", "sla_consumido_seg", "sla_rodando_desde",
            "respondida_em", "sla_cumprido", "aguardando_seg", "aguardando_desde", "aprovada_em", "publicada_em",
            "arquivada_em");

    private static final String SELECT_LINHA = """
            SELECT p.*, j.nome AS jornalista_nome, a.nome AS autor_nome, e.nome AS editor_nome,
                   CASE WHEN p.tipo = 'EVENTO' AND p.status <> 'ARQUIVADA' THEN (
                       SELECT count(*) FROM pautas o
                        WHERE o.data_evento = p.data_evento AND o.id <> p.id
                          AND o.tipo = 'EVENTO' AND o.status <> 'ARQUIVADA') ELSE 0 END AS conflitos
              FROM pautas p
              JOIN perfis a ON a.id = p.autor_id
              LEFT JOIN perfis j ON j.id = p.jornalista_id
              LEFT JOIN perfis e ON e.id = p.editor_id
            """;

    private final JdbcClient jdbc;

    public PautaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Pauta com nomes já resolvidos para exibição. */
    public record PautaLinha(Pauta pauta, String autorNome, String jornalistaNome, String editorNome, int conflitos) {
    }

    public record Filtro(Set<StatusPauta> status, Integer secretariaId, String busca, int recentesDias,
                         int pagina, int tamanho) {
    }

    public record Pagina<T>(List<T> itens, long total) {
    }

    public Optional<PautaLinha> buscarLinha(UUID id) {
        return jdbc.sql(SELECT_LINHA + " WHERE p.id = ?").param(id).query(PautaRepository::mapearLinha).optional();
    }

    /** Lê e trava a linha até o fim da transação: duas ações simultâneas na mesma pauta são serializadas. */
    public Optional<Pauta> buscarParaAtualizar(UUID id) {
        return jdbc.sql("SELECT * FROM pautas WHERE id = ? FOR UPDATE").param(id).query(PautaRepository::mapear).optional();
    }

    public Pagina<PautaLinha> listar(Filtro f, UsuarioAtual u) {
        List<String> condicoes = new ArrayList<>();
        Map<String, Object> params = new LinkedHashMap<>();
        condicoes.add(escopo(u, params));

        if (f.status() != null && !f.status().isEmpty()) {
            condicoes.add("p.status IN (:status)");
            params.put("status", f.status().stream().map(Enum::name).toList());
        } else {
            // Sem filtro: tudo que está em aberto + o que foi encerrado recentemente.
            condicoes.add("(p.status NOT IN ('PUBLICADA','ARQUIVADA') OR coalesce(p.publicada_em, p.arquivada_em) >= now() - make_interval(days => :dias))");
            params.put("dias", f.recentesDias());
        }
        if (f.secretariaId() != null) {
            condicoes.add("p.secretaria_id = :filtroSecretaria");
            params.put("filtroSecretaria", f.secretariaId());
        }
        if (f.busca() != null && !f.busca().isBlank()) {
            condicoes.add("(p.titulo ILIKE :busca OR p.descricao ILIKE :busca OR ('LS-' || to_char(p.criada_em AT TIME ZONE 'America/Sao_Paulo', 'YYYY') || '-' || lpad(p.numero::text, 4, '0')) ILIKE :busca)");
            params.put("busca", "%" + escaparLike(f.busca().trim()) + "%");
        }
        String where = " WHERE " + String.join(" AND ", condicoes);

        long total = jdbc.sql("SELECT count(*) FROM pautas p" + where).params(params).query(Long.class).single();
        params.put("limite", f.tamanho());
        params.put("deslocamento", (long) f.pagina() * f.tamanho());
        List<PautaLinha> itens = jdbc.sql(SELECT_LINHA + where + " ORDER BY p.criada_em DESC LIMIT :limite OFFSET :deslocamento")
                .params(params)
                .query(PautaRepository::mapearLinha)
                .list();
        return new Pagina<>(itens, total);
    }

    public List<PautaLinha> eventosNoPeriodo(LocalDate inicio, LocalDate fim, UsuarioAtual u) {
        Map<String, Object> params = new LinkedHashMap<>();
        String escopo = escopo(u, params);
        params.put("inicio", inicio);
        params.put("fim", fim);
        return jdbc.sql(SELECT_LINHA + " WHERE " + escopo
                        + " AND p.data_evento BETWEEN :inicio AND :fim AND p.status <> 'ARQUIVADA'"
                        + " ORDER BY p.data_evento, p.hora_evento NULLS LAST")
                .params(params)
                .query(PautaRepository::mapearLinha)
                .list();
    }

    public List<PautaLinha> conflitosDe(Pauta p) {
        if (p.tipo() != TipoPauta.EVENTO || p.dataEvento() == null) {
            return List.of();
        }
        return jdbc.sql(SELECT_LINHA + " WHERE p.data_evento = ? AND p.id <> ? AND p.tipo = 'EVENTO' AND p.status <> 'ARQUIVADA' ORDER BY p.hora_evento")
                .param(p.dataEvento())
                .param(p.id())
                .query(PautaRepository::mapearLinha)
                .list();
    }

    /** Pautas que tocaram o período (criadas, respondidas ou publicadas nele), para o relatório mensal. */
    public List<PautaLinha> movimentadasEntre(OffsetDateTime inicio, OffsetDateTime fim) {
        return jdbc.sql(SELECT_LINHA + """
                         WHERE (p.criada_em >= :inicio AND p.criada_em < :fim)
                            OR (p.respondida_em >= :inicio AND p.respondida_em < :fim)
                            OR (p.publicada_em >= :inicio AND p.publicada_em < :fim)
                        """)
                .param("inicio", inicio)
                .param("fim", fim)
                .query(PautaRepository::mapearLinha)
                .list();
    }

    public List<PautaLinha> emAbertoNaSecom() {
        return jdbc.sql(SELECT_LINHA + " WHERE p.status IN ('NOVA','EM_ANALISE','AGUARDANDO_SECRETARIA')")
                .query(PautaRepository::mapearLinha)
                .list();
    }

    public Map<UUID, Integer> cargaPorJornalista() {
        return jdbc.sql("SELECT jornalista_id, count(*) AS total FROM pautas WHERE status = 'EM_PRODUCAO' AND jornalista_id IS NOT NULL GROUP BY jornalista_id")
                .query((rs, n) -> Map.entry(rs.getObject("jornalista_id", UUID.class), rs.getInt("total")))
                .list().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public Map<UUID, Integer> publicadasPorJornalistaDesde(OffsetDateTime desde) {
        return jdbc.sql("SELECT jornalista_id, count(*) AS total FROM pautas WHERE status = 'PUBLICADA' AND publicada_em >= ? AND jornalista_id IS NOT NULL GROUP BY jornalista_id")
                .param(desde)
                .query((rs, n) -> Map.entry(rs.getObject("jornalista_id", UUID.class), rs.getInt("total")))
                .list().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public Pauta inserir(Map<String, Object> campos) {
        String colunas = String.join(", ", campos.keySet());
        String valores = campos.keySet().stream().map(c -> ":" + c).collect(Collectors.joining(", "));
        return jdbc.sql("INSERT INTO pautas (" + colunas + ") VALUES (" + valores + ") RETURNING *")
                .params(campos)
                .query(PautaRepository::mapear)
                .single();
    }

    /**
     * Atualiza só as colunas informadas. Com {@code versaoEsperada}, falha (devolve false)
     * se alguém salvou a pauta depois que o usuário a abriu.
     */
    public boolean atualizar(UUID id, Map<String, Object> campos, Integer versaoEsperada, OffsetDateTime quando) {
        if (!COLUNAS_ALTERAVEIS.containsAll(campos.keySet())) {
            throw new IllegalArgumentException("Coluna não alterável: " + campos.keySet());
        }
        String sets = campos.keySet().stream().map(c -> c + " = :" + c).collect(Collectors.joining(", "));
        Map<String, Object> params = new LinkedHashMap<>(campos);
        params.put("id", id);
        params.put("quando", quando);
        String sql = "UPDATE pautas SET " + sets + ", atualizada_em = :quando, versao = versao + 1 WHERE id = :id";
        if (versaoEsperada != null) {
            sql += " AND versao = :versaoEsperada";
            params.put("versaoEsperada", versaoEsperada);
        }
        return jdbc.sql(sql).params(params).update() == 1;
    }

    // ---- mensagens e auditoria -------------------------------------------------------------

    public record Mensagem(long id, UUID autorId, String autorNome, Papel autorPapel, String tipo, String texto,
                           OffsetDateTime criadaEm) {
    }

    public record Evento(long id, UUID atorId, String atorNome, String tipo, String descricao, boolean interno,
                         OffsetDateTime criadoEm) {
    }

    public void inserirMensagem(UUID pautaId, UUID autorId, String tipo, String texto, OffsetDateTime quando) {
        jdbc.sql("INSERT INTO pauta_mensagens (pauta_id, autor_id, tipo, texto, criada_em) VALUES (?, ?, ?, ?, ?)")
                .params(pautaId, autorId, tipo, texto, quando)
                .update();
    }

    public List<Mensagem> mensagens(UUID pautaId, boolean incluirInternas) {
        return jdbc.sql("""
                        SELECT m.*, a.nome AS autor_nome, a.papel AS autor_papel
                          FROM pauta_mensagens m JOIN perfis a ON a.id = m.autor_id
                         WHERE m.pauta_id = :pauta AND (:internas OR m.tipo <> 'NOTA_INTERNA')
                         ORDER BY m.criada_em
                        """)
                .param("pauta", pautaId)
                .param("internas", incluirInternas)
                .query((rs, n) -> new Mensagem(rs.getLong("id"), rs.getObject("autor_id", UUID.class),
                        rs.getString("autor_nome"), Papel.valueOf(rs.getString("autor_papel")), rs.getString("tipo"),
                        rs.getString("texto"), rs.getObject("criada_em", OffsetDateTime.class)))
                .list();
    }

    public void registrarEvento(UUID pautaId, UUID atorId, String tipo, String descricao, boolean interno, OffsetDateTime quando) {
        jdbc.sql("INSERT INTO pauta_eventos (pauta_id, ator_id, tipo, descricao, interno, criado_em) VALUES (?, ?, ?, ?, ?, ?)")
                .params(pautaId, atorId, tipo, descricao, interno, quando)
                .update();
    }

    public List<Evento> eventos(UUID pautaId, boolean incluirInternos) {
        return jdbc.sql("""
                        SELECT ev.*, a.nome AS ator_nome
                          FROM pauta_eventos ev LEFT JOIN perfis a ON a.id = ev.ator_id
                         WHERE ev.pauta_id = :pauta AND (:internos OR NOT ev.interno)
                         ORDER BY ev.criado_em, ev.id
                        """)
                .param("pauta", pautaId)
                .param("internos", incluirInternos)
                .query((rs, n) -> new Evento(rs.getLong("id"), rs.getObject("ator_id", UUID.class),
                        rs.getString("ator_nome"), rs.getString("tipo"), rs.getString("descricao"),
                        rs.getBoolean("interno"), rs.getObject("criado_em", OffsetDateTime.class)))
                .list();
    }

    // ---- utilitários ---------------------------------------------------------------------------

    /** Restrição de visibilidade por papel, aplicada em toda consulta de lista. */
    private static String escopo(UsuarioAtual u, Map<String, Object> params) {
        return switch (u.papel()) {
            case SECRETARIA -> {
                params.put("escopoSecretaria", u.secretariaId());
                yield "p.secretaria_id = :escopoSecretaria";
            }
            case JORNALISTA -> {
                params.put("escopoJornalista", u.id());
                yield "p.jornalista_id = :escopoJornalista";
            }
            case EDITOR, GESTOR -> "true";
        };
    }

    private static String escaparLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    static PautaLinha mapearLinha(ResultSet rs, int n) throws SQLException {
        return new PautaLinha(mapear(rs, n), rs.getString("autor_nome"), rs.getString("jornalista_nome"),
                rs.getString("editor_nome"), rs.getInt("conflitos"));
    }

    static Pauta mapear(ResultSet rs, int n) throws SQLException {
        String motivo = rs.getString("motivo_categoria");
        return new Pauta(
                rs.getObject("id", UUID.class),
                rs.getLong("numero"),
                rs.getInt("secretaria_id"),
                rs.getObject("autor_id", UUID.class),
                TipoPauta.valueOf(rs.getString("tipo")),
                rs.getString("titulo"),
                rs.getString("descricao"),
                rs.getObject("data_evento", LocalDate.class),
                rs.getObject("hora_evento", LocalTime.class),
                rs.getString("local"),
                rs.getString("porta_voz_nome"),
                rs.getString("porta_voz_cargo"),
                rs.getString("contato_nome"),
                rs.getString("contato_telefone"),
                rs.getString("publico_alvo"),
                rs.getString("materiais"),
                rs.getBoolean("sigilosa"),
                rs.getObject("embargo_ate", LocalDate.class),
                StatusPauta.valueOf(rs.getString("status")),
                rs.getObject("editor_id", UUID.class),
                rs.getObject("jornalista_id", UUID.class),
                rs.getString("orientacao_editorial"),
                rs.getString("link_publicacao"),
                motivo == null ? null : MotivoArquivamento.valueOf(motivo),
                rs.getString("motivo_arquivamento"),
                (Integer) rs.getObject("antecedencia_dias_uteis"),
                rs.getBoolean("fora_do_prazo"),
                rs.getLong("sla_consumido_seg"),
                rs.getObject("sla_rodando_desde", OffsetDateTime.class),
                rs.getObject("respondida_em", OffsetDateTime.class),
                (Boolean) rs.getObject("sla_cumprido"),
                rs.getLong("aguardando_seg"),
                rs.getObject("aguardando_desde", OffsetDateTime.class),
                rs.getObject("criada_em", OffsetDateTime.class),
                rs.getObject("atualizada_em", OffsetDateTime.class),
                rs.getObject("aprovada_em", OffsetDateTime.class),
                rs.getObject("publicada_em", OffsetDateTime.class),
                rs.getObject("arquivada_em", OffsetDateTime.class),
                rs.getInt("versao"));
    }
}
