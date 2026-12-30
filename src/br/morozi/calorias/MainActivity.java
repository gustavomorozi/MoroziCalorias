package br.morozi.calorias;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.view.HapticFeedbackConstants;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/** A casca: tela em HTML (assets), e aqui o que só o Android faz: câmera, arquivos, chaves e rede. */
public class MainActivity extends Activity {
    private static final int CAMERA = 1, GALERIA = 2, EXPORTAR = 3, IMPORTAR = 4, CHAVES = 5;
    private WebView w;
    private Cofre cofre;
    private SharedPreferences prefs;
    /** Endereço reservado pelo Google para arquivos do próprio app: não existe na internet. */
    private static final String CASA = "https://appassets.androidplatform.net/";
    private static final Object DISCO = new Object();
    private final ExecutorService trabalho = Executors.newCachedThreadPool();
    private final Map<String, Modelos.Controle> andando = new ConcurrentHashMap<String, Modelos.Controle>();
    private boolean pronta;
    private final List<String> espera = new ArrayList<String>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cofre = new Cofre(this);
        prefs = getSharedPreferences("ia", MODE_PRIVATE);
        boolean noite = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (!noite) getWindow().getDecorView().setSystemUiVisibility(0x10); // barra de baixo clara
        w = new WebView(this);
        w.setBackgroundColor(getResources().getColor(R.color.fundo, getTheme()));
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setAllowContentAccess(false);
        w.getSettings().setAllowFileAccess(false);
        w.getSettings().setTextZoom(100);
        w.setOverScrollMode(View.OVER_SCROLL_NEVER);
        w.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return servir(r.getUrl().toString()); }
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                if (url.startsWith("https://")) try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { }
                return true; // a tela nunca sai do arquivo do app
            }
        });
        w.addJavascriptInterface(new Ponte(), "App");
        setContentView(w);
        w.loadUrl(CASA);
        if (b == null) recebido(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); recebido(i); }

    /** Código compartilhado de outro app: só preenche o campo; sem a senha nada muda. */
    private void recebido(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return;
        String t = i.getStringExtra(Intent.EXTRA_TEXT);
        if (t != null && t.length() < 20_000) chamar("aoCodigo", par("codigo", t));
    }

    /** Chaves e escolhas de provedor num código cifrado. Só depois do desbloqueio do celular. */
    private void empacotarChaves() throws Exception {
        JSONObject chaves = new JSONObject(), modelos = new JSONObject(); JSONArray nomes = new JSONArray();
        for (Modelos.Provedor p : Modelos.LISTA) {
            if (acesso(p) == null) continue;
            chaves.put(p.id, cofre.ler(p.id)); nomes.put(p.nome);
            String m = prefs.getString("modelo." + p.id, "");
            if (!m.isEmpty()) modelos.put(p.id, m);
        }
        String senha = Pacote.novaSenha();
        byte[] b = par("v", 1, "chaves", chaves, "modelos", modelos, "preferido", prefs.getString("preferido", ""), "endereco", prefs.getString("endereco", "")).toString().getBytes("UTF-8");
        chamar("aoPacote", par("senha", senha, "nomes", nomes, "codigo", Pacote.MARCA + Base64.encodeToString(Pacote.fechar(b, senha), Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING)));
    }

    private void abrirChaves(String texto, String senha) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("MC1\\.([A-Za-z0-9_-]{40,})").matcher(texto);
        if (!m.find()) { chamar("aoReceber", par("erro", "Isso não é um código do MoroziCalorias. Copie a mensagem inteira.")); return; }
        JSONObject o;
        try { o = new JSONObject(new String(Pacote.abrir(Base64.decode(m.group(1), Base64.URL_SAFE), senha), "UTF-8")); }
        catch (Exception e) { chamar("aoReceber", par("erro", "A senha não abre esse código. Confira a senha e se o código veio inteiro.")); return; }
        JSONObject chaves = o.optJSONObject("chaves"), modelos = o.optJSONObject("modelos"); JSONArray nomes = new JSONArray();
        SharedPreferences.Editor e = prefs.edit(); boolean certo = true;
        for (Modelos.Provedor p : Modelos.LISTA) {
            if (chaves == null || !chaves.has(p.id)) continue;
            String k = chaves.optString(p.id).trim();
            if (p.id.equals("outro")) { cofre.apagar(p.id); e.putString("endereco", o.optString("endereco")); }
            if (!k.isEmpty()) certo &= cofre.salvar(p.id, k);
            e.putString("modelo." + p.id, modelos == null ? "" : modelos.optString(p.id));
            nomes.put(p.nome);
        }
        if (Modelos.de(o.optString("preferido")) != null) e.putString("preferido", o.optString("preferido"));
        certo &= e.commit(); Modelos.esquecerQuedas();
        chamar("aoReceber", certo && nomes.length() > 0 ? par("nomes", nomes) : par("erro", "Não consegui guardar as chaves neste celular."));
    }


    /** A página inteira sai daqui; qualquer outro endereço recebe vazio. */
    private WebResourceResponse servir(String url) {
        try {
            if (url.equals(CASA)) return new WebResourceResponse("text/html", "utf-8", getAssets().open("index.html"));
            if (url.startsWith(CASA + "atual.jpg")) return new WebResourceResponse("image/jpeg", null, new FileInputStream(atual()));
            if (url.startsWith(CASA + "foto/")) return new WebResourceResponse("image/jpeg", null, new FileInputStream(mini(url.substring(CASA.length() + 5).replace(".jpg", ""))));
        } catch (Exception e) { }
        return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
    }

    @Override public void onBackPressed() {
        w.evaluateJavascript("voltar()", new ValueCallback<String>() {
            @Override public void onReceiveValue(String v) { if (!"true".equals(v)) finish(); }
        });
    }

    @Override protected void onDestroy() { for (Modelos.Controle c : andando.values()) c.cancelar(); trabalho.shutdown(); w.destroy(); w = null; super.onDestroy(); }

    /** Chama uma função da página. Antes de ela abrir (o Android pode ter fechado o app durante a câmera), espera. */
    private void chamar(final String funcao, final JSONObject dado) {
        runOnUiThread(new Runnable() { @Override public void run() {
            String js = funcao + "(" + dado + ")";
            if (w == null) return;
            if (pronta) w.evaluateJavascript(js, null); else espera.add(js);
        } });
    }

    private static JSONObject par(Object... kv) {
        JSONObject o = new JSONObject();
        try { for (int i = 0; i < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]); } catch (Exception e) { }
        return o;
    }

    private void aviso(String texto) { chamar("avisar", par("texto", texto)); }

    @Override protected void onActivityResult(final int qual, int res, Intent dados) {
        if (res != RESULT_OK) return;
        final Uri uri = dados == null ? null : dados.getData();
        trabalho.execute(new Runnable() { @Override public void run() {
            try {
                if (qual == CAMERA || qual == GALERIA) {
                    File origem = Fotos.arquivo(MainActivity.this);
                    if (qual == GALERIA) copiar(getContentResolver().openInputStream(uri), new FileOutputStream(origem), 60_000_000);
                    byte[] j = reduzir(origem);
                    origem.delete();
                    gravar(atual(), j);
                    chamar("aoFoto", par("src", "/atual.jpg?" + System.currentTimeMillis()));
                } else if (qual == EXPORTAR) {
                    empacotar(getContentResolver().openOutputStream(uri));
                    aviso("Cópia salva, com as fotos.");
                } else if (qual == CHAVES) {
                    empacotarChaves();
                } else if (qual == IMPORTAR) {
                    chamar("aoImportar", par("json", desempacotar(uri)));
                }
            } catch (Exception | OutOfMemoryError e) {
                aviso(qual == CHAVES ? "Não consegui gerar o código. Tente de novo." : qual <= GALERIA ? "Não consegui abrir essa foto. Tente de novo." : "Não consegui usar esse arquivo.");
            }
        } });
    }

    // -- cópia de segurança: um .zip com dados.json e fotos/ ---------------------

    private File fotosDir() { File d = new File(getFilesDir(), "fotos"); d.mkdirs(); return d; }
    private File chegando() { File d = new File(getCacheDir(), "chegando"); d.mkdirs(); return d; }
    private static File[] arquivos(File d) { File[] l = d.listFiles(); return l == null ? new File[0] : l; }

    private void empacotar(OutputStream saida) throws IOException {
        ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(saida));
        try {
            z.putNextEntry(new ZipEntry("dados.json"));
            synchronized (DISCO) { z.write(Modelos.tudo(new FileInputStream(dadosArquivo()), Integer.MAX_VALUE)); }
            z.closeEntry();
            for (File f : arquivos(fotosDir())) if (f.getName().endsWith(".jpg")) {
                z.putNextEntry(new ZipEntry("fotos/" + f.getName()));
                z.write(Modelos.tudo(new FileInputStream(f), 3_000_000));
                z.closeEntry();
            }
        } finally { z.close(); }
    }

    /** Só lê e deixa as fotos de lado: nada é trocado antes de a pessoa confirmar. Aceita também o .json das versões 1.x. */
    private String desempacotar(Uri uri) throws IOException {
        for (File f : arquivos(chegando())) f.delete();
        InputStream in = getContentResolver().openInputStream(uri);
        java.io.PushbackInputStream p = new java.io.PushbackInputStream(in, 1);
        int primeiro = p.read(); if (primeiro >= 0) p.unread(primeiro);
        if (primeiro != 'P') return new String(Modelos.tudo(p, 50_000_000), "UTF-8");
        ZipInputStream z = new ZipInputStream(p);
        String json = ""; long total = 0; int n = 0;
        try {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String nome = e.getName();
                if (++n > 50_000) throw new IOException();
                boolean foto = nome.matches("fotos/[a-z0-9]{1,24}\\.jpg");
                if (!foto && !nome.equals("dados.json")) continue;
                byte[] b = parte(z, foto ? 3_000_000 : 50_000_000);
                if ((total += b.length) > 1_000_000_000L) throw new IOException();
                if (foto) gravar(new File(chegando(), nome.substring(6)), b); else json = new String(b, "UTF-8");
            }
        } finally { z.close(); }
        return json;
    }

    private static byte[] parte(InputStream in, int maximo) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384];
        for (int k; (k = in.read(b)) > 0; ) { o.write(b, 0, k); if (o.size() > maximo) throw new IOException(); }
        return o.toByteArray();
    }

    // -- arquivos ------------------------------------------------------------

    private File atual() { return new File(getCacheDir(), "atual.jpg"); }
    private File dadosArquivo() { return new File(getFilesDir(), "dados.json"); }
    private File mini(String id) {
        if (!id.matches("[a-z0-9]{1,24}")) throw new IllegalArgumentException();
        return new File(fotosDir(), id + ".jpg");
    }

    private File copiasDir() { File d = new File(getFilesDir(), "copias"); d.mkdirs(); return d; }

    /** Uma cópia por dia, antes da primeira mudança; ficam as sete últimas. */
    private void copiaDoDia() throws IOException {
        File hoje = new File(copiasDir(), new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()) + ".json");
        if (hoje.exists() || !dadosArquivo().exists()) return;
        gravar(hoje, Modelos.tudo(new FileInputStream(dadosArquivo()), Integer.MAX_VALUE));
        File[] l = arquivos(copiasDir()); Arrays.sort(l);
        for (int i = 0; i < l.length - 7; i++) l[i].delete();
    }

    /** Escreve ao lado e troca: desligar no meio não estraga o que havia. */
    private static void gravar(File f, byte[] b) throws IOException {
        File n = new File(f.getPath() + ".novo");
        FileOutputStream o = new FileOutputStream(n);
        try { o.write(b); o.getFD().sync(); } finally { o.close(); }
        if (!n.renameTo(f)) throw new IOException();
    }

    private static void copiar(InputStream in, OutputStream out, int maximo) throws IOException {
        try {
            byte[] b = new byte[65536]; long t = 0;
            for (int n; (n = in.read(b)) > 0; ) { t += n; if (t > maximo) throw new IOException(); out.write(b, 0, n); }
        } finally { in.close(); out.close(); }
    }

    /** Em pé, lado maior de 1024, JPEG. */
    private static byte[] reduzir(File f) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        int maior = Math.max(o.outWidth, o.outHeight);
        if (maior <= 0) throw new IOException();
        o.inJustDecodeBounds = false; o.inSampleSize = 1;
        while (maior / (o.inSampleSize * 2) >= 1024) o.inSampleSize *= 2;
        Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
        if (b == null) throw new IOException();
        int giro = 0;
        try {
            switch (new ExifInterface(f.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                case 3: giro = 180; break; case 6: giro = 90; break; case 8: giro = 270; break; default:
            }
        } catch (Exception e) { }
        float s = Math.min(1f, 1024f / Math.max(b.getWidth(), b.getHeight()));
        Matrix m = new Matrix(); m.postScale(s, s); m.postRotate(giro);
        return jpeg(Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true), 82);
    }

    private static byte[] jpeg(Bitmap b, int q) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, q, o);
        return o.toByteArray();
    }

    // -- IA ------------------------------------------------------------------

    private Modelos.Acesso acesso(Modelos.Provedor p) {
        String chave = cofre.ler(p.id), modelo = prefs.getString("modelo." + p.id, "");
        String base = p.base.isEmpty() ? prefs.getString("endereco", "") : p.base;
        if (p.base.isEmpty() ? (base.isEmpty() || modelo.isEmpty()) : chave.isEmpty()) return null;
        return new Modelos.Acesso(p, base, chave, modelo);
    }

    private List<Modelos.Acesso> acessos() {
        String pref = prefs.getString("preferido", "");
        List<Modelos.Acesso> l = new ArrayList<Modelos.Acesso>();
        for (Modelos.Provedor p : Modelos.LISTA) {
            Modelos.Acesso a = acesso(p);
            if (a != null) l.add(p.id.equals(pref) ? 0 : l.size(), a);
        }
        return l;
    }

    private void perguntar(final String pedido, final List<Modelos.Acesso> quem, final String texto, final boolean comFoto) {
        final Modelos.Controle c = new Modelos.Controle() {
            @Override void tentando(String provedor, int vez) { chamar("aoTentar", par("pedido", pedido, "nome", provedor, "vez", vez)); }
        };
        andando.put(pedido, c);
        trabalho.execute(new Runnable() { @Override public void run() {
            try {
                String b64 = comFoto ? Base64.encodeToString(Modelos.tudo(new FileInputStream(atual()), 4_000_000), Base64.NO_WRAP) : null;
                Modelos.Resposta r = Modelos.perguntar(quem, texto, b64, c);
                chamar("aoResponder", par("pedido", pedido, "texto", r.texto, "modelo", r.provedor));
            } catch (Modelos.Falha e) { chamar("aoResponder", par("pedido", pedido, "erro", e.getMessage()));
            } catch (Exception e) { chamar("aoResponder", par("pedido", pedido, "erro", "A foto se perdeu. Tire de novo."));
            } finally { andando.remove(pedido); }
        } });
    }

    /** O que a página pode pedir. Ela é um arquivo do app; nada de fora carrega aqui. */
    final class Ponte {
        @JavascriptInterface public void pronta() {
            runOnUiThread(new Runnable() { @Override public void run() {
                pronta = true;
                for (String js : espera) w.evaluateJavascript(js, null);
                espera.clear();
            } });
        }

        /** "" = primeiro uso; "!" = existe e não abriu. */
        @JavascriptInterface public String ler() { synchronized (DISCO) {
            File f = dadosArquivo();
            if (!f.exists()) return "";
            try { return new String(Modelos.tudo(new FileInputStream(f), Integer.MAX_VALUE), "UTF-8"); } catch (Exception e) { return "!"; }
        } }

        @JavascriptInterface public boolean salvar(String json) { synchronized (DISCO) {
            try { copiaDoDia(); } catch (Exception e) { } // sem a cópia, ainda vale gravar
            try { gravar(dadosArquivo(), json.getBytes("UTF-8")); return true; } catch (Exception e) { return false; }
        } }

        /** Cópias automáticas, da mais nova à mais antiga: [{dia, json}]. */
        @JavascriptInterface public String copias() { synchronized (DISCO) {
            File[] l = arquivos(copiasDir()); Arrays.sort(l);
            JSONArray r = new JSONArray();
            for (int i = l.length - 1; i >= 0; i--) if (l[i].getName().endsWith(".json")) try {
                r.put(par("dia", l[i].getName().substring(0, 10), "json", new String(Modelos.tudo(new FileInputStream(l[i]), 50_000_000), "UTF-8")));
            } catch (Exception e) { }
            return r.toString();
        } }

        /** Guarda o arquivo que não abriu, em vez de perder o que houver nele. */
        @JavascriptInterface public void separarQuebrado() { synchronized (DISCO) { dadosArquivo().renameTo(new File(getFilesDir(), "quebrado.json")); } }

        @JavascriptInterface public void aceitarFotos() {
            for (File f : arquivos(chegando())) { File d = new File(fotosDir(), f.getName()); d.delete(); f.renameTo(d); }
        }

        /** Fotos de refeições que não existem mais. [ids]: as que ficam, separadas por vírgula. */
        @JavascriptInterface public void limparFotos(final String ids) {
            trabalho.execute(new Runnable() { @Override public void run() {
                List<String> ficam = Arrays.asList(ids.split(","));
                for (File f : arquivos(fotosDir())) if (f.lastModified() < System.currentTimeMillis() - 86_400_000L && !ficam.contains(f.getName().replace(".jpg", ""))) f.delete();
            } });
        }

        @JavascriptInterface public void tremer() {
            runOnUiThread(new Runnable() { @Override public void run() { if (w != null) w.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); } });
        }

        @JavascriptInterface public void cancelar(String pedido) { Modelos.Controle c = andando.get(pedido); if (c != null) c.cancelar(); }

        @JavascriptInterface public void foto(final boolean camera) {
            runOnUiThread(new Runnable() { @Override public void run() {
                try {
                    if (camera) {
                        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, Fotos.URI);
                        i.setClipData(ClipData.newRawUri("", Fotos.URI));
                        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivityForResult(i, CAMERA);
                    } else {
                        startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), GALERIA);
                    }
                } catch (Exception e) { aviso(camera ? "Não achei um aplicativo de câmera." : "Não achei a galeria."); }
            } });
        }

        @JavascriptInterface public void guardarMini(String id) {
            try {
                Bitmap b = BitmapFactory.decodeFile(atual().getPath());
                int l = Math.min(b.getWidth(), b.getHeight());
                Matrix m = new Matrix(); m.postScale(240f / l, 240f / l);
                gravar(mini(id), jpeg(Bitmap.createBitmap(b, (b.getWidth() - l) / 2, (b.getHeight() - l) / 2, l, l, m, true), 78));
            } catch (Exception e) { }
        }

        /** Sem as chaves: a página só sabe se existem. */
        @JavascriptInterface public String provedores() {
            JSONArray l = new JSONArray();
            for (Modelos.Provedor p : Modelos.LISTA) {
                JSONArray ms = new JSONArray();
                for (String m : p.modelos) ms.put(m);
                l.put(par("id", p.id, "nome", p.nome, "site", p.site, "modelos", ms, "chave", cofre.tem(p.id),
                    "ativo", acesso(p) != null, "modelo", prefs.getString("modelo." + p.id, "")));
            }
            return par("lista", l, "preferido", prefs.getString("preferido", ""), "endereco", prefs.getString("endereco", "")).toString();
        }

        @JavascriptInterface public boolean definir(String id, String chave, String modelo, String endereco) {
            if (Modelos.de(id) == null) return false;
            Modelos.esquecerQuedas();
            SharedPreferences.Editor e = prefs.edit().putString("modelo." + id, modelo.trim());
            if (id.equals("outro")) {
                String novo = endereco.trim().replaceAll("/+$", "");
                // A chave só vale para o endereço em que foi salva.
                if (!novo.equals(prefs.getString("endereco", "")) && chave.trim().isEmpty()) cofre.apagar(id);
                e.putString("endereco", novo);
            }
            return e.commit() && (chave.trim().isEmpty() || cofre.salvar(id, chave.trim()));
        }

        @JavascriptInterface public void preferir(String id) { prefs.edit().putString("preferido", id).commit(); }
        @JavascriptInterface public void apagarChave(String id) { cofre.apagar(id); }
        @JavascriptInterface public void analisar(String pedido, String texto, boolean comFoto) { perguntar(pedido, acessos(), texto, comFoto); }

        @JavascriptInterface public void testar(String pedido, String id) {
            Modelos.Provedor p = Modelos.de(id);
            Modelos.Acesso a = p == null ? null : acesso(p);
            List<Modelos.Acesso> l = new ArrayList<Modelos.Acesso>();
            if (a != null) l.add(a);
            Modelos.esquecerQuedas();
            perguntar(pedido, l, "Responda só: ok", false);
        }

        @JavascriptInterface public void enviarChaves() {
            runOnUiThread(new Runnable() { @Override public void run() {
                Intent i = ((KeyguardManager) getSystemService(KEYGUARD_SERVICE)).createConfirmDeviceCredentialIntent("Enviar chaves", "Confirme que é você");
                if (i == null) { aviso("Ative um bloqueio de tela no celular para enviar as chaves."); return; }
                startActivityForResult(i, CHAVES);
            } });
        }

        @JavascriptInterface public void receberChaves(final String codigo, final String senha) {
            trabalho.execute(new Runnable() { @Override public void run() { abrirChaves(codigo, senha); } });
        }

        @JavascriptInterface public void compartilhar(final String texto) {
            runOnUiThread(new Runnable() { @Override public void run() {
                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null));
            } });
        }

        @JavascriptInterface public void exportar() {
            arquivo(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip").putExtra(Intent.EXTRA_TITLE, "MoroziCalorias-" + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()) + ".zip"), EXPORTAR);
        }
        @JavascriptInterface public void importar() { arquivo(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), IMPORTAR); }

        private void arquivo(final Intent i, final int qual) {
            i.addCategory(Intent.CATEGORY_OPENABLE);
            runOnUiThread(new Runnable() { @Override public void run() {
                try { startActivityForResult(i, qual); } catch (Exception e) { aviso("Não achei o gerenciador de arquivos."); }
            } });
        }
    }
}
