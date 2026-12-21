package br.gov.lagoaserena.pautas.notificacao.push;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Web Push sem bibliotecas externas, só com a criptografia do JDK:
 * <ul>
 *   <li>RFC 8291 – cifragem da mensagem para o navegador (ECDH P-256 + HKDF + AES-128-GCM, "aes128gcm");</li>
 *   <li>RFC 8292 – VAPID: JWT ES256 que identifica o servidor perante o serviço de push.</li>
 * </ul>
 */
public final class CriptografiaWebPush {

    private static final SecureRandom ALEATORIO = new SecureRandom();
    private static final int TAMANHO_REGISTRO = 4096;
    private static final ECParameterSpec P256 = parametrosP256();

    private CriptografiaWebPush() {
    }

    // ---- RFC 8291 ---------------------------------------------------------------------------------

    /** Cifra {@code mensagem} para a inscrição do navegador ({@code p256dh} e {@code auth} em base64url). */
    public static byte[] cifrar(byte[] mensagem, String p256dh, String auth) {
        byte[] sal = new byte[16];
        ALEATORIO.nextBytes(sal);
        return cifrar(mensagem, decodificar(p256dh), decodificar(auth), novoParDeChaves(), sal);
    }

    /** Versão determinística (chave efêmera e sal fornecidos), usada nos testes com o vetor da RFC. */
    static byte[] cifrar(byte[] mensagem, byte[] uaPublica, byte[] segredoAuth, KeyPair efemera, byte[] sal) {
        try {
            byte[] asPublica = publicaCrua((ECPublicKey) efemera.getPublic());
            byte[] segredoEcdh = ecdh((ECPrivateKey) efemera.getPrivate(), publicaDe(uaPublica));

            byte[] prkChave = hmac(segredoAuth, segredoEcdh);
            byte[] infoChave = concatenar("WebPush: info\0".getBytes(StandardCharsets.US_ASCII), uaPublica, asPublica);
            byte[] ikm = expandir(prkChave, infoChave, 32);

            byte[] prk = hmac(sal, ikm);
            byte[] cek = expandir(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
            byte[] nonce = expandir(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);

            byte[] comDelimitador = concatenar(mensagem, new byte[] {2}); // 0x02: último (e único) registro
            Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
            aes.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
            byte[] cifrado = aes.doFinal(comDelimitador);

            ByteBuffer cabecalho = ByteBuffer.allocate(16 + 4 + 1 + asPublica.length);
            cabecalho.put(sal).putInt(TAMANHO_REGISTRO).put((byte) asPublica.length).put(asPublica);
            return concatenar(cabecalho.array(), cifrado);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar a notificação", e);
        }
    }

    // ---- RFC 8292 (VAPID) ---------------------------------------------------------------------------

    /** Valor do cabeçalho Authorization: {@code vapid t=<jwt>, k=<chave pública>}. */
    public static String cabecalhoVapid(String origemDoServicoPush, String assunto, Instant expiraEm,
                                        ECPrivateKey privada, byte[] publicaCrua) {
        String cabecalho = codificar("{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8));
        String corpo = codificar("{\"aud\":\"%s\",\"exp\":%d,\"sub\":\"%s\"}"
                .formatted(origemDoServicoPush, expiraEm.getEpochSecond(), assunto).getBytes(StandardCharsets.UTF_8));
        String assinado = cabecalho + "." + corpo;
        try {
            Signature es256 = Signature.getInstance("SHA256withECDSAinP1363Format");
            es256.initSign(privada);
            es256.update(assinado.getBytes(StandardCharsets.US_ASCII));
            return "vapid t=" + assinado + "." + codificar(es256.sign()) + ", k=" + codificar(publicaCrua);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao assinar o VAPID", e);
        }
    }

    // ---- chaves P-256 -----------------------------------------------------------------------------

    public static KeyPair novoParDeChaves() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
            g.initialize(new ECGenParameterSpec("secp256r1"), ALEATORIO);
            return g.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Ponto não comprimido de 65 bytes (0x04 || X || Y), o formato usado pelos navegadores. */
    public static byte[] publicaCrua(ECPublicKey chave) {
        byte[] x = em32Bytes(chave.getW().getAffineX());
        byte[] y = em32Bytes(chave.getW().getAffineY());
        return concatenar(new byte[] {4}, x, y);
    }

    public static byte[] privadaCrua(ECPrivateKey chave) {
        return em32Bytes(chave.getS());
    }

    public static ECPublicKey publicaDe(byte[] crua) {
        if (crua.length != 65 || crua[0] != 4) {
            throw new IllegalArgumentException("Chave pública P-256 inválida");
        }
        try {
            ECPoint ponto = new ECPoint(new BigInteger(1, Arrays.copyOfRange(crua, 1, 33)),
                    new BigInteger(1, Arrays.copyOfRange(crua, 33, 65)));
            return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(ponto, P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Chave pública P-256 inválida", e);
        }
    }

    public static ECPrivateKey privadaDe(byte[] crua) {
        try {
            return (ECPrivateKey) KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(1, crua), P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Chave privada P-256 inválida", e);
        }
    }

    public static KeyPair parDe(byte[] publicaCrua, byte[] privadaCrua) {
        return new KeyPair(publicaDe(publicaCrua), privadaDe(privadaCrua));
    }

    // ---- utilitários ------------------------------------------------------------------------------

    public static byte[] decodificar(String base64Url) {
        return Base64.getUrlDecoder().decode(base64Url.replace('+', '-').replace('/', '_').replace("=", ""));
    }

    public static String codificar(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static byte[] ecdh(ECPrivateKey privada, ECPublicKey publica) throws GeneralSecurityException {
        KeyAgreement acordo = KeyAgreement.getInstance("ECDH");
        acordo.init(privada);
        acordo.doPhase(publica, true);
        return acordo.generateSecret();
    }

    static byte[] hmac(byte[] chave, byte[] dados) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(chave, "HmacSHA256"));
        return mac.doFinal(dados);
    }

    /** HKDF-Expand com um único bloco (tamanho ≤ 32), suficiente para todos os usos da RFC 8291. */
    static byte[] expandir(byte[] prk, byte[] info, int tamanho) throws GeneralSecurityException {
        return Arrays.copyOf(hmac(prk, concatenar(info, new byte[] {1})), tamanho);
    }

    private static byte[] em32Bytes(BigInteger n) {
        byte[] b = n.toByteArray();
        if (b.length == 32) return b;
        byte[] r = new byte[32];
        if (b.length > 32) {
            System.arraycopy(b, b.length - 32, r, 0, 32); // remove o byte de sinal
        } else {
            System.arraycopy(b, 0, r, 32 - b.length, b.length);
        }
        return r;
    }

    private static byte[] concatenar(byte[]... partes) {
        int total = 0;
        for (byte[] p : partes) total += p.length;
        ByteBuffer b = ByteBuffer.allocate(total);
        for (byte[] p : partes) b.put(p);
        return b.array();
    }

    private static ECParameterSpec parametrosP256() {
        try {
            AlgorithmParameters p = AlgorithmParameters.getInstance("EC");
            p.init(new ECGenParameterSpec("secp256r1"));
            return p.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
