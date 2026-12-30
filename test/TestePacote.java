package br.morozi.calorias;
import java.nio.file.*; import java.util.*;
/** Abre no Java o código gerado pela página do computador (pacote.txt, escrito por telas.js). */
public class TestePacote { static void ok(boolean b,String n){System.out.println((b?"ok   ":"FALHA ")+n);}
 public static void main(String[] a) throws Exception{
  String s=Pacote.novaSenha(); byte[] f=Pacote.fechar("olá".getBytes("UTF-8"),s);
  ok(s.matches("([A-HJ-NP-Z2-9]{4}-?){3}")&&new String(Pacote.abrir(f,s.toLowerCase().replace("-"," ")),"UTF-8").equals("olá"),"ida e volta, senha em minúsculas");
  f[40]^=1; try{Pacote.abrir(f,s);ok(false,"mexido");}catch(Exception e){ok(true,"código mexido não abre");} f[40]^=1;
  try{Pacote.abrir(f,"AAAA-AAAA-AAAA");ok(false,"senha errada");}catch(Exception e){ok(true,"senha errada não abre");}
  List<String> l=Files.readAllLines(Paths.get(a[0])); String o=new String(Pacote.abrir(Base64.getUrlDecoder().decode(l.get(1).substring(4)),l.get(0)),"UTF-8");
  ok(o.equals("{\"v\":1,\"chaves\":{\"nvidia\":\"chave-de-teste\",\"openrouter\":\"outra-de-teste\"}}"),"código do PC abre no app"); } }
