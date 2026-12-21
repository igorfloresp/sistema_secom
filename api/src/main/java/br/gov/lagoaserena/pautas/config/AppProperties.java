package br.gov.lagoaserena.pautas.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Supabase supabase, Cors cors, Demo demo, RateLimit rateLimit, Push push) {

    public record Supabase(String url, String jwtSecret, String serviceRoleKey, String anonKey) {

        public String issuer() {
            return url + "/auth/v1";
        }
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Demo(boolean enabled, String password, String emailDomain) {
    }

    public record RateLimit(int requestsPerMinute, int demoRequestsPerMinute) {
    }

    /**
     * Notificações no celular (Web Push). {@code hostsPermitidos}: só se envia para serviços
     * de push conhecidos, o que impede usar o servidor para chamar endereços arbitrários (SSRF).
     */
    public record Push(boolean enabled, String assunto, List<String> hostsPermitidos, String chavePublica, String chavePrivada) {
    }
}
