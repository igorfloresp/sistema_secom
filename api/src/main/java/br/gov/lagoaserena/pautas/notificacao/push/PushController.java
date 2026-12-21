package br.gov.lagoaserena.pautas.notificacao.push;

import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Inscrição do aparelho para receber notificações no celular. */
@RestController
@RequestMapping("/api/push")
public class PushController {

    public record Configuracao(boolean habilitado, String chavePublica, int aparelhos) {
    }

    public record Chaves(@NotBlank @Size(max = 200) String p256dh, @NotBlank @Size(max = 100) String auth) {
    }

    public record Inscricao(@NotBlank @Size(max = 1000) String endpoint, @NotNull @Valid Chaves keys,
                            @Size(max = 200) String dispositivo) {
    }

    public record Cancelamento(@NotBlank @Size(max = 1000) String endpoint) {
    }

    private final PushService push;
    private final ChavesVapid chaves;

    public PushController(PushService push, ChavesVapid chaves) {
        this.push = push;
        this.chaves = chaves;
    }

    @GetMapping
    public Configuracao configuracao(@AuthenticationPrincipal UsuarioAtual u) {
        if (!push.habilitado()) {
            return new Configuracao(false, null, 0);
        }
        return new Configuracao(true, chaves.publica(), push.inscricoesDo(u.id()));
    }

    @PostMapping("/inscricoes")
    public ResponseEntity<Void> inscrever(@Valid @RequestBody Inscricao req, @AuthenticationPrincipal UsuarioAtual u) {
        push.inscrever(u.id(), req.endpoint(), req.keys().p256dh(), req.keys().auth(), req.dispositivo());
        return ResponseEntity.noContent().build();
    }

    /** POST em vez de DELETE com corpo: alguns proxies descartam o corpo do DELETE. */
    @PostMapping("/cancelamento")
    public ResponseEntity<Void> cancelar(@Valid @RequestBody Cancelamento req, @AuthenticationPrincipal UsuarioAtual u) {
        push.cancelar(u.id(), req.endpoint());
        return ResponseEntity.noContent().build();
    }

    /** Envia um aviso de teste para os aparelhos do próprio usuário. */
    @PostMapping("/teste")
    public ResponseEntity<Void> testar(@AuthenticationPrincipal UsuarioAtual u) {
        push.enviarDepoisDoCommit(java.util.List.of(u.id()), new PushService.Mensagem(
                "Avisos ligados", "É assim que você vai saber das suas pautas.", "/", "teste"));
        return ResponseEntity.accepted().build();
    }
}
