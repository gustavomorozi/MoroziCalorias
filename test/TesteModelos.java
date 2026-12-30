package br.morozi.calorias;
import com.sun.net.httpserver.*; import java.net.*; import java.util.*; import org.json.*;
public class TesteModelos { static List<String> log=new ArrayList<>(); static Map<String,Integer> cod=new HashMap<>();
 static void ok(boolean b,String n){System.out.println((b?"ok   ":"FALHA ")+n);}
 public static void main(String[] x) throws Exception{ HttpServer s=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  s.createContext("/",h->{try{JSONObject c=new JSONObject(new String(h.getRequestBody().readAllBytes(),"UTF-8"));String m=c.getString("model");log.add(m+(c.has("reasoning")?"+r":"")+(h.getRequestHeaders().getFirst("x-api-key")!=null?"+k":""));
   int k=cod.getOrDefault(m,200); if(k==400&&!c.has("reasoning"))k=200; byte[] r=(h.getRequestURI().getPath().endsWith("messages")?"{\"content\":[{\"type\":\"text\",\"text\":\"oi\"}]}":"{\"choices\":[{\"message\":{\"content\":\"oi\"}}]}").getBytes(); h.sendResponseHeaders(k,r.length);h.getResponseBody().write(r);h.close();}catch(JSONException e){throw new RuntimeException(e);}}); s.start();
  String b="http://127.0.0.1:"+s.getAddress().getPort()+"/v1"; Modelos.Acesso or=new Modelos.Acesso(Modelos.de("openrouter"),b,"k",""),cl=new Modelos.Acesso(Modelos.de("claude"),b,"k",""),nv=new Modelos.Acesso(Modelos.de("nvidia"),b,"k","");
  String[] m=Modelos.de("openrouter").modelos; cod.put(m[0],429);
  ok(Modelos.perguntar(Arrays.asList(or,cl),"t","/9j",new Modelos.Controle()).modelo.equals(m[1]),"429 passa ao proximo"); log.clear();
  Modelos.perguntar(Arrays.asList(or,cl),"t",null,new Modelos.Controle()); ok(log.get(0).startsWith(m[1]),"caido fica de fora"); log.clear(); Modelos.esquecerQuedas();
  cod.put(m[0],401); ok(Modelos.perguntar(Arrays.asList(or,cl),"t",null,new Modelos.Controle()).provedor.startsWith("Claude")&&log.size()==2&&log.get(1).endsWith("+k"),"401 pula o provedor"); log.clear(); Modelos.esquecerQuedas();
  cod.put(m[0],400); Modelos.perguntar(Arrays.asList(or),"t",null,new Modelos.Controle()); ok(log.size()==2&&!log.get(1).contains("+r"),"400 tenta sem o campo de raciocinio"); Modelos.esquecerQuedas();
  for(String q:m)cod.put(q,500); try{Modelos.perguntar(Arrays.asList(or),"t",null,new Modelos.Controle());ok(false,"todos");}catch(Modelos.Falha e){ok(e.getMessage().equals("OpenRouter: fora do ar no momento."),"todos falham: "+e.getMessage());}
  ok(!Modelos.enderecoSeguro(new URL("http://exemplo.com/v1"))&&!Modelos.enderecoSeguro(new URL("http://10.evil.com"))&&Modelos.enderecoSeguro(new URL("http://192.168.0.10:1/v1")),"http so na rede local");
  s.stop(0);} }
