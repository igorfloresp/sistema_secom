package br.gov.lagoaserena.pautas.pauta;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import br.gov.lagoaserena.pautas.dominio.AcaoPauta;
import br.gov.lagoaserena.pautas.dominio.CalendarioUteis;
import br.gov.lagoaserena.pautas.dominio.MotivoArquivamento;
import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.RegraNegocioException;
import br.gov.lagoaserena.pautas.dominio.RelogioSla;
import br.gov.lagoaserena.pautas.dominio.StatusPauta;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;
import br.gov.lagoaserena.pautas.dominio.ValidadorConteudo;
import br.gov.lagoaserena.pautas.erro.ConflitoException;
import br.gov.lagoaserena.pautas.erro.NaoEncontradoException;
import br.gov.lagoaserena.pautas.notificacao.NotificacaoService;
import br.gov.lagoaserena.pautas.pauta.PautaRepository.PautaLinha;
import br.gov.lagoaserena.pautas.pauta.dto.PautaRequest;
import br.gov.lagoaserena.pautas.pauta.dto.Requests;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.PautaDetalhe;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.PautaResumo;
import br.gov.lagoaserena.pautas.pauta.dto.Respostas.Pessoa;
import br.gov.lagoaserena.pautas.secretaria.SecretariaRepository;
import br.gov.lagoaserena.pautas.usuario.Perfil;
import br.gov.lagoaserena.pautas.usuario.PerfilRepository;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Regras do fluxo de uma pauta, da sugestão da secretaria à matéria publicada. */
@Service
public class PautaService {

    public static final int ANTECEDENCIA_MINIMA_DIAS_UTEIS = 5;

    private static final Map<StatusPauta, String> ROTULO_STATUS = Map.of(
            StatusPauta.NOVA, "Nova",
            StatusPauta.EM_ANALISE, "Em análise",
            StatusPauta.AGUARDANDO_SECRETARIA, "Aguardando a secretaria",
            StatusPauta.EM_PRODUCAO, "Em produção",
            StatusPauta.PUBLICADA, "Publicada",
            StatusPauta.ARQUIVADA, "Arquivada");

    private static final Map<MotivoArquivamento, String> ROTULO_MOTIVO = Map.of(
            MotivoArquivamento.FORA_DO_ESCOPO, "fora do escopo da Secom",
            MotivoArquivamento.DUPLICADA, "pauta duplicada",
            MotivoArquivamento.SEM_RETORNO, "sem retorno da secretaria",
            MotivoArquivamento.INFORMACAO_INSUFICIENTE, "informação insuficiente",
            MotivoArquivamento.CANCELADA_PELA_SECRETARIA, "cancelada pela secretaria",
            MotivoArquivamento.OUTRO, "outro motivo");

    private final PautaRepository repo;
    private final PerfilRepository perfis;
    private final SecretariaRepository secretarias;
    private final NotificacaoService notificacoes;
    private final CalendarioUteis calendario;
    private final RelogioSla relogioSla;
    private final Clock clock;

    public PautaService(PautaRepository repo, PerfilRepository perfis, SecretariaRepository secretarias,
                        NotificacaoService notificacoes, CalendarioUteis calendario, RelogioSla relogioSla, Clock clock) {
        this.repo = repo;
        this.perfis = perfis;
        this.secretarias = secretarias;
        this.notificacoes = notificacoes;
        this.calendario = calendario;
        this.relogioSla = relogioSla;
        this.clock = clock;
    }

    // ---- consultas --------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Respostas.Pagina<PautaResumo> listar(PautaRepository.Filtro filtro, UsuarioAtual u) {
        var pagina = repo.listar(filtro, u);
        Instant agora = clock.instant();
        List<PautaResumo> itens = pagina.itens().stream().map(l -> resumir(l, u, agora)).toList();
        return new Respostas.Pagina<>(itens, pagina.total(), filtro.pagina(), filtro.tamanho());
    }

    @Transactional(readOnly = true)
    public PautaDetalhe detalhar(UUID id, UsuarioAtual u) {
        PautaLinha linha = repo.buscarLinha(id).filter(l -> podeVer(l.pauta(), u))
                .orElseThrow(() -> new NaoEncontradoException("Pauta não encontrada."));
        Pauta p = linha.pauta();
        Instant agora = clock.instant();
        boolean secom = u.ehSecom();

        var mensagens = repo.mensagens(id, secom).stream()
                .map(m -> new Respostas.Mensagem(m.id(), new Pessoa(m.autorId(), m.autorNome()), m.autorPapel(),
                        m.tipo(), m.texto(), m.criadaEm()))
                .toList();
        var eventos = repo.eventos(id, secom).stream()
                .map(e -> new Respostas.Evento(e.id(), e.atorId() == null ? null : new Pessoa(e.atorId(), e.atorNome()),
                        e.tipo(), e.descricao(), e.interno(), e.criadoEm()))
                .toList();
        List<PautaResumo> conflitos = u.papel().decide()
                ? repo.conflitosDe(p).stream().map(l -> resumir(l, u, agora)).toList()
                : List.of();

        long aguardando = p.aguardandoSeg();
        if (p.aguardandoDesde() != null) {
            aguardando += calendario.tempoUtil(p.aguardandoDesde().toInstant(), agora).toSeconds();
        }

        return new PautaDetalhe(
                resumir(linha, u, agora),
                p.descricao(),
                p.portaVozNome(),
                p.portaVozCargo(),
                p.contatoNome(),
                p.contatoTelefone(),
                p.publicoAlvo(),
                p.materiais(),
                new Pessoa(p.autorId(), linha.autorNome()),
                p.editorId() == null ? null : new Pessoa(p.editorId(), linha.editorNome()),
                p.orientacaoEditorial(),
                p.motivoCategoria(),
                p.motivoArquivamento(),
                p.respondidaEm(),
                aguardando,
                mensagens,
                eventos,
                acoesDisponiveis(p, u),
                conflitos,
                p.versao());
    }

    // ---- ações da secretaria ----------------------------------------------------------------

    @Transactional
    public UUID criar(PautaRequest bruto, UsuarioAtual u) {
        if (u.papel() != Papel.SECRETARIA) {
            throw new AccessDeniedException("Só secretarias sugerem pautas");
        }
        PautaRequest r = normalizar(bruto);
        Instant agora = clock.instant();
        LocalDate hoje = LocalDate.ofInstant(agora, CalendarioUteis.FUSO);
        validar(r, hoje, true);

        Map<String, Object> campos = camposDoFormulario(r, hoje);
        campos.put("secretaria_id", u.secretariaId());
        campos.put("autor_id", u.id());
        campos.put("status", StatusPauta.NOVA.name());
        campos.put("criada_em", utc(agora));
        campos.put("sla_rodando_desde", utc(agora));
        Pauta p = repo.inserir(campos);

        String sigla = secretarias.buscar(u.secretariaId()).sigla();
        repo.registrarEvento(p.id(), u.id(), "CRIADA",
                p.foraDoPrazo()
                        ? "Pauta enviada com %d dia(s) útil(eis) de antecedência (mínimo: %d)".formatted(p.antecedenciaDiasUteis(), ANTECEDENCIA_MINIMA_DIAS_UTEIS)
                        : "Pauta enviada pela secretaria",
                false, momento());
        notificacoes.notificar(idsDecisores(), u.id(), p.id(), "Nova pauta · " + sigla, p.titulo());
        return p.id();
    }

    @Transactional
    public void editar(UUID id, PautaRequest bruto, UsuarioAtual u) {
        Pauta p = carregarParaAcao(id, u, AcaoPauta.EDITAR);
        if (bruto.versao() == null || bruto.versao() != p.versao()) {
            throw new ConflitoException("A pauta mudou depois que você a abriu. Recarregue a página para ver a versão atual.");
        }
        PautaRequest r = normalizar(bruto);
        LocalDate envio = p.criadaEm().atZoneSameInstant(CalendarioUteis.FUSO).toLocalDate();
        validar(r, LocalDate.now(clock), false);

        List<String> alterados = camposAlterados(p, r);
        if (alterados.isEmpty()) {
            return;
        }
        repo.atualizar(id, camposDoFormulario(r, envio), null, momento());
        repo.registrarEvento(id, u.id(), "EDITADA", "Dados atualizados: " + String.join(", ", alterados), false, momento());
        notificacoes.notificar(destinoSecom(p), u.id(), id, "Pauta atualizada pela secretaria", p.titulo());
    }

    @Transactional
    public void responder(UUID id, Requests.Texto req, UsuarioAtual u) {
        Pauta p = carregarParaAcao(id, u, AcaoPauta.RESPONDER);
        Instant agora = clock.instant();
        String texto = validarTexto(req.texto());

        Map<String, Object> campos = camposSla(relogioSla.retomar(p.estadoSla(), agora));
        campos.putAll(encerrarEspera(p, agora));
        campos.put("status", StatusPauta.EM_ANALISE.name());
        repo.atualizar(id, campos, null, momento());
        repo.inserirMensagem(id, u.id(), "RESPOSTA", texto, momento());
        repo.registrarEvento(id, u.id(), "RESPOSTA", "A secretaria respondeu e a pauta voltou para análise", false, momento());
        notificacoes.notificar(destinoSecom(p), u.id(), id, "Secretaria respondeu", p.titulo());
    }

    @Transactional
    public void cancelar(UUID id, Requests.Cancelamento req, UsuarioAtual u) {
        Pauta p = carregarParaAcao(id, u, AcaoPauta.CANCELAR);
        Instant agora = clock.instant();
        String motivo = textoOuNulo(req.motivo());

        Map<String, Object> campos = camposSla(relogioSla.descartar(p.estadoSla(), agora));
        campos.putAll(encerrarEspera(p, agora));
        campos.put("status", StatusPauta.ARQUIVADA.name());
        campos.put("motivo_categoria", MotivoArquivamento.CANCELADA_PELA_SECRETARIA.name());
        campos.put("motivo_arquivamento", motivo == null ? "Cancelada pela secretaria." : motivo);
        campos.put("arquivada_em", utc(agora));
        repo.atualizar(id, campos, null, momento());
        repo.registrarEvento(id, u.id(), "CANCELADA", "Pauta cancelada pela secretaria", false, momento());
        notificacoes.notificar(destinoSecom(p), u.id(), id, "Pauta cancelada pela secretaria", p.titulo());
    }

    // ---- ações da Secom -----------------------------------------------------------------------

    @Transactional
    public void iniciarAnalise(UUID id, UsuarioAtual u) {
        Pauta p = carregarParaAcao(id, u, AcaoPauta.INICIAR_ANALISE);
        repo.atualizar(id, mapa("status", StatusPauta.EM_ANALISE.name(), "editor_id", u.id()), null, momento());
        repo.registrarEvento(id, u.id(), "ANALISE_INICIADA", u.nome() + " começou a análise", false, momento());
        notificacoes.notificar(idsDaSecretaria(p), u.id(), id, "Sua pauta está em análise", p.titulo());
    }

    @Transactional
    public void perguntar(UUID id, Requests.Texto req, UsuarioAtual u) {
        Pauta p = carregarParaAcao(id, u, AcaoPauta.PERGUNTAR);
        Instant agora = clock.instant();
        String texto = validarTexto(req.texto());

        Map<String, Object> campos = camposSla(relogioSla.pausar(p.estadoSla(), agora));
        campos.put("status", StatusPauta.AGUARDANDO_SECRETARIA.name());
        campos.put("editor_id", p.editorId() == null ? u.id() : p.editorId());
        if (p.aguardandoDesde() == null) {
            campos.put("aguardando_desde", utc(agora));
        }
        repo.atualizar(id, campos, null, momento());
        repo.inserirMensagem(id, u.id(), "PERGUNTA", texto, momento());
        repo.registrarEvento(id, u.id(), "PERGUNTA", "A Secom pediu mais informações (prazo da Secom pausado)", false, momento());
        notificacoes.notificar(idsDaSecretaria(p), u.id(), id, "A Secom precisa de mais informações",
                p.titulo() + ": " + resumirTexto(texto));
    }

    @Transactional
    public void aprovar(UUID id, Requests.Aprovacao req, UsuarioAtual u) {
        Pauta p = carregarParaAcao(id, u, AcaoPauta.APROVAR);
        Perfil jornalista = jornalistaAtivo(req.jornalistaId());
        Instant agora = clock.instant();

        Map<String, Object> campos = camposSla(relogioSla.encerrar(p.estadoSla(), agora));
        campos.put("status", StatusPauta.EM_PRODUCAO.name());
        campos.put("jornalista_id", jornalista.id());
        campos.put("editor_id", p.editorId() == null ? u.id() : p.editorId());
        campos.put("orientacao_editorial", textoOuNulo(req.orientacao()));
        campos.put("aprovada_em", utc(agora));
        repo.atualizar(id, campos, null, momento());
        repo.registrarEvento(id, u.id(), "APROVADA", "Pauta aprovada e atribuída a " + jornalista.nome(), false, momento());
        notificacoes.notificar(idsDaSecretaria(p), u.id(), id, "Sua pauta foi aprovada",
                p.titulo() + " está em produção com " + jornalista.nome() + ".");
        notificacoes.notificar(List.of(jornalista.id()), u.id(), id, "Nova pauta para você", p.titulo());
    }

    @Transactional
    public void reatribuir(UUID id, Requests.Atribuicao req, UsuarioAtual u) {
        Pauta p = carregarParaAcao(id, u, AcaoPauta.REATRIBUIR);
        Perfil jornalista = jornalistaAtivo(req.jornalistaId());
        if (jornalista.id().equals(p.jornalistaId())) {
            return;
        }
        repo.atualizar(id, mapa("jornalista_id", jornalista.id()), null, momento());
        repo.registrarEvento(id, u.id(), "REATRIBUIDA", "Pauta reatribuída a " + jornalista.nome(), false, momento());
        notificacoes.notificar(List.of(jornalista.id()), u.id(), id, "Nova pauta para você", p.titulo());
        notificacoes.notificar(List.of(p.jornalistaId()), u.id(), id, "Pauta reatribuída", p.titulo() + " passou para " + jornalista.nome() + ".");
    }

    @Transactional
    public void publicar(UUID id, Requests.Publicacao req, UsuarioAtual u) {
        Pauta p = carregarParaAcao(id, u, AcaoPauta.PUBLICAR);
        Instant agora = clock.instant();
        LocalDate hoje = LocalDate.ofInstant(agora, CalendarioUteis.FUSO);
        if (p.embargoAte() != null && hoje.isBefore(p.embargoAte())) {
            throw new RegraNegocioException("Pauta sob embargo: só pode ser publicada a partir de %s."
                    .formatted(p.embargoAte().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))));
        }
        String link = validarLink(req.link());

        repo.atualizar(id, mapa("status", StatusPauta.PUBLICADA.name(), "link_publicacao", link,
                "publicada_em", utc(agora)), null, momento());
        repo.registrarEvento(id, u.id(), "PUBLICADA", "Matéria publicada", false, momento());
        notificacoes.notificar(idsDaSecretaria(p), u.id(), id, "Matéria publicada!",
                p.titulo() + " — o link já está disponível para compartilhar.");
        notificacoes.notificar(destinoSecom(p), u.id(), id, "Matéria publicada", p.titulo());
    }

    @Transactional
    public void arquivar(UUID id, Requests.Arquivamento req, UsuarioAtual u) {
        Pauta p = carregarParaAcao(id, u, AcaoPauta.ARQUIVAR);
        if (req.categoria() == MotivoArquivamento.CANCELADA_PELA_SECRETARIA) {
            throw new RegraNegocioException("Esse motivo é reservado ao cancelamento feito pela própria secretaria.");
        }
        Instant agora = clock.instant();
        String motivo = validarTexto(req.motivo());

        Map<String, Object> campos = camposSla(relogioSla.encerrar(p.estadoSla(), agora));
        campos.putAll(encerrarEspera(p, agora));
        campos.put("status", StatusPauta.ARQUIVADA.name());
        campos.put("editor_id", p.editorId() == null ? u.id() : p.editorId());
        campos.put("motivo_categoria", req.categoria().name());
        campos.put("motivo_arquivamento", motivo);
        campos.put("arquivada_em", utc(agora));
        repo.atualizar(id, campos, null, momento());
        repo.registrarEvento(id, u.id(), "ARQUIVADA", "Pauta arquivada: " + ROTULO_MOTIVO.get(req.categoria()), false, momento());
        notificacoes.notificar(idsDaSecretaria(p), u.id(), id, "Pauta não seguiu adiante", p.titulo() + ": " + resumirTexto(motivo));
    }

    @Transactional
    public void anotar(UUID id, Requests.Texto req, UsuarioAtual u) {
        Pauta p = carregarParaAcao(id, u, AcaoPauta.ANOTAR);
        repo.inserirMensagem(id, u.id(), "NOTA_INTERNA", validarTexto(req.texto()), momento());
        repo.registrarEvento(id, u.id(), "NOTA", u.nome() + " adicionou uma nota interna", true, momento());
        List<UUID> destino = new ArrayList<>();
        destino.add(p.jornalistaId());
        destino.add(p.editorId());
        notificacoes.notificar(destino, u.id(), id, "Nova nota interna", p.titulo());
    }

    @Transactional(readOnly = true)
    public List<Respostas.Jornalista> jornalistas() {
        var carga = repo.cargaPorJornalista();
        var publicadas = repo.publicadasPorJornalistaDesde(OffsetDateTime.now(clock).minusDays(30));
        return perfis.listarPorPapel(Papel.JORNALISTA).stream()
                .map(j -> new Respostas.Jornalista(j.id(), j.nome(), j.cargo(),
                        carga.getOrDefault(j.id(), 0), publicadas.getOrDefault(j.id(), 0)))
                .toList();
    }

    // ---- regras de acesso ----------------------------------------------------------------------

    static boolean podeVer(Pauta p, UsuarioAtual u) {
        return switch (u.papel()) {
            case EDITOR, GESTOR -> true;
            case SECRETARIA -> Objects.equals(p.secretariaId(), u.secretariaId());
            case JORNALISTA -> u.id().equals(p.jornalistaId());
        };
    }

    static Set<AcaoPauta> acoesDisponiveis(Pauta p, UsuarioAtual u) {
        Set<AcaoPauta> acoes = EnumSet.copyOf(AcaoPauta.disponiveis(p.status(), u.papel()));
        acoes.removeIf(a -> !podeVer(p, u));
        return acoes;
    }

    private Pauta carregarParaAcao(UUID id, UsuarioAtual u, AcaoPauta acao) {
        Pauta p = repo.buscarParaAtualizar(id).filter(x -> podeVer(x, u))
                .orElseThrow(() -> new NaoEncontradoException("Pauta não encontrada."));
        if (!acao.permitidaPara(u.papel())) {
            throw new AccessDeniedException("Ação não permitida para o perfil");
        }
        if (!acao.permitidaEm(p.status())) {
            throw new RegraNegocioException("Essa ação não está disponível para uma pauta com status \"%s\". Atualize a página."
                    .formatted(ROTULO_STATUS.get(p.status())));
        }
        return p;
    }

    // ---- validação e montagem ------------------------------------------------------------------

    private void validar(PautaRequest r, LocalDate hoje, boolean nova) {
        List<String> erros = new ArrayList<>();

        Map<String, String> textos = new LinkedHashMap<>();
        textos.put("Título", r.titulo());
        textos.put("Descrição", r.descricao());
        textos.put("Local", r.local());
        textos.put("Porta-voz", r.portaVozNome());
        textos.put("Cargo do porta-voz", r.portaVozCargo());
        textos.put("Contato", r.contatoNome());
        textos.put("Telefone", r.contatoTelefone());
        textos.put("Público-alvo", r.publicoAlvo());
        textos.put("Materiais", r.materiais());
        textos.forEach((campo, valor) -> {
            List<String> marcadores = ValidadorConteudo.marcadoresPendentes(valor);
            if (!marcadores.isEmpty()) {
                erros.add("%s ainda tem campo do modelo sem preencher: %s".formatted(campo, String.join(", ", marcadores)));
            }
        });

        if (!ValidadorConteudo.telefoneValido(r.contatoTelefone())) {
            erros.add("Telefone do contato inválido: use DDD + número, ex.: (11) 98765-4321");
        }
        // O básico de toda pauta: data, local, porta-voz e telefone (os dois últimos já
        // são obrigatórios no DTO). Para eventos, também o horário.
        boolean evento = r.tipo() == TipoPauta.EVENTO;
        if (r.dataEvento() == null) {
            erros.add(evento ? "Informe a data do evento" : "Informe a data (quando acontece ou começa a valer)");
        }
        if (evento && r.horaEvento() == null) {
            erros.add("Informe o horário do evento");
        }
        if (r.local() == null) {
            erros.add(evento ? "Informe o local do evento" : "Informe o local ou a abrangência (ex.: toda a cidade, bairro Centro)");
        }
        if (nova && r.dataEvento() != null && r.dataEvento().isBefore(hoje)) {
            erros.add("A data informada já passou");
        }
        if (r.sigilosa()) {
            if (r.embargoAte() == null) {
                erros.add("Informe até quando a pauta é sigilosa");
            } else if (nova && r.embargoAte().isBefore(hoje)) {
                erros.add("A data do embargo já passou");
            }
        }
        if (!erros.isEmpty()) {
            throw new RegraNegocioException(String.join(" · ", erros));
        }
    }

    /** Colunas vindas do formulário, com a antecedência calculada a partir da data de envio. */
    private Map<String, Object> camposDoFormulario(PautaRequest r, LocalDate envio) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("tipo", r.tipo().name());
        c.put("titulo", r.titulo());
        c.put("descricao", r.descricao());
        c.put("data_evento", r.dataEvento());
        c.put("hora_evento", r.horaEvento());
        c.put("local", r.local());
        c.put("porta_voz_nome", r.portaVozNome());
        c.put("porta_voz_cargo", r.portaVozCargo());
        c.put("contato_nome", r.contatoNome());
        c.put("contato_telefone", ValidadorConteudo.formatarTelefone(r.contatoTelefone()));
        c.put("publico_alvo", r.publicoAlvo());
        c.put("materiais", r.materiais());
        c.put("sigilosa", r.sigilosa());
        c.put("embargo_ate", r.sigilosa() ? r.embargoAte() : null);
        Integer antecedencia = null;
        boolean foraDoPrazo = false;
        if (r.tipo().exigeAntecedencia() && r.dataEvento() != null) {
            antecedencia = calendario.diasUteisEntre(envio, r.dataEvento());
            foraDoPrazo = antecedencia < ANTECEDENCIA_MINIMA_DIAS_UTEIS;
        }
        c.put("antecedencia_dias_uteis", antecedencia);
        c.put("fora_do_prazo", foraDoPrazo);
        return c;
    }

    private static List<String> camposAlterados(Pauta p, PautaRequest r) {
        List<String> alterados = new ArrayList<>();
        if (p.tipo() != r.tipo()) alterados.add("tipo");
        if (!Objects.equals(p.titulo(), r.titulo())) alterados.add("título");
        if (!Objects.equals(p.descricao(), r.descricao())) alterados.add("descrição");
        if (!Objects.equals(p.dataEvento(), r.dataEvento())) alterados.add("data");
        if (!Objects.equals(p.horaEvento(), r.horaEvento())) alterados.add("horário");
        if (!Objects.equals(p.local(), r.local())) alterados.add("local");
        if (!Objects.equals(p.portaVozNome(), r.portaVozNome()) || !Objects.equals(p.portaVozCargo(), r.portaVozCargo())) alterados.add("porta-voz");
        if (!Objects.equals(p.contatoNome(), r.contatoNome())
                || !Objects.equals(p.contatoTelefone(), ValidadorConteudo.formatarTelefone(r.contatoTelefone()))) alterados.add("contato");
        if (!Objects.equals(p.publicoAlvo(), r.publicoAlvo())) alterados.add("público-alvo");
        if (!Objects.equals(p.materiais(), r.materiais())) alterados.add("materiais");
        if (p.sigilosa() != r.sigilosa() || !Objects.equals(p.embargoAte(), r.sigilosa() ? r.embargoAte() : null)) alterados.add("sigilo");
        return alterados;
    }

    private static PautaRequest normalizar(PautaRequest r) {
        return new PautaRequest(r.tipo(), textoOuNulo(r.titulo()), textoOuNulo(r.descricao()), r.dataEvento(),
                r.horaEvento(), textoOuNulo(r.local()), textoOuNulo(r.portaVozNome()), textoOuNulo(r.portaVozCargo()),
                textoOuNulo(r.contatoNome()), textoOuNulo(r.contatoTelefone()), textoOuNulo(r.publicoAlvo()),
                textoOuNulo(r.materiais()), r.sigilosa(), r.embargoAte(), r.versao());
    }

    private static String validarTexto(String texto) {
        String t = textoOuNulo(texto);
        if (t == null) {
            throw new RegraNegocioException("Escreva a mensagem.");
        }
        return t;
    }

    static String validarLink(String link) {
        try {
            URI uri = URI.create(link.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || !uri.getHost().contains(".")) {
                throw new IllegalArgumentException();
            }
            return uri.toString();
        } catch (IllegalArgumentException e) {
            throw new RegraNegocioException("Link inválido. Use o endereço completo da matéria, começando com https://");
        }
    }

    private Perfil jornalistaAtivo(UUID id) {
        return perfis.buscarAtivo(id).filter(j -> j.papel() == Papel.JORNALISTA)
                .orElseThrow(() -> new RegraNegocioException("Jornalista não encontrado ou inativo."));
    }

    private Map<String, Object> encerrarEspera(Pauta p, Instant agora) {
        Map<String, Object> c = new HashMap<>();
        if (p.aguardandoDesde() != null) {
            long parado = calendario.tempoUtil(p.aguardandoDesde().toInstant(), agora).toSeconds();
            c.put("aguardando_seg", p.aguardandoSeg() + parado);
            c.put("aguardando_desde", null);
        }
        return c;
    }

    static Map<String, Object> camposSla(RelogioSla.Estado e) {
        Map<String, Object> c = new HashMap<>();
        c.put("sla_consumido_seg", e.consumidoSeg());
        c.put("sla_rodando_desde", utc(e.rodandoDesde()));
        c.put("respondida_em", utc(e.respondidaEm()));
        c.put("sla_cumprido", e.cumprido());
        return c;
    }

    public PautaResumo resumir(PautaLinha l, UsuarioAtual u, Instant agora) {
        Pauta p = l.pauta();
        return new PautaResumo(
                p.id(),
                p.protocolo(),
                p.titulo(),
                p.tipo(),
                p.status(),
                secretarias.buscar(p.secretariaId()),
                p.dataEvento(),
                p.horaEvento(),
                p.local(),
                p.criadaEm(),
                p.atualizadaEm(),
                relogioSla.situacao(p.estadoSla(), p.status(), agora),
                p.antecedenciaDiasUteis(),
                p.foraDoPrazo(),
                p.sigilosa(),
                p.embargoAte(),
                p.jornalistaId() == null ? null : new Pessoa(p.jornalistaId(), l.jornalistaNome()),
                p.linkPublicacao(),
                p.publicadaEm(),
                u.papel().decide() ? l.conflitos() : null);
    }

    private List<UUID> idsDecisores() {
        return perfis.listarDecisores().stream().map(Perfil::id).toList();
    }

    private List<UUID> idsDaSecretaria(Pauta p) {
        return perfis.listarDaSecretaria(p.secretariaId()).stream().map(Perfil::id).toList();
    }

    /** Quem na Secom deve saber: o editor responsável ou, se ninguém assumiu, todos os decisores. */
    private List<UUID> destinoSecom(Pauta p) {
        return p.editorId() != null ? List.of(p.editorId()) : idsDecisores();
    }

    private static String resumirTexto(String texto) {
        return texto.length() <= 140 ? texto : texto.substring(0, 137) + "...";
    }

    private static String textoOuNulo(String s) {
        if (s == null) return null;
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }

    private static OffsetDateTime utc(Instant i) {
        return i == null ? null : i.atOffset(ZoneOffset.UTC);
    }

    private OffsetDateTime momento() {
        return utc(clock.instant());
    }

    private static Map<String, Object> mapa(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }
}
