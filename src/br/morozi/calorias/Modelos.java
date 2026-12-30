package br.morozi.calorias;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * A mesma lógica do Modo Visão da BruninhaAI: uma fila de modelos, cada um de reserva do anterior.
 * O que falha fica de fora por dois minutos. Nenhum erro leva a chave nem o corpo da resposta.
 */
final class Modelos {
    static final class Provedor {
        final String id, nome, base, site; final String[] modelos;
        Provedor(String id, String nome, String base, String site, String... modelos) {
            this.id = id; this.nome = nome; this.base = base; this.site = site; this.modelos = modelos;
        }
    }

    static final Provedor[] LISTA = {
        new Provedor("nvidia", "NVIDIA", "https://integrate.api.nvidia.com/v1", "https://build.nvidia.com/settings/api-keys",
            "nvidia/nemotron-3.5-super-vl-120b-a12b", "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning"),
        new Provedor("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "https://openrouter.ai/keys",
            "nvidia/nemotron-3.5-super-vl:free", "google/gemma-4-26b-a4b-it:free", "google/gemma-4-31b-it:free"),
        new Provedor("gemini", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "https://aistudio.google.com/apikey",
            "gemini-3.5-flash-lite", "gemini-3.1-flash-lite"),
        new Provedor("claude", "Claude (Anthropic)", "https://api.anthropic.com/v1", "https://console.anthropic.com/settings/keys",
            "claude-haiku-5-5"),
        new Provedor("openai", "OpenAI", "https://api.openai.com/v1", "https://platform.openai.com/api-keys", "gpt-6-luna"),
        new Provedor("outro", "Personalizado", "", ""),
    };

    static Provedor de(String id) {
        for (Provedor p : LISTA) if (p.id.equals(id)) return p;
        return null;
    }

    static final class Acesso {
        final Provedor p; final String base, chave, modelo;
        Acesso(Provedor p, String base, String chave, String modelo) { this.p = p; this.base = base; this.chave = chave; this.modelo = modelo; }
    }

    static final class Falha extends Exception {
        final boolean provedor; // true = chave ou crédito: outro modelo do mesmo provedor não resolve
        Falha(String m, boolean provedor) { super(m); this.provedor = provedor; }
    }

    static final class Resposta { String texto, modelo, provedor; }

    /** Um pedido em andamento: diz quem está sendo tentado e pode ser cancelado no meio. */
    static class Controle {
        private volatile boolean parou; private volatile HttpURLConnection aberta;
        void tentando(String provedor, int vez) { }
        void cancelar() {
            parou = true;
            final HttpURLConnection h = aberta;
            if (h != null) new Thread() { @Override public void run() { h.disconnect(); } }.start(); // rede fora da thread da tela
        }
        boolean parou() { return parou; }
    }

    private static final long FORA = 120_000;
    private static final Map<String, Long> caidos = new HashMap<String, Long>();

    /** [acessos] na ordem em que serão tentados. */
    static Resposta perguntar(List<Acesso> acessos, String texto, String jpegB64, Controle controle) throws Falha {
        List<Object[]> fila = new ArrayList<Object[]>(), parados = new ArrayList<Object[]>();
        long agora = System.currentTimeMillis();
        for (Acesso a : acessos) {
            String[] ms = a.modelo.isEmpty() ? a.p.modelos : new String[] { a.modelo };
            for (String m : ms) {
                Long quando;
                synchronized (caidos) { quando = caidos.get(a.p.id + m); }
                (quando != null && agora - quando < FORA ? parados : fila).add(new Object[] { a, m });
            }
        }
        fila.addAll(parados); // só se todos os outros falharem
        if (fila.isEmpty()) throw new Falha("Cadastre a chave de um provedor em Ajustes.", true);
        List<String> recusados = new ArrayList<String>();
        StringBuilder motivos = new StringBuilder();
        int vez = 0;
        for (Object[] f : fila) {
            Acesso a = (Acesso) f[0]; String m = (String) f[1];
            if (recusados.contains(a.p.id)) continue;
            // Quem demorou já custou espera: depois de 75 s ninguém quer mais uma tentativa.
            if (System.currentTimeMillis() - agora > 75_000) break;
            if (controle.parou()) break;
            controle.tentando(a.p.nome, ++vez);
            try {
                Resposta r = new Resposta();
                r.texto = um(a, m, texto, jpegB64, controle); r.modelo = m; r.provedor = a.p.nome;
                synchronized (caidos) { caidos.remove(a.p.id + m); }
                return r;
            } catch (Falha e) {
                if (controle.parou()) break; // cancelar não é defeito do modelo
                synchronized (caidos) { caidos.put(a.p.id + m, System.currentTimeMillis()); }
                if (e.provedor) recusados.add(a.p.id);
                String linha = a.p.nome + ": " + e.getMessage();
                if (motivos.indexOf(linha) < 0) motivos.append(motivos.length() > 0 ? "\n" : "").append(linha);
            }
        }
        throw new Falha(controle.parou() ? "Cancelado." : motivos.toString(), false);
    }

    static void esquecerQuedas() { synchronized (caidos) { caidos.clear(); } }

    static JSONObject corpo(String provedor, String modelo, String texto, String jpegB64) throws Exception {
        boolean anthropic = provedor.equals("claude");
        JSONArray partes = new JSONArray();
        JSONObject t = new JSONObject().put("type", "text").put("text", texto);
        if (jpegB64 != null) {
            JSONObject img = anthropic
                ? new JSONObject().put("type", "image").put("source", new JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", jpegB64))
                : new JSONObject().put("type", "image_url").put("image_url", new JSONObject().put("url", "data:image/jpeg;base64," + jpegB64));
            partes.put(img);
        }
        partes.put(t);
        JSONObject c = new JSONObject().put("model", modelo)
            .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", partes)));
        if (anthropic || provedor.equals("openrouter") || provedor.equals("nvidia")) c.put("max_tokens", 2000);
        if (provedor.equals("openrouter")) c.put("reasoning", new JSONObject().put("enabled", false));
        if (provedor.equals("nvidia")) c.put("reasoning_effort", "none");
        return c;
    }

    private static String um(Acesso a, String modelo, String texto, String jpeg, Controle controle) throws Falha {
        for (int i = 0; i < a.chave.length(); i++)
            if (a.chave.charAt(i) < '!' || a.chave.charAt(i) > '~') throw new Falha("a chave tem caractere inválido, cole de novo.", true);
        boolean anthropic = a.p.id.equals("claude");
        try {
            URL url = new URL(a.base + (anthropic ? "/messages" : "/chat/completions"));
            if (!enderecoSeguro(url)) throw new Falha("endereço sem https só é aceito na rede local.", true);
            JSONObject c = corpo(a.p.id, modelo, texto, jpeg);
            Object[] r = mandar(url, a, anthropic, c, controle);
            // Há modelos que só respondem raciocinando.
            if ((Integer) r[0] == 400 && (c.remove("reasoning") != null | c.remove("reasoning_effort") != null)) r = mandar(url, a, anthropic, c, controle);
            int cod = (Integer) r[0];
            if (cod == 401 || cod == 403) throw new Falha("a chave foi recusada.", true);
            if (cod == 402) throw new Falha("a conta está sem crédito.", true);
            if (cod == 404) throw new Falha("o modelo " + modelo + " não existe mais lá.", false);
            if (cod == 429) throw new Falha("limite de uso atingido, espere um pouco.", false);
            if (cod >= 500) throw new Falha("fora do ar no momento.", false);
            if (cod < 200 || cod > 299) throw new Falha("não aceitou o pedido (erro " + cod + ").", false);
            String s = extrair(new JSONObject((String) r[1]), anthropic);
            if (s.trim().isEmpty()) throw new Falha("respondeu vazio.", false);
            return s;
        } catch (Falha e) { throw e;
        } catch (SocketTimeoutException e) { throw new Falha("demorou demais.", false);
        } catch (IOException e) { throw new Falha("sem conexão.", false);
        } catch (Exception e) { throw new Falha("mandou uma resposta que não entendi.", false); }
    }

    static String extrair(JSONObject j, boolean anthropic) {
        Object c;
        if (anthropic) c = j.optJSONArray("content");
        else {
            JSONArray e = j.optJSONArray("choices");
            JSONObject p = e == null ? null : e.optJSONObject(0), m = p == null ? null : p.optJSONObject("message");
            c = m == null ? null : m.opt("content");
        }
        if (c instanceof String) return (String) c;
        StringBuilder s = new StringBuilder();
        if (c instanceof JSONArray) for (int i = 0; i < ((JSONArray) c).length(); i++) {
            JSONObject b = ((JSONArray) c).optJSONObject(i);
            if (b != null && "text".equals(b.optString("type"))) s.append(b.optString("text"));
        }
        return s.toString();
    }

    static boolean enderecoSeguro(URL u) {
        if (u.getProtocol().equals("https")) return true;
        String h = u.getHost();
        return u.getProtocol().equals("http") && (h.equals("localhost") || h.endsWith(".local")
            || h.matches("(127|10)(\\.\\d{1,3}){3}|192\\.168(\\.\\d{1,3}){2}|172\\.(1[6-9]|2\\d|3[01])(\\.\\d{1,3}){2}"));
    }

    private static Object[] mandar(URL url, Acesso a, boolean anthropic, JSONObject corpo, Controle controle) throws IOException {
        HttpURLConnection h = (HttpURLConnection) url.openConnection();
        controle.aberta = h;
        try {
            if (controle.parou()) throw new IOException();
            h.setConnectTimeout(10_000); h.setReadTimeout(30_000); h.setInstanceFollowRedirects(false);
            h.setRequestMethod("POST"); h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            if (anthropic) { h.setRequestProperty("anthropic-version", "2023-06-01"); h.setRequestProperty("x-api-key", a.chave); }
            else if (!a.chave.isEmpty()) h.setRequestProperty("Authorization", "Bearer " + a.chave);
            byte[] b = corpo.toString().getBytes("UTF-8");
            h.setFixedLengthStreamingMode(b.length);
            h.getOutputStream().write(b);
            int cod = h.getResponseCode();
            return new Object[] { cod, cod >= 200 && cod < 300 ? new String(tudo(h.getInputStream(), 2_000_000), "UTF-8") : "" };
        } finally { controle.aberta = null; h.disconnect(); }
    }

    static byte[] tudo(InputStream in, int maximo) throws IOException {
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > maximo) throw new IOException("grande demais"); }
            return o.toByteArray();
        } finally { in.close(); }
    }
}
