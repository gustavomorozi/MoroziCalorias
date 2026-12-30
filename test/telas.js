// Percorre o app num navegador, com o Android de mentira. Uso: node test/telas.js pasta-das-capturas
const { chromium } = require(process.env.PLAYWRIGHT || 'playwright'), C = require('../assets/calculo.js'), fs = require('fs'), path = require('path');
const saida = process.argv[2], h = C.dia(new Date()); let ruim = 0;
const ok = (c, n) => { if (!c) ruim++; console.log(c ? 'ok   ' : 'FALHA', n); };
const foto = fs.readFileSync(path.join(__dirname, 'prato.jpg')), html = fs.readFileSync(path.join(__dirname, '../out-assets/index.html'));
(async () => {
  const b = await chromium.launch();
  const abrir = async (dados, esquema = 'light', { w = 384, chave = !!dados, copias = [] } = {}) => {
    const p = await b.newPage({ viewport: { width: w, height: 832 }, colorScheme: esquema, deviceScaleFactor: 1.5, locale: 'pt-BR', hasTouch: true });
    p.on('pageerror', e => { ruim++; console.log('ERRO', e.message); }); p.on('console', m => { if (m.type() === 'error') { ruim++; console.log('CONSOLE', m.text()); } });
    await p.route('**/*', r => { const u = r.request().url(); return u === 'https://appassets.androidplatform.net/' ? r.fulfill({ contentType: 'text/html', body: html }) : /foto\/|atual/.test(u) ? r.fulfill({ contentType: 'image/jpeg', body: foto }) : r.fulfill({ status: 200, body: '' }); });
    await p.addInitScript(([dados, chave, copias]) => {
      const pr = { lista: [['nvidia', 'NVIDIA', ['nvidia/super-vl']], ['openrouter', 'OpenRouter', ['gemma:free']], ['gemini', 'Google Gemini', ['flash']], ['outro', 'Personalizado', []]].map(([id, nome, modelos], i) => ({ id, nome, modelos, site: 'https://exemplo.com', chave: chave && !i, ativo: chave && !i, modelo: '' })), preferido: '', endereco: '' };
      window.salvo = dados; window.mandados = []; window.cancelados = []; window.fez = [];
      const nada = n => (...a) => { fez.push([n, ...a]); };
      window.App = { ler: () => dados, salvar: s => (window.salvo = s, true), copias: () => JSON.stringify(copias), provedores: () => JSON.stringify(pr), foto() { aoFoto({ src: '/atual.jpg?1' }); }, analisar(id, texto, f) { mandados.push({ id, texto, f }); aoTentar({ pedido: id, nome: 'NVIDIA', vez: 1 }); }, cancelar(i) { cancelados.push(i); },
        definir: (i, c) => { if (c) Object.assign(pr.lista.find(p => p.id === i), { chave: true, ativo: true }); return true; }, testar(id) { setTimeout(() => aoResponder({ pedido: id, texto: 'ok', modelo: 'NVIDIA' }), 60); } };
      for (const n of ['pronta', 'separarQuebrado', 'guardarMini', 'limparFotos', 'tremer', 'preferir', 'apagarChave', 'exportar', 'importar', 'aceitarFotos', 'enviarChaves', 'compartilhar', 'receberChaves']) App[n] = nada(n);
    }, [dados, chave, copias]);
    await p.goto('https://appassets.androidplatform.net/'); return p;
  };
  const ver = async (p, n) => {
    await p.waitForTimeout(950); const s = await p.evaluate(() => Math.max(document.documentElement.scrollWidth - innerWidth, folha.scrollWidth - folha.clientWidth)); if (s > 0) ok(false, `${n}: sobra ${s}px para o lado`);
    const pequenos = await p.evaluate(() => [...document.querySelectorAll('button,summary,a,select,input:not([type=radio])')].filter(e => e.offsetParent && (folha.open ? folha.contains(e) : true)).filter(e => e.getBoundingClientRect().height < 40).map(e => e.textContent || e.id)); if (pequenos.length) ok(false, `${n}: toque pequeno ${pequenos}`);
    if (saida) await p.screenshot({ path: `${saida}/${n}.png` });
  };
  const responder = (p, o) => p.evaluate(o => aoResponder({ pedido: mandados.at(-1).id, modelo: 'x', ...o }), o.erro ? o : { texto: 'Claro:\n' + JSON.stringify(o) });
  const salvo = p => p.evaluate(() => JSON.parse(salvo));
  const PF = { nome: 'Almoço', min: 610, max: 840, obs: 'O óleo do bife pode mudar a conta.', itens: [{ nome: 'Arroz branco', g: 150, kcal: 192, p: 4, c: 42, gord: .3 }, { nome: 'Feijão <b>carioca</b>', g: 100, kcal: 76, p: 5, c: 14, gord: .5 }, { nome: 'Bife acebolado', g: 140, kcal: 340, p: 40, c: 4, gord: 18 }, { nome: 'Salada', g: 80, kcal: 45, p: 1, c: 5, gord: 2.5 }] };

  let p = await abrir('', 'light', { chave: false }); await ver(p, '01-inicio');
  await p.fill('#idade', '15'); await p.fill('#altura', '1,78'); await p.fill('#peso', '82,5'); await p.click('text=Continuar'); ok(await p.locator('#aviso >> text=entre 18 e 100').count(), 'idade conferida');
  await p.fill('#idade', '30'); await p.click('text=Continuar'); await p.click('text=Perder gordura'); await ver(p, '02-rotina'); await p.click('text=Ver minha meta'); await ver(p, '03-meta');
  ok((await salvo(p)).perfil.altura === 178, 'altura em metros vira centímetros');
  await p.click('text=Escolher o provedor'); await p.click('text=OpenRouter'); await p.fill('#chave', 'abc'); await p.click('text=Salvar e testar'); await p.waitForTimeout(150); ok(await p.locator('text=Funcionando').count(), 'chave testada'); await ver(p, '04-provedor'); await p.click('[aria-label=Fechar]'); await ver(p, '05-ajustes');
  await p.click('nav >> text=Dia'); await ver(p, '06-dia-vazio'); await p.click('nav .foto'); await ver(p, '07-olhando');
  await responder(p, { erro: 'OpenRouter: limite de uso atingido, espere um pouco.' }); ok(await p.locator('.erro >> text=limite de uso').count(), 'erro da IA aparece'); await ver(p, '08-erro');
  await p.click('text=Calcular calorias'); await responder(p, PF); await ver(p, '09-resultado'); ok(/653/.test(await p.textContent('#soma')) && /610 e 840/.test(await p.textContent('#soma')), 'total e faixa');
  await p.click('text=metade'); ok(/327/.test(await p.textContent('#soma')) && /305 e 420/.test(await p.textContent('#soma')), 'metade'); await p.click('text=o dobro'); await p.click('text=tudo'); ok(/653/.test(await p.textContent('#soma')) && /610 e 840/.test(await p.textContent('#soma')), 'volta ao inteiro');
  await p.fill('.edita >> nth=0 >> [data-c=g]', '300'); ok(/845/.test(await p.textContent('#soma')), 'gramas mudam as calorias'); await p.evaluate(() => folha.scrollTop = 480); await ver(p, '10-itens');
  await p.click('text=Salvar refeição'); ok((await salvo(p)).refeicoes.length === 1 && await p.evaluate(() => fez.some(f => f[0] === 'guardarMini')), 'refeição e foto salvas'); await ver(p, '11-dia');
  await p.click('.balanca [data-a=treino]'); await p.click('[data-a=minutos][data-v="45"]'); await ver(p, '12-treino'); await p.click('text=Salvar treino'); ok((await salvo(p)).treinos[0].kcal === 575, 'treino'); ok(/2\.152.*rotina.*575.*treino.*2\.727/.test((await p.textContent('.balanca')).replace(/\s+/g, ' ')), 'dois pesos'); await ver(p, '12b-pesos');
  await p.click('.horas .refeicao button'); await p.click('text=Apagar refeição'); ok((await salvo(p)).refeicoes.length === 0, 'apagou'); await p.click('text=Desfazer'); ok((await salvo(p)).refeicoes.length === 1, 'desfez');
  await p.click('text=Sugerir o que comer'); await p.click('text=Cancelar'); ok(await p.evaluate(() => cancelados.length > 0) && await p.locator('text=Sugerir o que comer').count(), 'cancelar');
  await p.click('text=Sugerir o que comer'); await responder(p, { analise: 'O almoço já cobriu boa parte da proteína. Depois do treino, falta carboidrato.', proximas: [{ hora: '16:30', nome: 'Lanche', itens: [{ nome: 'Iogurte natural', g: 170, kcal: 105, p: 7, c: 8, gord: 5 }, { nome: 'Banana', g: 100, kcal: 92, p: 1, c: 24, gord: 0 }] }, { hora: '20:30', nome: 'Jantar', itens: [{ nome: 'Peito de frango', g: 180, kcal: 286, p: 57, c: 0, gord: 5 }, { nome: 'Batata-doce', g: 300, kcal: 231, p: 2, c: 55, gord: 0 }] }], dica: 'Deixe o frango pronto antes do treino.' });
  await p.locator('text=Próximas refeições').evaluate(e => e.scrollIntoView()); await ver(p, '13-sugestao'); await p.click('text=Comi isso >> nth=0'); await p.click('text=Salvar refeição'); ok((await salvo(p)).refeicoes.length === 2 && await p.locator('text=antes das últimas mudanças').count(), 'comi isso, e a sugestão fica marcada como antiga');
  await p.click('.atalhos >> text=Escrever'); await ver(p, '14-escrever'); await p.click('.menu button >> nth=0'); ok(await p.locator('text=Salvar refeição').count(), 'repetir'); await p.click('[aria-label=Fechar]');

  const d = { v: 1, perfil: { sexo: 'm', idade: 30, idadeEm: 2026, altura: 178, fator: 1.2, objetivo: 'perder' }, pesos: [28, 21, 14, 7, 1].map((k, i) => ({ d: C.somaDias(h, -k), kg: [84.6, 84.1, 83.7, 83.1, 82.5][i] })), refeicoes: [], treinos: [] };
  for (let i = 0; i < 40; i++) { if (i === 5) continue; const q = C.somaDias(h, -i); [['08:10', 'Café da manhã', 'Pão francês, ovo mexido, café com leite', 420], ['12:40', 'Almoço', 'Arroz, feijão, bife, salada', 800 + i * 13 % 200], ['20:15', 'Jantar', 'Macarrão, carne moída', 650 + i * 97 % 600]].slice(0, i ? 3 : 2).forEach(([t, n, it, k], j) => d.refeicoes.push({ id: 'r' + i + 'x' + j, t: q + 'T' + t, nome: n, foto: j === 1, itens: it.split(', ').map(nome => ({ nome, g: 100, kcal: k / it.split(', ').length, p: k / 50, c: k / 30, gord: k / 110 })) })); if (i % 3 === 0) d.treinos.push({ id: 't' + i, t: q + 'T19:00', tipo: 'kick', nome: 'Kickboxing', min: 60, kcal: 767 }); }
  p = await abrir(JSON.stringify(d), 'dark'); await ver(p, '15-escuro'); await p.click('.semana button >> nth=2'); await ver(p, '16-outro-dia');
  await p.click('nav >> text=Histórico'); await ver(p, '17-historico'); await p.click('text=Analisar meus dias'); await responder(p, { analise: 'O jantar varia muito.', pontos: ['Jante até 21h com 40 g de proteína.'], dica: 'Anote o fim de semana.' });
  await p.click('summary >> nth=1'); await p.waitForTimeout(100); ok(await p.locator('details[open] .horas li').count() >= 3, 'dia abre no histórico'); await p.locator('details >> nth=0').evaluate(e => e.scrollIntoView()); await ver(p, '18-diario');
  await p.click('text=30 dias'); await p.click('nav >> text=Corpo'); await ver(p, '19-corpo'); await p.click('text=Registrar peso'); await p.fill('#pkg', '82,1'); await ver(p, '20-peso'); await p.click('text=Salvar peso'); ok((await salvo(p)).pesos.length === 6, 'peso');
  ok(await p.evaluate(() => voltar()) && !(await p.evaluate(() => voltar())), 'voltar');
  await p.evaluate(j => aoImportar({ json: j }), JSON.stringify({ ...d, refeicoes: d.refeicoes.slice(0, 1) })); await p.click('text=Substituir'); ok((await salvo(p)).refeicoes.length === 1, 'restaurar');
  await p.click('nav >> text=Ajustes'); await p.click('text=Enviar chaves'); await p.evaluate(() => aoPacote({ senha: 'ABCD-EFGH-JKLM', nomes: ['NVIDIA', 'OpenRouter'], codigo: 'MC1.' + 'a'.repeat(300) })); await ver(p, '25-enviar'); await p.click('text=Compartilhar o código'); ok(await p.evaluate(() => fez.some(f => f[0] === 'compartilhar' && !f[1].includes('ABCD'))), 'a senha não vai junto do código');
  await p.click('[aria-label=Fechar]'); await p.evaluate(() => aoCodigo({ codigo: 'oi MC1.' + 'a'.repeat(300) })); await p.fill('#csenha', 'abcd'); await p.click('#folha >> button:text("Receber chaves")'); ok(await p.locator('text=A senha tem 12').count(), 'senha curta'); await p.fill('#csenha', 'abcd efgh jklm'); await p.click('#folha >> button:text("Receber chaves")'); await p.evaluate(() => aoReceber({ erro: 'A senha não abre esse código.' })); await ver(p, '26-receber'); await p.click('#folha >> button:text("Receber chaves")'); await p.evaluate(() => aoReceber({ nomes: ['NVIDIA'] })); ok(await p.locator('#aviso >> text=Chaves recebidas: NVIDIA').count(), 'chaves recebidas');
  p = await b.newPage(); await p.goto('file://' + path.join(__dirname, '../ferramentas/chaves.html')); await p.setInputFiles('#arq', { name: '.env', mimeType: 'text/plain', buffer: Buffer.from('# x\nexport NVIDIA_API_KEY="chave-de-teste"\nOPENROUTER_API_KEY=outra-de-teste # nota\nSENHA=nao\n') }); await p.waitForSelector('#r:not([hidden])');
  if (saida) fs.writeFileSync(saida + '/pacote.txt', await p.textContent('#senha') + '\n' + await p.inputValue('#cod')); ok(/nvidia, openrouter/.test(await p.textContent('#msg')), 'página do PC lê o .env');
  p = await abrir('{quebrado', 'light', { copias: [{ dia: h, json: '{tb' }, { dia: C.somaDias(h, -1), json: JSON.stringify(d) }], w: 320, chave: true }); ok((await salvo(p)).refeicoes.length > 50 && await p.evaluate(() => fez.some(f => f[0] === 'separarQuebrado')), 'recupera da cópia automática'); await ver(p, '21-320');
  await p.click('nav .foto'); await responder(p, PF); await ver(p, '22-320-resultado'); await p.click('[aria-label=Fechar]'); await p.click('nav >> text=Corpo'); await ver(p, '23-320-corpo'); await p.click('nav >> text=Ajustes'); await ver(p, '24-320-ajustes');
  await b.close(); console.log(ruim ? `${ruim} falhas` : 'telas: tudo certo'); process.exit(ruim ? 1 : 0);
})().catch(e => { console.error(e); process.exit(1); });
