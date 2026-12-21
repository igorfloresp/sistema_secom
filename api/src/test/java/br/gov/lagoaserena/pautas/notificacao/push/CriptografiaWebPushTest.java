package br.gov.lagoaserena.pautas.notificacao.push;

import static br.gov.lagoaserena.pautas.notificacao.push.CriptografiaWebPush.codificar;
import static br.gov.lagoaserena.pautas.notificacao.push.CriptografiaWebPush.decodificar;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Instant;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CriptografiaWebPushTest {

    // RFC 8291, Apêndice A (exemplo completo de cifragem).
    static final String TEXTO = "V2hlbiBJIGdyb3cgdXAsIEkgd2FudCB0byBiZSBhIHdhdGVybWVsb24";
    static final String AS_PUBLICA = "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    static final String AS_PRIVADA = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
    static final String UA_PUBLICA = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    static final String UA_PRIVADA = "q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94";
    static final String SAL = "DGv6ra1nlYgDCS1FRnbzlw";
    static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";
    static final String ESPERADO = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN";

    @Test
    @DisplayName("Reproduz byte a byte o exemplo da RFC 8291")
    void vetorDaRfc() {
        KeyPair efemera = CriptografiaWebPush.parDe(decodificar(AS_PUBLICA), decodificar(AS_PRIVADA));
        byte[] cifrado = CriptografiaWebPush.cifrar(decodificar(TEXTO), decodificar(UA_PUBLICA), decodificar(AUTH),
                efemera, decodificar(SAL));
        assertThat(codificar(cifrado)).isEqualTo(ESPERADO);
    }

    @Test
    @DisplayName("O navegador (lado do usuário) consegue decifrar a mensagem")
    void idaEVolta() throws Exception {
        KeyPair navegador = CriptografiaWebPush.novoParDeChaves();
        byte[] auth = new byte[16];
        new java.security.SecureRandom().nextBytes(auth);
        String p256dh = codificar(CriptografiaWebPush.publicaCrua((ECPublicKey) navegador.getPublic()));

        String mensagem = "{\"titulo\":\"Nova pauta para você\",\"url\":\"/pautas/123\"}";
        byte[] cifrado = CriptografiaWebPush.cifrar(mensagem.getBytes(StandardCharsets.UTF_8), p256dh, codificar(auth));

        assertThat(new String(decifrar(cifrado, navegador, auth), StandardCharsets.UTF_8)).isEqualTo(mensagem);
    }

    @Test
    @DisplayName("O JWT do VAPID é assinado com ES256 e verificável pela chave pública")
    void vapid() throws Exception {
        KeyPair servidor = CriptografiaWebPush.novoParDeChaves();
        byte[] publica = CriptografiaWebPush.publicaCrua((ECPublicKey) servidor.getPublic());
        String valor = CriptografiaWebPush.cabecalhoVapid("https://fcm.googleapis.com", "mailto:secom@lagoaserena.example",
                Instant.parse("2026-12-21T12:00:00Z"), (ECPrivateKey) servidor.getPrivate(), publica);

        assertThat(valor).startsWith("vapid t=").endsWith(", k=" + codificar(publica));
        String jwt = valor.substring("vapid t=".length(), valor.indexOf(", k="));
        String[] partes = jwt.split("\\.");
        assertThat(new String(decodificar(partes[1]), StandardCharsets.UTF_8))
                .isEqualTo("{\"aud\":\"https://fcm.googleapis.com\",\"exp\":1797854400,\"sub\":\"mailto:secom@lagoaserena.example\"}");

        Signature es256 = Signature.getInstance("SHA256withECDSAinP1363Format");
        es256.initVerify(servidor.getPublic());
        es256.update((partes[0] + "." + partes[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(es256.verify(decodificar(partes[2]))).isTrue();
    }

    /** Decifragem do lado do navegador (RFC 8291 §3.4 e RFC 8188), para conferir a ida e volta. */
    static byte[] decifrar(byte[] corpo, KeyPair navegador, byte[] auth) throws Exception {
        ByteBuffer b = ByteBuffer.wrap(corpo);
        byte[] sal = new byte[16];
        b.get(sal);
        b.getInt(); // tamanho do registro
        byte[] asPublica = new byte[b.get()];
        b.get(asPublica);
        byte[] cifrado = new byte[b.remaining()];
        b.get(cifrado);

        byte[] uaPublica = CriptografiaWebPush.publicaCrua((ECPublicKey) navegador.getPublic());
        byte[] ecdh = CriptografiaWebPush.ecdh((ECPrivateKey) navegador.getPrivate(), CriptografiaWebPush.publicaDe(asPublica));
        byte[] prkChave = CriptografiaWebPush.hmac(auth, ecdh);
        byte[] info = ByteBuffer.allocate(14 + 65 + 65).put("WebPush: info\0".getBytes(StandardCharsets.US_ASCII))
                .put(uaPublica).put(asPublica).array();
        byte[] ikm = CriptografiaWebPush.expandir(prkChave, info, 32);
        byte[] prk = CriptografiaWebPush.hmac(sal, ikm);
        byte[] cek = CriptografiaWebPush.expandir(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        byte[] nonce = CriptografiaWebPush.expandir(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] aberto = aes.doFinal(cifrado);
        int fim = aberto.length - 1;
        while (aberto[fim] == 0) fim--; // remove o preenchimento
        assertThat(aberto[fim]).isEqualTo((byte) 2);
        return Arrays.copyOf(aberto, fim);
    }
}
