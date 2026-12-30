# MoroziCalorias

App Android que olha a foto do prato e diz quantas calorias ele tem, aproximadamente. Soma o dia, compara com o que o seu corpo gasta e sugere o que comer em seguida.

<img src="docs/dia.png" width="200" alt="Tela do dia, com a balança entre o que comeu e o que gastou"> <img src="docs/prato.png" width="200" alt="Resultado da foto: cerca de 653 kcal"> <img src="docs/historico.png" width="200" alt="Histórico de 7 dias"> <img src="docs/corpo.png" width="200" alt="Metabolismo basal e peso">

## O que faz

- **Foto do prato:** alimentos, peso, calorias, proteína, carboidrato e gordura, com a faixa provável. Tudo pode ser corrigido antes de salvar.
- **Balança do dia:** o que você comeu contra o metabolismo basal, a rotina e os treinos.
- **Histórico:** dia a dia, com o horário de cada refeição e treino.
- **Sugestões:** as próximas refeições para fechar a meta do dia e o que ajustar na rotina.
- **Peso:** registro e gráfico.

As calorias por foto são estimativa. O app é para adultos e não substitui médico ou nutricionista.

## Instalar

Baixe o [`MoroziCalorias.apk`](https://github.com/gustavomorozi/MoroziCalorias/raw/main/apk/MoroziCalorias.apk) e abra no celular (Android 8 ou mais novo). Em **Ajustes**, cadastre a chave de um provedor de IA: NVIDIA, OpenRouter, Google Gemini, Claude, OpenAI ou um servidor seu compatível com a OpenAI.

## Levar as chaves para outros celulares

Em **Ajustes**, **Enviar chaves** pede o desbloqueio do celular e gera um código cifrado e uma senha. Mande o código por mensagem, diga a senha por outro meio e, no outro celular, use **Receber chaves**. No computador, [`ferramentas/chaves.html`](ferramentas/chaves.html) gera o mesmo código a partir de um `.env`: baixe e abra no navegador, funciona sem internet. O código usa AES-256-GCM, com PBKDF2 de 600 mil voltas sobre uma senha sorteada.

Quem recebe usa a sua conta no provedor. Para cortar, apague a chave no site dele.

## Privacidade

Não há servidor nem cadastro. O histórico fica no celular, com cópia automática diária, e as chaves ficam cifradas pelo Android. Vão para o provedor escolhido a foto e o texto da refeição e, nas sugestões, os totais, sexo, idade, altura, peso, objetivo e restrições.

## Por dentro

| Arquivo | O que tem |
| --- | --- |
| `src/.../MainActivity.java` | Câmera, arquivos, cópias e a ponte com a tela |
| `src/.../Modelos.java` | Fila de modelos: o que falha fica fora por 2 minutos e o próximo assume |
| `src/.../Pacote.java` | Código cifrado para levar as chaves a outro celular |
| `src/.../Cofre.java` | Chaves cifradas com o Android Keystore |
| `assets/calculo.js` | Contas puras: basal, treinos, metas, médias e conferência dos dados |
| `assets/app.js`, `estilo.css` | Telas |

O basal usa Mifflin-St Jeor ou, com o percentual de gordura, Katch-McArdle. Os treinos usam os valores MET do Compendium of Physical Activities, descontado o repouso.

## Compilar

Ubuntu ou WSL, sem Gradle:

```bash
sudo apt install default-jdk aapt dalvik-exchange zipalign apksigner libandroid-23-java python3-pil
KS_PASS=sua-senha ./build.sh
```

A primeira compilação cria `calorias.keystore`, que fica fora do Git. Guarde: só com a mesma assinatura um APK novo atualiza o instalado.

Testes: `node --test test/calculo.test.js` e `node test/telas.js` (Playwright, depois de compilar).

As fontes DM Sans e Barlow Condensed usam a licença OFL (pasta `licencas`).
