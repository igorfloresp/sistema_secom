package br.gov.lagoaserena.pautas.demo;

import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;

import br.gov.lagoaserena.pautas.usuario.SupabaseAuthCliente;
import br.gov.lagoaserena.pautas.config.AppProperties;
import br.gov.lagoaserena.pautas.dominio.CalendarioUteis;
import br.gov.lagoaserena.pautas.dominio.MotivoArquivamento;
import br.gov.lagoaserena.pautas.dominio.RelogioSla;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;
import br.gov.lagoaserena.pautas.notificacao.NotificacaoService;
import br.gov.lagoaserena.pautas.notificacao.push.PushService;
import br.gov.lagoaserena.pautas.pauta.PautaRepository;
import br.gov.lagoaserena.pautas.pauta.PautaService;
import br.gov.lagoaserena.pautas.pauta.dto.PautaRequest;
import br.gov.lagoaserena.pautas.pauta.dto.Requests;
import br.gov.lagoaserena.pautas.secretaria.SecretariaRepository;
import br.gov.lagoaserena.pautas.usuario.Perfil;
import br.gov.lagoaserena.pautas.usuario.PerfilRepository;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Popula o sistema com cerca de três meses de pautas fictícias.
 *
 * <p>Em vez de inserir linhas "prontas", o semeador executa as mesmas ações de um
 * usuário real ({@link PautaService}) com um relógio simulado. Assim, SLA,
 * antecedência, auditoria e notificações saem coerentes com as regras do sistema.
 */
@Component
public class SemeadorDemo {

    private static final Logger log = LoggerFactory.getLogger(SemeadorDemo.class);
    private static final ZoneId FUSO = CalendarioUteis.FUSO;
    private static final int DIAS_DE_HISTORICO = 95;

    private final JdbcClient jdbc;
    private final PautaRepository repo;
    private final PerfilRepository perfis;
    private final SecretariaRepository secretarias;
    private final CalendarioUteis calendario;
    private final RelogioSla relogioSla;
    private final Clock relogioReal;
    private final SupabaseAuthCliente auth;
    private final AppProperties props;
    private final TransactionTemplate tx;
    private final CacheManager caches;
    private final PushService push;
    /*
     * ReentrantLock em vez de synchronized: no Java 21, uma virtual thread que espera o banco
     * dentro de synchronized prende a thread do sistema. Com 1 CPU (plano grátis do Render),
     * isso parava todas as requisições, inclusive o health check, durante a semeadura.
     */
    private final ReentrantLock trava = new ReentrantLock();

    public SemeadorDemo(JdbcClient jdbc, PautaRepository repo, PerfilRepository perfis, SecretariaRepository secretarias,
                        CalendarioUteis calendario, RelogioSla relogioSla, Clock relogioReal, SupabaseAuthCliente auth,
                        AppProperties props, TransactionTemplate tx, CacheManager caches, PushService push) {
        this.jdbc = jdbc;
        this.repo = repo;
        this.perfis = perfis;
        this.secretarias = secretarias;
        this.calendario = calendario;
        this.relogioSla = relogioSla;
        this.relogioReal = relogioReal;
        this.auth = auth;
        this.props = props;
        this.tx = tx;
        this.caches = caches;
        this.push = push;
    }

    static String email(CatalogoDemo.Usuario u, String dominio) {
        return u.chave() + "@" + dominio;
    }

    /** Cria (ou reaproveita) os usuários no Supabase Auth e os perfis correspondentes. */
    public Map<String, UUID> garantirUsuarios() {
        trava.lock();
        try {
            return criarOuAtualizarUsuarios();
        } finally {
            trava.unlock();
        }
    }

    private Map<String, UUID> criarOuAtualizarUsuarios() {
        String dominio = props.demo().emailDomain();
        String senha = props.demo().password();
        Map<String, UUID> existentes = auth.usuariosPorEmail();
        Map<String, UUID> ids = new HashMap<>();
        for (CatalogoDemo.Usuario u : CatalogoDemo.USUARIOS) {
            String email = email(u, dominio);
            UUID id = existentes.get(email.toLowerCase());
            if (id == null) {
                id = auth.criarUsuario(email, senha, u.nome());
            } else if (u.persona() != null) {
                auth.definirSenha(id, senha); // mantém a senha das personas igual à configurada
            }
            ids.put(u.chave(), id);
            perfis.salvar(new Perfil(id, u.nome(), email, u.papel(), u.secretariaId(), u.cargo(), null, true));
        }
        limparCaches();
        log.info("Modo demonstração: {} usuários prontos", ids.size());
        return ids;
    }

    /** Gera os dados de demonstração. Com {@code recomecar}, apaga tudo antes. */
    public void semear(boolean recomecar) {
        trava.lock();
        try {
            gerarDados(recomecar);
        } finally {
            trava.unlock();
        }
    }

    private void gerarDados(boolean recomecar) {
        Map<String, UUID> ids = garantirUsuarios();
        Long existentes = jdbc.sql("SELECT count(*) FROM pautas").query(Long.class).single();
        if (existentes > 0 && !recomecar) {
            log.info("Modo demonstração: já existem {} pautas, nada a semear", existentes);
            return;
        }
        long inicio = System.currentTimeMillis();
        // Sem push: a simulação gera centenas de notificações "do passado".
        PushService.semPush(() -> tx.executeWithoutResult(s -> {
            jdbc.sql("TRUNCATE notificacoes, pauta_eventos, pauta_mensagens, pautas RESTART IDENTITY").update();
            new Simulacao(ids).executar();
        }));
        limparCaches();
        log.info("Modo demonstração: dados gerados em {} ms", System.currentTimeMillis() - inicio);
    }

    private void limparCaches() {
        caches.getCacheNames().forEach(n -> {
            var c = caches.getCache(n);
            if (c != null) c.clear();
        });
    }

    /** Relógio ajustável usado só durante a simulação. */
    static final class RelogioSimulado extends Clock {

        private Instant agora;

        RelogioSimulado(Instant inicial) {
            this.agora = inicial;
        }

        void ajustar(Instant instante) {
            this.agora = instante;
        }

        @Override
        public ZoneId getZone() {
            return FUSO;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }

    private enum Destino { PUBLICAR, PERGUNTAR_E_PUBLICAR, PERGUNTAR_E_ARQUIVAR, SEM_RETORNO, ARQUIVAR, CANCELAR }

    private record Plano(Instant criada, CatalogoDemo.Modelo modelo, Destino destino) {
    }

    private final class Simulacao {

        private final Random rnd = new Random(20261221L);
        private final Instant agoraReal = relogioReal.instant();
        private final RelogioSimulado relogio = new RelogioSimulado(agoraReal);
        private final PautaService servico;
        private final Map<Integer, UsuarioAtual> assessorPorSecretaria = new HashMap<>();
        private final List<UsuarioAtual> editores = new ArrayList<>();
        private final List<UsuarioAtual> jornalistas = new ArrayList<>();
        private final Map<String, UsuarioAtual> porChave = new HashMap<>();

        Simulacao(Map<String, UUID> ids) {
            var notificacoes = new NotificacaoService(jdbc, relogio, push);
            this.servico = new PautaService(repo, perfis, secretarias, notificacoes, calendario, relogioSla, relogio);
            for (CatalogoDemo.Usuario u : CatalogoDemo.USUARIOS) {
                var usuario = new UsuarioAtual(ids.get(u.chave()), u.nome(), email(u, props.demo().emailDomain()), u.papel(), u.secretariaId());
                porChave.put(u.chave(), usuario);
                switch (u.papel()) {
                    case SECRETARIA -> assessorPorSecretaria.putIfAbsent(u.secretariaId(), usuario);
                    case EDITOR -> editores.add(usuario);
                    case JORNALISTA -> jornalistas.add(usuario);
                    case GESTOR -> { }
                }
            }
        }

        void executar() {
            List<Plano> planos = gerarPlanos();
            planos.sort(Comparator.comparing(Plano::criada));
            for (Plano plano : planos) {
                viver(plano);
            }
            vitrine();
            arrumarNotificacoes();
        }

        // ---- geração ---------------------------------------------------------------------

        private List<Plano> gerarPlanos() {
            List<Plano> planos = new ArrayList<>();
            LocalDate hoje = LocalDate.ofInstant(agoraReal, FUSO);
            for (LocalDate dia = hoje.minusDays(DIAS_DE_HISTORICO); dia.isBefore(hoje); dia = dia.plusDays(1)) {
                int quantas = calendario.ehDiaUtil(dia) ? 1 + rnd.nextInt(4) : (rnd.nextDouble() < 0.25 ? 1 : 0);
                for (int i = 0; i < quantas; i++) {
                    LocalTime hora = calendario.ehDiaUtil(dia)
                            ? LocalTime.of(8 + rnd.nextInt(11), rnd.nextInt(60))
                            : LocalTime.of(10 + rnd.nextInt(10), rnd.nextInt(60));
                    planos.add(new Plano(dia.atTime(hora).atZone(FUSO).toInstant(), sortearModelo(), sortearDestino()));
                }
            }
            return planos;
        }

        private CatalogoDemo.Modelo sortearModelo() {
            // Pesos aproximados de quem mais sugere pauta numa prefeitura.
            int[] pesos = {0, 18, 13, 12, 9, 8, 11, 7, 4, 3, 6, 7, 2};
            int total = 0;
            for (int p : pesos) total += p;
            int sorteio = rnd.nextInt(total);
            int secretaria = 1;
            for (int s = 1; s < pesos.length; s++) {
                sorteio -= pesos[s];
                if (sorteio < 0) {
                    secretaria = s;
                    break;
                }
            }
            final int alvo = secretaria;
            List<CatalogoDemo.Modelo> modelos = CatalogoDemo.MODELOS.stream().filter(m -> m.secretariaId() == alvo).toList();
            return modelos.get(rnd.nextInt(modelos.size()));
        }

        private Destino sortearDestino() {
            double r = rnd.nextDouble();
            if (r < 0.04) return Destino.CANCELAR;
            if (r < 0.24) return Destino.PERGUNTAR_E_PUBLICAR;
            if (r < 0.27) return Destino.PERGUNTAR_E_ARQUIVAR;
            if (r < 0.30) return Destino.SEM_RETORNO;
            if (r < 0.42) return Destino.ARQUIVAR;
            return Destino.PUBLICAR;
        }

        private PautaRequest montarPedido(CatalogoDemo.Modelo m, Instant criada, Integer antecedenciaForcada,
                                          boolean sigilosa, LocalDate dataForcada) {
            String bairro = CatalogoDemo.BAIRROS.get(rnd.nextInt(CatalogoDemo.BAIRROS.size()));
            LocalDate envio = LocalDate.ofInstant(criada, FUSO);
            LocalDate data = null;
            LocalTime hora = null;
            if (m.tipo() == TipoPauta.EVENTO) {
                int antecedencia = antecedenciaForcada != null ? antecedenciaForcada
                        : (rnd.nextDouble() < 0.22 ? 1 + rnd.nextInt(4) : 5 + rnd.nextInt(10));
                data = dataForcada != null ? dataForcada : calendario.somarDiasUteis(envio, antecedencia);
                List<LocalTime> horarios = List.of(LocalTime.of(8, 0), LocalTime.of(9, 0), LocalTime.of(9, 30),
                        LocalTime.of(10, 0), LocalTime.of(14, 0), LocalTime.of(15, 0), LocalTime.of(19, 0));
                hora = horarios.get(rnd.nextInt(horarios.size()));
            } else {
                data = calendario.somarDiasUteis(envio, 3 + rnd.nextInt(8));
            }
            var portaVoz = CatalogoDemo.PORTA_VOZES.get(m.secretariaId());
            var assessor = assessorPorSecretaria.get(m.secretariaId());
            String titulo = m.titulo().replace("%B", bairro);
            String materiais = rnd.nextDouble() < 0.45
                    ? "Fotos e release: https://drive.lagoaserena.example/pautas/" + slug(titulo)
                    : null;
            return new PautaRequest(m.tipo(), titulo, m.descricao().replace("%B", bairro),
                    data, hora, m.local() == null ? null : m.local().replace("%B", bairro),
                    portaVoz.nome(), portaVoz.cargo(), assessor.nome(), telefone(), m.publico().replace("%B", bairro),
                    materiais, sigilosa, sigilosa ? (data != null ? data : calendario.somarDiasUteis(envio, 5)) : null, null);
        }

        // ---- ciclo de vida -------------------------------------------------------------------

        private void viver(Plano plano) {
            CatalogoDemo.Modelo m = plano.modelo();
            boolean sigilosa = m.secretariaId() == 3 && rnd.nextDouble() < 0.15;
            PautaRequest pedido = montarPedido(m, plano.criada(), null, sigilosa, null);
            UsuarioAtual autor = assessorPorSecretaria.get(m.secretariaId());
            UsuarioAtual editor = editores.get(rnd.nextInt(editores.size()));

            relogio.ajustar(plano.criada());
            UUID id = servico.criar(pedido, autor);
            Instant t = plano.criada();

            if (plano.destino() == Destino.CANCELAR) {
                if (!agir(t = depois(t, 2, 20))) return;
                servico.cancelar(id, new Requests.Cancelamento("A ação foi adiada; reenviaremos quando a nova data for definida."), autor);
                return;
            }

            if (!agir(t = depois(t, atrasoTriagem()))) return;
            if (rnd.nextDouble() < 0.65) {
                servico.iniciarAnalise(id, editor);
                if (!agir(t = depois(t, 0.3, 5))) return;
            }

            boolean pergunta = plano.destino() == Destino.PERGUNTAR_E_PUBLICAR
                    || plano.destino() == Destino.PERGUNTAR_E_ARQUIVAR || plano.destino() == Destino.SEM_RETORNO;
            if (pergunta) {
                int i = rnd.nextInt(CatalogoDemo.PERGUNTAS.size());
                servico.perguntar(id, new Requests.Texto(CatalogoDemo.PERGUNTAS.get(i)), editor);
                if (plano.destino() == Destino.SEM_RETORNO) {
                    if (!agir(t = depois(t, 72, 90))) return;
                    servico.arquivar(id, new Requests.Arquivamento(MotivoArquivamento.SEM_RETORNO,
                            "Sem resposta após 3 dias úteis. Se a pauta continuar válida, é só reenviar."), editor);
                    return;
                }
                if (!agir(t = depois(t, 1, 30))) return;
                servico.responder(id, new Requests.Texto(CatalogoDemo.RESPOSTAS.get(i)), autor);
                if (!agir(t = depois(t, 0.5, 12))) return;
            }

            if (plano.destino() == Destino.ARQUIVAR || plano.destino() == Destino.PERGUNTAR_E_ARQUIVAR) {
                var motivo = CatalogoDemo.MOTIVOS.get(rnd.nextInt(CatalogoDemo.MOTIVOS.size()));
                servico.arquivar(id, new Requests.Arquivamento(motivo.categoria(), motivo.texto()), editor);
                return;
            }

            UsuarioAtual jornalista = jornalistas.get(rnd.nextInt(jornalistas.size()));
            servico.aprovar(id, new Requests.Aprovacao(jornalista.id(),
                    CatalogoDemo.ORIENTACOES.get(rnd.nextInt(CatalogoDemo.ORIENTACOES.size()))), editor);

            Instant publicacao = depois(t, 4, 40);
            if (pedido.tipo() == TipoPauta.EVENTO) {
                publicacao = maisTarde(publicacao, noHorario(pedido.dataEvento(), 12 + rnd.nextInt(6)));
            }
            if (pedido.embargoAte() != null) {
                publicacao = maisTarde(publicacao, noHorario(pedido.embargoAte(), 10 + rnd.nextInt(4)));
            }
            if (!agir(publicacao)) return;
            servico.publicar(id, new Requests.Publicacao(link(pedido.titulo())), rnd.nextDouble() < 0.7 ? jornalista : editor);
        }

        /**
         * Pautas montadas a dedo para a apresentação: cada persona encontra algo para fazer
         * assim que entra (pergunta pendente, embargo, choque de agenda, prazo estourado...).
         */
        private void vitrine() {
            UsuarioAtual marina = porChave.get("marina.saude");
            UsuarioAtual carlos = porChave.get("carlos.obras");
            UsuarioAtual ricardo = porChave.get("ricardo.secom");
            UsuarioAtual helena = porChave.get("helena.secom");
            UsuarioAtual paula = porChave.get("paula.secom");
            UsuarioAtual cultura = assessorPorSecretaria.get(6);
            UsuarioAtual esporte = assessorPorSecretaria.get(7);
            UsuarioAtual ambiente = assessorPorSecretaria.get(4);
            UsuarioAtual educacao = assessorPorSecretaria.get(2);

            // 1. Saúde: a Secom fez uma pergunta e aguarda a Marina.
            Instant t = antes(26);
            UUID aguardando = criar(modelo("Mutirão de mamografias"), marina, t, 9, false, null);
            relogio.ajustar(t.plus(Duration.ofHours(2)));
            servico.iniciarAnalise(aguardando, ricardo);
            relogio.ajustar(t.plus(Duration.ofHours(3)));
            servico.perguntar(aguardando, new Requests.Texto(
                    "O horário informado é de início da cerimônia ou de abertura ao público? E a carreta atende quem não mora no bairro?"), ricardo);

            // 2. Saúde: matéria publicada ontem, com link para compartilhar.
            t = antes(50);
            UUID publicada = criar(modelo("Vacinação contra a gripe"), marina, t, null, false, null);
            relogio.ajustar(t.plus(Duration.ofHours(3)));
            servico.aprovar(publicada, new Requests.Aprovacao(paula.id(), "Abrir com o serviço: onde e quando vacinar."), helena);
            relogio.ajustar(t.plus(Duration.ofHours(22)));
            servico.publicar(publicada, new Requests.Publicacao(link("Vacinação contra a gripe começa na segunda-feira")), paula);

            // 3. Saúde: em produção com a Paula.
            t = antes(20);
            UUID producao = criar(modelo("Inauguração da UBS"), marina, t, 8, false, null);
            relogio.ajustar(t.plus(Duration.ofHours(4)));
            servico.aprovar(producao, new Requests.Aprovacao(paula.id(), "Cobertura no local com foto e vídeo vertical para as redes."), ricardo);

            // 4. Obras: pauta sigilosa sob embargo, em produção com a Paula.
            t = antes(30);
            UUID sigilosa = criar(modelo("Início das obras da ponte"), carlos, t, 7, true, null);
            relogio.ajustar(t.plus(Duration.ofHours(5)));
            servico.aprovar(sigilosa, new Requests.Aprovacao(paula.id(), "Sigilosa: não divulgar antes da data do anúncio."), ricardo);

            // 5. Choque de agenda: Cultura e Esporte com eventos no mesmo dia.
            LocalDate diaDoChoque = calendario.somarDiasUteis(LocalDate.ofInstant(agoraReal, FUSO), 8);
            criar(modelo("Festival de Inverno"), cultura, antes(6), null, false, diaDoChoque);
            UUID corrida = criar(modelo("Corrida Rústica"), esporte, antes(4), null, false, diaDoChoque);
            relogio.ajustar(antes(1));
            servico.iniciarAnalise(corrida, helena);

            // 6. Prazo da Secom estourado (ninguém olhou em 3 dias úteis) e outro perto de vencer.
            criar(modelo("Plantio de 500 mudas"), ambiente, antes(60), 12, false, null);
            criar(modelo("Feira de Ciências"), educacao, antes(30), 10, false, null);

            // 7. Evento novo enviado em cima da hora (fora do prazo de 5 dias úteis).
            criar(modelo("Mutirão do CadÚnico"), assessorPorSecretaria.get(5), antes(2), 2, false, null);
        }

        private UUID criar(CatalogoDemo.Modelo m, UsuarioAtual autor, Instant quando, Integer antecedencia,
                           boolean sigilosa, LocalDate dataForcada) {
            relogio.ajustar(quando);
            return servico.criar(montarPedido(m, quando, antecedencia, sigilosa, dataForcada), autor);
        }

        private CatalogoDemo.Modelo modelo(String inicioTitulo) {
            return CatalogoDemo.MODELOS.stream().filter(m -> m.titulo().startsWith(inicioTitulo)).findFirst().orElseThrow();
        }

        /** Mantém só o recente: notificações antigas somem e as de mais de um dia ficam lidas. */
        private void arrumarNotificacoes() {
            jdbc.sql("DELETE FROM notificacoes WHERE criada_em < ?").param(agoraReal.minus(Duration.ofDays(7)).atZone(FUSO).toOffsetDateTime()).update();
            jdbc.sql("UPDATE notificacoes SET lida = true WHERE criada_em < ?").param(agoraReal.minus(Duration.ofDays(1)).atZone(FUSO).toOffsetDateTime()).update();
        }

        // ---- tempo ---------------------------------------------------------------------------

        /** Ajusta o relógio para {@code t} se o momento já chegou; senão a pauta para onde está. */
        private boolean agir(Instant t) {
            if (t.isAfter(agoraReal)) {
                return false;
            }
            relogio.ajustar(t);
            return true;
        }

        private double atrasoTriagem() {
            double r = rnd.nextDouble();
            if (r < 0.75) return 1 + rnd.nextDouble() * 21;
            if (r < 0.92) return 22 + rnd.nextDouble() * 24;
            return 46 + rnd.nextDouble() * 34;
        }

        private Instant depois(Instant t, double minHoras, double maxHoras) {
            return depois(t, minHoras + rnd.nextDouble() * (maxHoras - minHoras));
        }

        /** Soma horas úteis e acomoda o resultado no expediente (8h–19h). */
        private Instant depois(Instant t, double horas) {
            Instant bruto = calendario.somarTempoUtil(t, Duration.ofMinutes(Math.round(horas * 60)));
            ZonedDateTime z = bruto.atZone(FUSO);
            LocalDate dia = z.toLocalDate();
            if (calendario.ehDiaUtil(dia) && z.getHour() >= 8 && z.getHour() < 19) {
                return bruto;
            }
            if (!calendario.ehDiaUtil(dia) || z.getHour() >= 19) {
                dia = calendario.somarDiasUteis(dia, 1);
            }
            return dia.atTime(8, 0).plusMinutes(rnd.nextInt(90)).atZone(FUSO).toInstant(); // 8h00–9h29
        }

        /** Volta {@code horas} de tempo útil a partir de agora. */
        private Instant antes(double horas) {
            Duration alvo = Duration.ofMinutes(Math.round(horas * 60));
            Instant t = agoraReal;
            while (calendario.tempoUtil(t, agoraReal).compareTo(alvo) < 0) {
                t = t.minus(Duration.ofMinutes(30));
            }
            return t;
        }

        private Instant noHorario(LocalDate data, int hora) {
            return data.atTime(hora, rnd.nextInt(60)).atZone(FUSO).toInstant();
        }

        private static Instant maisTarde(Instant a, Instant b) {
            return a.isAfter(b) ? a : b;
        }

        // ---- textos ----------------------------------------------------------------------------

        private String telefone() {
            return "(15) 9%04d-%04d".formatted(1000 + rnd.nextInt(9000), rnd.nextInt(10000));
        }

        private static String link(String titulo) {
            return "https://lagoaserena.example/noticias/" + slug(titulo);
        }

        private static String slug(String texto) {
            String semAcento = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
            return semAcento.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        }
    }
}
