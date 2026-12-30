package br.morozi.calorias;

import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * O código que leva as chaves a outro celular: sal (16) + iv (12) + AES-256-GCM, com a chave tirada da senha.
 * ferramentas/chaves.html gera o mesmo formato no computador.
 */
final class Pacote {
    static final String MARCA = "MC1.";
    private static final int VOLTAS = 600_000;
    private static final String LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sem I, O, 0 e 1

    /** Sorteada, não escolhida: 60 bits. O código pode ficar parado numa conversa por anos. */
    static String novaSenha() {
        SecureRandom r = new SecureRandom(); StringBuilder s = new StringBuilder();
        for (int i = 0; i < 12; i++) { if (i > 0 && i % 4 == 0) s.append('-'); s.append(LETRAS.charAt(r.nextInt(32))); }
        return s.toString();
    }

    private static Cipher cifra(int modo, String senha, byte[] sal, byte[] iv) throws Exception {
        String limpa = senha.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        byte[] k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(limpa.toCharArray(), sal, VOLTAS, 256)).getEncoded();
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(modo, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, iv));
        return c;
    }

    static byte[] fechar(byte[] dados, String senha) throws Exception {
        byte[] sal = new byte[16], iv = new byte[12];
        SecureRandom r = new SecureRandom(); r.nextBytes(sal); r.nextBytes(iv);
        byte[] t = cifra(Cipher.ENCRYPT_MODE, senha, sal, iv).doFinal(dados), tudo = new byte[28 + t.length];
        System.arraycopy(sal, 0, tudo, 0, 16); System.arraycopy(iv, 0, tudo, 16, 12); System.arraycopy(t, 0, tudo, 28, t.length);
        return tudo;
    }

    /** Senha errada ou código mexido: exceção. */
    static byte[] abrir(byte[] tudo, String senha) throws Exception {
        if (tudo.length < 45) throw new IllegalArgumentException();
        return cifra(Cipher.DECRYPT_MODE, senha, Arrays.copyOfRange(tudo, 0, 16), Arrays.copyOfRange(tudo, 16, 28)).doFinal(tudo, 28, tudo.length - 28);
    }
}
