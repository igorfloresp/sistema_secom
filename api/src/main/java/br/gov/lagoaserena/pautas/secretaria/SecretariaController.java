package br.gov.lagoaserena.pautas.secretaria;

import java.util.List;
import java.util.concurrent.TimeUnit;

import br.gov.lagoaserena.pautas.pauta.dto.Respostas.Secretaria;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/secretarias")
public class SecretariaController {

    private final SecretariaRepository secretarias;

    public SecretariaController(SecretariaRepository secretarias) {
        this.secretarias = secretarias;
    }

    @GetMapping
    ResponseEntity<List<Secretaria>> listar() {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePrivate()).body(secretarias.listar());
    }
}
