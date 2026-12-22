package br.gov.lagoaserena.pautas.equipe;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import br.gov.lagoaserena.pautas.config.AppProperties;
import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.RegraNegocioException;
import br.gov.lagoaserena.pautas.dominio.ValidadorConteudo;
import br.gov.lagoaserena.pautas.equipe.EquipeDtos.Credenciais;
import br.gov.lagoaserena.pautas.equipe.EquipeDtos.EdicaoMembro;
import br.gov.lagoaserena.pautas.equipe.EquipeDtos.Membro;
import br.gov.lagoaserena.pautas.equipe.EquipeDtos.NovoMembro;
import br.gov.lagoaserena.pautas.erro.NaoEncontradoException;
import br.gov.lagoaserena.pautas.secretaria.SecretariaRepository;
import br.gov.lagoaserena.pautas.usuario.PerfilRepository;
import br.gov.lagoaserena.pautas.usuario.SupabaseAuthCliente;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;

/**
 * Cadastro da equipe pela própria Secom.
 *
 * <p>Regras:
 * <ul>
 *   <li>Gestor cadastra e altera qualquer pessoa; editor, só assessorias e jornalistas.</li>
 *   <li>Ninguém desativa a si mesmo nem muda o próprio papel (evita ficar sem acesso).</li>
 *   <li>Quem é cadastrado recebe uma senha provisória e cria a própria no primeiro acesso.</li>
 *   <li>Desativar não apaga nada: a pessoa perde o acesso na hora (perfil inativo e senha
 *       trocada por uma aleatória que ninguém conhece), e o histórico das pautas continua com
 *       o nome dela. Não usamos o bloqueio ("ban") do Supabase de propósito: ele é conferido
 *       antes da senha, e quem soubesse só o e-mail descobriria que a conta existe.</li>
 *   <li>Reativar gera uma senha provisória nova, entregue como no cadastro.</li>
 *   <li>Com o modo demonstração ligado, as pessoas da demonstração ficam intocadas.</li>
 * </ul>
 */
@Service
public class EquipeService {

    private static final Logger log = LoggerFactory.getLogger(EquipeService.class);
    private static final String ALFABETO = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final EquipeRepository repo;
    private final PerfilRepository perfis;
    private final SecretariaRepository secretarias;
    private final SupabaseAuthCliente auth;
    private final AppProperties props;
    private final Clock relogio;

    public EquipeService(EquipeRepository repo, PerfilRepository perfis, SecretariaRepository secretarias,
                         SupabaseAuthCliente auth, AppProperties props, Clock relogio) {
        this.repo = repo;
        this.perfis = perfis;
        this.secretarias = secretarias;
        this.auth = auth;
        this.props = props;
        this.relogio = relogio;
    }

    public List<Membro> listar(UsuarioAtual ator) {
        return repo.listar().stream().map(l -> membro(l, ator)).toList();
    }

    public Credenciais criar(UsuarioAtual ator, NovoMembro novo) {
        exigirPodeCuidarDe(ator, novo.papel());
        String email = novo.email().trim().toLowerCase(Locale.ROOT);
        if (dominioDemonstracao(email)) {
            throw new RegraNegocioException("Este domínio é reservado às pessoas da demonstração. Use outro e-mail.");
        }
        if (repo.emailEmUso(email)) {
            throw new RegraNegocioException("Já existe uma pessoa cadastrada com o e-mail " + email + ".");
        }
        Integer secretariaId = secretariaDo(novo.papel(), novo.secretariaId());
        String telefone = telefone(novo.telefone());
        String nome = novo.nome().trim();
        exigirAuthConfigurado();

        String senha = senhaProvisoria();
        UUID id;
        try {
            // Quem já tinha login no Supabase (sem perfil aqui) é reaproveitado, com a senha nova.
            id = auth.usuariosPorEmail().get(email);
            if (id == null) {
                id = auth.criarUsuario(email, senha, nome);
            } else {
                auth.definirSenha(id, senha);
                auth.bloquear(id, false);
            }
        } catch (RestClientException e) {
            throw falhaNoLogin("cadastrar", e);
        }
        repo.inserir(id, nome, email, novo.papel(), secretariaId, texto(novo.cargo()), telefone);
        log.info("Equipe: {} cadastrou {} como {}", ator.id(), id, novo.papel());
        return new Credenciais(buscarMembro(id, ator), senha);
    }

    public Membro editar(UsuarioAtual ator, UUID id, EdicaoMembro edicao) {
        EquipeRepository.Linha atual = buscar(id);
        exigirNaoProtegido(atual);
        boolean eu = atual.id().equals(ator.id());
        if (eu && edicao.papel() != atual.papel()) {
            throw new RegraNegocioException("Você não pode mudar o seu próprio papel. Peça a outro gestor.");
        }
        if (!eu) {
            exigirPodeCuidarDe(ator, atual.papel());
            exigirPodeCuidarDe(ator, edicao.papel());
        }
        Integer secretariaId = secretariaDo(edicao.papel(), edicao.secretariaId());
        if (eu && !java.util.Objects.equals(secretariaId, atual.secretariaId())) {
            throw new RegraNegocioException("Você não pode mudar a sua própria secretaria. Peça à Secom.");
        }
        repo.atualizar(id, edicao.nome().trim(), edicao.papel(), secretariaId, texto(edicao.cargo()), telefone(edicao.telefone()));
        perfis.esquecer(id);
        return buscarMembro(id, ator);
    }

    public Credenciais novaSenhaProvisoria(UsuarioAtual ator, UUID id) {
        EquipeRepository.Linha alvo = buscarParaGerenciar(ator, id, "gerar uma senha provisória para si mesmo. Use \"Trocar senha\"");
        if (!alvo.ativo()) {
            throw new RegraNegocioException("Reative a pessoa antes de gerar uma senha nova.");
        }
        exigirAuthConfigurado();
        String senha = senhaProvisoria();
        try {
            auth.definirSenha(id, senha);
        } catch (RestClientException e) {
            throw falhaNoLogin("trocar a senha", e);
        }
        repo.marcarSenhaProvisoria(id, true);
        return new Credenciais(buscarMembro(id, ator), senha);
    }

    public Membro desativar(UsuarioAtual ator, UUID id) {
        EquipeRepository.Linha alvo = buscarParaGerenciar(ator, id, "desativar a si mesmo");
        if (alvo.ativo()) {
            if (auth.configurado()) { // sem Supabase (desenvolvimento local), o perfil inativo já barra o acesso
                try {
                    auth.definirSenha(id, senhaDescartavel());
                } catch (RestClientException e) {
                    throw falhaNoLogin("desativar", e);
                }
            }
            repo.definirAtivo(id, false, OffsetDateTime.now(relogio));
            repo.marcarSenhaProvisoria(id, false);
            perfis.esquecer(id);
            log.info("Equipe: {} desativou {}", ator.id(), id);
        }
        return buscarMembro(id, ator);
    }

    /** Devolve o acesso com uma senha provisória nova (a antiga foi descartada ao desativar). */
    public Credenciais reativar(UsuarioAtual ator, UUID id) {
        EquipeRepository.Linha alvo = buscarParaGerenciar(ator, id, "reativar a si mesmo");
        if (alvo.ativo()) {
            throw new RegraNegocioException("Esta pessoa já está ativa.");
        }
        exigirAuthConfigurado();
        String senha = senhaProvisoria();
        try {
            auth.definirSenha(id, senha);
            auth.bloquear(id, false); // limpa um bloqueio antigo, de antes desta regra
        } catch (RestClientException e) {
            throw falhaNoLogin("reativar", e);
        }
        repo.definirAtivo(id, true, null);
        repo.marcarSenhaProvisoria(id, true);
        perfis.esquecer(id);
        log.info("Equipe: {} reativou {}", ator.id(), id);
        return new Credenciais(buscarMembro(id, ator), senha);
    }

    /** A própria pessoa cria a senha dela (obrigatório depois de uma senha provisória). */
    public void trocarPropriaSenha(UsuarioAtual u, String senha) {
        if (dominioDemonstracao(u.email())) {
            throw new RegraNegocioException("Na demonstração, a senha das personas é fixa. Cadastre uma pessoa nova na tela Equipe para testar.");
        }
        if (senha.chars().distinct().count() < 4) {
            throw new RegraNegocioException("Essa senha é fácil demais de adivinhar. Misture letras, números ou símbolos.");
        }
        exigirAuthConfigurado();
        try {
            auth.definirSenha(u.id(), senha);
        } catch (RestClientException e) {
            throw falhaNoLogin("trocar a senha", e);
        }
        repo.marcarSenhaProvisoria(u.id(), false);
    }

    public boolean senhaProvisoria(UUID id) {
        return repo.senhaProvisoria(id);
    }

    public boolean pessoaDaDemonstracao(String email) {
        return dominioDemonstracao(email);
    }

    // ---- apoio ----------------------------------------------------------------------------------

    private EquipeRepository.Linha buscar(UUID id) {
        return repo.buscar(id).orElseThrow(() -> new NaoEncontradoException("Pessoa não encontrada."));
    }

    private Membro buscarMembro(UUID id, UsuarioAtual ator) {
        return membro(buscar(id), ator);
    }

    private EquipeRepository.Linha buscarParaGerenciar(UsuarioAtual ator, UUID id, String acaoProibidaEmSi) {
        EquipeRepository.Linha alvo = buscar(id);
        if (alvo.id().equals(ator.id())) {
            throw new RegraNegocioException("Você não pode " + acaoProibidaEmSi + ".");
        }
        exigirNaoProtegido(alvo);
        exigirPodeCuidarDe(ator, alvo.papel());
        return alvo;
    }

    private Membro membro(EquipeRepository.Linha l, UsuarioAtual ator) {
        return new Membro(l.id(), l.nome(), l.email(), l.papel(),
                l.secretariaId() == null ? null : secretarias.buscar(l.secretariaId()),
                l.cargo(), l.telefone(), l.ativo(), l.trocaSenhaPendente(), l.desativadoEm(), l.emProducao(),
                l.id().equals(ator.id()), dominioDemonstracao(l.email()), podeCuidarDe(ator, l.papel()));
    }

    static boolean podeCuidarDe(UsuarioAtual ator, Papel papel) {
        return switch (ator.papel()) {
            case GESTOR -> true;
            case EDITOR -> papel == Papel.SECRETARIA || papel == Papel.JORNALISTA;
            default -> false;
        };
    }

    private static void exigirPodeCuidarDe(UsuarioAtual ator, Papel papel) {
        if (!podeCuidarDe(ator, papel)) {
            throw new RegraNegocioException("Editores cadastram e alteram só assessorias das secretarias e jornalistas. Peça a um gestor.");
        }
    }

    private void exigirNaoProtegido(EquipeRepository.Linha alvo) {
        if (dominioDemonstracao(alvo.email())) {
            throw new RegraNegocioException("Esta pessoa faz parte da demonstração e não pode ser alterada. Cadastre uma pessoa nova para testar.");
        }
    }

    private boolean dominioDemonstracao(String email) {
        return props.demo().enabled() && email != null
                && email.toLowerCase(Locale.ROOT).endsWith("@" + props.demo().emailDomain().toLowerCase(Locale.ROOT));
    }

    private Integer secretariaDo(Papel papel, Integer secretariaId) {
        if (papel != Papel.SECRETARIA) {
            return null; // a equipe da Secom não pertence a uma secretaria de origem
        }
        if (secretariaId == null || secretarias.buscar(secretariaId) == null) {
            throw new RegraNegocioException("Escolha a secretaria em que a pessoa trabalha.");
        }
        return secretariaId;
    }

    private static String telefone(String telefone) {
        if (!StringUtils.hasText(telefone)) {
            return null;
        }
        if (!ValidadorConteudo.telefoneValido(telefone)) {
            throw new RegraNegocioException("Telefone inválido. Use DDD + número, por exemplo (11) 98765-4321.");
        }
        return ValidadorConteudo.formatarTelefone(telefone);
    }

    private static String texto(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }

    private void exigirAuthConfigurado() {
        if (!auth.configurado()) {
            throw new RegraNegocioException("O cadastro de pessoas precisa da chave de serviço do Supabase (SUPABASE_SERVICE_ROLE_KEY).");
        }
    }

    private static RegraNegocioException falhaNoLogin(String acao, RestClientException e) {
        log.warn("Equipe: falha no Supabase Auth ao {}: {}", acao, e.getMessage());
        return new RegraNegocioException("Não foi possível " + acao + " agora: o serviço de login não respondeu. Tente de novo em instantes.");
    }

    /** 40 caracteres aleatórios que ninguém vê: é o que tira o acesso de quem foi desativado. */
    static String senhaDescartavel() {
        byte[] bytes = new byte[30];
        ALEATORIO.nextBytes(bytes);
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String senhaProvisoria() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            if (i > 0 && i % 4 == 0) {
                s.append('-');
            }
            s.append(ALFABETO.charAt(ALEATORIO.nextInt(ALFABETO.length())));
        }
        return s.toString();
    }
}
