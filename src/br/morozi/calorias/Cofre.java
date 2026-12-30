package br.morozi.calorias;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Chaves dos provedores, cifradas com uma chave do Android que não sai do aparelho. */
final class Cofre {
    private final SharedPreferences p;
    Cofre(Context c) { p = c.getSharedPreferences("cofre", Context.MODE_PRIVATE); }

    private static SecretKey chave() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        SecretKey k = (SecretKey) ks.getKey("calorias", null);
        if (k != null) return k;
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder("calorias", KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }

    synchronized boolean salvar(String id, String valor) {
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, chave());
            String iv = Base64.encodeToString(c.getIV(), Base64.NO_WRAP);
            String t = Base64.encodeToString(c.doFinal(valor.getBytes("UTF-8")), Base64.NO_WRAP);
            return p.edit().putString(id, iv + ":" + t).commit();
        } catch (Exception e) { return false; }
    }

    synchronized String ler(String id) {
        String v = p.getString(id, null);
        if (v == null) return "";
        try {
            String[] s = v.split(":");
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, chave(), new GCMParameterSpec(128, Base64.decode(s[0], Base64.NO_WRAP)));
            return new String(c.doFinal(Base64.decode(s[1], Base64.NO_WRAP)), "UTF-8");
        } catch (Exception e) { return ""; }
    }

    boolean tem(String id) { return p.contains(id); }
    void apagar(String id) { p.edit().remove(id).commit(); }
}
