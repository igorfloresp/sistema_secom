package br.gov.lagoaserena.pautas.suporte;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import br.gov.lagoaserena.pautas.usuario.SupabaseAuthCliente;
import br.gov.lagoaserena.pautas.dominio.Papel;
import br.gov.lagoaserena.pautas.dominio.TipoPauta;
import br.gov.lagoaserena.pautas.pauta.dto.PautaRequest;
import br.gov.lagoaserena.pautas.usuario.Perfil;
import br.gov.lagoaserena.pautas.usuario.PerfilRepository;
import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Base dos testes de integração: aplicação inteira + Postgres real com as migrações do
 * projeto (inclusive o RLS do Supabase). Todas as classes compartilham o mesmo contexto.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TesteIntegracao.Config.class)
@TestPropertySource(properties = {
        "app.supabase.url=https://exemplo.supabase.co",
        "app.demo.enabled=false",
        "app.rate-limit.requests-per-minute=100000",
        // localhost: o "serviço de push" falso dos testes. Em produção, só os serviços reais.
        "app.push.hosts-permitidos=localhost,fcm.googleapis.com,.push.services.mozilla.com,.push.apple.com"
})
public abstract class TesteIntegracao {

    @TestConfiguration(proxyBeanMethods = false)
    static class Config {
        @Bean
        @Primary
        RelogioDeTeste relogioDeTeste() {
            return new RelogioDeTeste();
        }
    }

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", BancoDeTeste::url);
        r.add("spring.datasource.username", () -> "postgres");
        r.add("spring.datasource.password", () -> "postgres");
    }

    /** O Supabase Auth fica de fora: só o semeador o usa. */
    @MockitoBean
    protected SupabaseAuthCliente auth;

    @Autowired
    protected RelogioDeTeste relogio;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected PerfilRepository perfis;

    @Autowired
    protected CacheManager caches;

    protected void limparBanco() {
        jdbc.sql("TRUNCATE notificacoes, pauta_eventos, pauta_mensagens, pautas, perfis RESTART IDENTITY CASCADE").update();
        caches.getCacheNames().forEach(n -> {
            var c = caches.getCache(n);
            if (c != null) c.clear();
        });
    }

    protected UsuarioAtual usuario(String nome, Papel papel, Integer secretariaId) {
        UUID id = UUID.randomUUID();
        String email = id + "@teste.lagoaserena.app";
        perfis.salvar(new Perfil(id, nome, email, papel, secretariaId, "Cargo", null, true));
        return new UsuarioAtual(id, nome, email, papel, secretariaId);
    }

    protected static PautaRequest pedido(TipoPauta tipo, String titulo, LocalDate data) {
        return new PautaRequest(tipo, titulo,
                "Descrição completa da pauta, com o contexto que o jornalista precisa para escrever.",
                data, tipo == TipoPauta.EVENTO ? LocalTime.of(10, 0) : null, "Praça da Matriz",
                "Ana Souza", "Secretária", "Bruno Lima", "(11) 98765-4321", "Moradores", null,
                false, null, null);
    }
}
