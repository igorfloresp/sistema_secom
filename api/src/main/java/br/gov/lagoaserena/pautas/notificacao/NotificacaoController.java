package br.gov.lagoaserena.pautas.notificacao;

import java.util.List;

import br.gov.lagoaserena.pautas.usuario.UsuarioAtual;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notificacoes")
public class NotificacaoController {

    private final NotificacaoService notificacoes;

    public NotificacaoController(NotificacaoService notificacoes) {
        this.notificacoes = notificacoes;
    }

    @GetMapping
    List<NotificacaoService.Notificacao> listar(@AuthenticationPrincipal UsuarioAtual usuario) {
        return notificacoes.recentes(usuario.id());
    }

    @PostMapping("/lidas")
    ResponseEntity<Void> marcarLidas(@AuthenticationPrincipal UsuarioAtual usuario) {
        notificacoes.marcarTodasLidas(usuario.id());
        return ResponseEntity.noContent().build();
    }
}
