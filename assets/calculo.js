// Contas puras, sem tela: testadas em test/calculo.test.js.
const Calc = (() => {
  const n = v => { const x = typeof v === 'number' ? v : parseFloat(String(v ?? '').replace(',', '.')); return Number.isFinite(x) ? x : 0; };
  const faixa = (v, a, b) => Math.min(b, Math.max(a, v));
  const dois = v => String(v).padStart(2, '0');
  const dia = d => `${d.getFullYear()}-${dois(d.getMonth() + 1)}-${dois(d.getDate())}`;
  const agora = (d = new Date()) => `${dia(d)}T${dois(d.getHours())}:${dois(d.getMinutes())}`;
  const somaDias = (s, k) => { const [a, m, d] = s.split('-').map(Number); return dia(new Date(a, m - 1, d + k, 12)); };

  // MET do Compendium of Physical Activities (Ainsworth e outros).
  const TREINOS = [
    ['kick_leve', 'Kickboxing técnico, leve', 5.3], ['kick', 'Kickboxing, muay thai, karatê', 10.3],
    ['saco', 'Saco de pancada', 5.5], ['musc_leve', 'Musculação moderada', 3.5], ['musc', 'Musculação intensa', 6.0],
    ['circuito', 'Circuito, funcional intenso', 8.0], ['corda', 'Pular corda', 11.8],
    ['caminhada', 'Caminhada, 5 km/h', 3.5], ['caminhada_r', 'Caminhada rápida, 6 km/h', 4.3],
    ['corrida8', 'Corrida, 8 km/h', 8.3], ['corrida10', 'Corrida, 10 km/h', 9.8],
    ['bike', 'Bicicleta', 7.5], ['eliptico', 'Elíptico', 5.0], ['futebol', 'Futebol', 7.0],
    ['natacao', 'Natação moderada', 5.8], ['aerobica', 'Aeróbica, dança', 7.3], ['yoga', 'Yoga, alongamento', 2.5],
  ].map(([id, nome, met]) => ({ id, nome, met }));

  // Só o que passa do repouso: a hora de repouso já está no metabolismo do dia.
  const kcalTreino = (met, min, kg) => Math.round(Math.max(0, met - 1) * kg * min / 60);

  const pesoEm = (d, quando) => {
    const l = [...d.pesos].sort((a, b) => a.d < b.d ? -1 : 1);
    if (!l.length) return 0;
    return (l.filter(p => p.d <= quando).pop() || l[0]).kg;
  };
  const idade = (p, quando) => p.idade + (parseInt(quando) - p.idadeEm);

  /** Mifflin-St Jeor; com o percentual de gordura, Katch-McArdle. */
  const tmb = (p, kg, quando) => p.gordura
    ? 370 + 21.6 * kg * (1 - p.gordura / 100)
    : 10 * kg + 6.25 * p.altura - 5 * idade(p, quando) + (p.sexo === 'm' ? 5 : -161);

  const somar = itens => itens.reduce((s, i) => ({ kcal: s.kcal + n(i.kcal), p: s.p + n(i.p), c: s.c + n(i.c), gord: s.gord + n(i.gord) }), { kcal: 0, p: 0, c: 0, gord: 0 });

  // Índice por dia, refeito só quando a lista é trocada (toda mudança cria uma lista nova).
  const indices = new WeakMap();
  function doDia(lista, quando) {
    let m = indices.get(lista);
    if (!m || m.n !== lista.length) {
      m = new Map(); m.n = lista.length;
      for (const x of [...lista].sort((a, b) => a.t < b.t ? -1 : 1)) { const k = x.t.slice(0, 10); m.has(k) ? m.get(k).push(x) : m.set(k, [x]); }
      indices.set(lista, m);
    }
    return m.get(quando) || [];
  }

  function resumo(d, quando) {
    const refeicoes = doDia(d.refeicoes, quando), treinos = doDia(d.treinos, quando);
    const comeu = somar(refeicoes.flatMap(r => r.itens)), treino = treinos.reduce((s, t) => s + n(t.kcal), 0);
    const r = { dia: quando, refeicoes, treinos, comeu, treino, tmb: 0, base: 0, gasto: 0, meta: null };
    const kg = pesoEm(d, quando);
    if (!d.perfil || !kg) return r;
    r.kg = kg;
    r.tmb = Math.round(tmb(d.perfil, kg, quando));
    r.base = Math.round(r.tmb * d.perfil.fator);
    r.gasto = r.base + treino;
    r.saldo = Math.round(comeu.kcal) - r.gasto;
    // Nunca abaixo do metabolismo basal.
    const kcal = Math.max(r.tmb, Math.round(r.gasto * ({ perder: 0.85, manter: 1, ganhar: 1.1 })[d.perfil.objetivo]));
    const p = Math.round(kg * (d.perfil.objetivo === 'perder' ? 1.8 : 1.6)), gord = Math.round(kcal * 0.28 / 9);
    r.meta = { kcal, p, gord, c: Math.max(0, Math.round((kcal - p * 4 - gord * 9) / 4)) };
    return r;
  }

  /** Médias só dos dias com refeição anotada e já terminados: hoje pela metade puxaria a média para baixo. */
  function periodo(d, hoje, dias) {
    const l = [];
    for (let i = 1; i <= dias; i++) { const r = resumo(d, somaDias(hoje, -i)); if (r.refeicoes.length && r.gasto) l.push(r); }
    if (!l.length) return null;
    const m = f => l.reduce((s, r) => s + f(r), 0) / l.length;
    const saldo = m(r => r.saldo);
    return { n: l.length, comeu: m(r => r.comeu.kcal), gasto: m(r => r.gasto), saldo, p: m(r => r.comeu.p), c: m(r => r.comeu.c), gord: m(r => r.comeu.gord), kgSemana: saldo * 7 / 7700 };
  }

  /** O primeiro objeto JSON inteiro do texto; modelos gostam de escrever em volta. */
  function json(texto) {
    const t = String(texto).replace(/<think[\s\S]*?<\/think>/gi, '');
    for (let i = t.indexOf('{'); i >= 0; i = t.indexOf('{', i + 1)) {
      let nivel = 0, aspas = false, esc = false;
      for (let k = i; k < t.length; k++) {
        const c = t[k];
        if (esc) esc = false;
        else if (aspas) { if (c === '\\') esc = true; else if (c === '"') aspas = false; }
        else if (c === '"') aspas = true;
        else if (c === '{') nivel++;
        else if (c === '}' && --nivel === 0) { try { return JSON.parse(t.slice(i, k + 1)); } catch { break; } }
      }
    }
    return null;
  }
  const texto = (v, max = 300) => typeof v === 'string' ? v.trim().slice(0, max) : '';
  /** O que veio do modelo ou de um arquivo é dado de fora: só números na faixa e textos curtos. */
  const itens = l => (Array.isArray(l) ? l : []).slice(0, 30).filter(i => i && typeof i === 'object').map(i => ({
    nome: texto(i.nome, 80) || 'Item', g: Math.round(faixa(n(i.g), 0, 5000)), kcal: Math.round(faixa(n(i.kcal), 0, 9000)),
    p: +faixa(n(i.p), 0, 900).toFixed(1), c: +faixa(n(i.c), 0, 1500).toFixed(1), gord: +faixa(n(i.gord), 0, 900).toFixed(1),
  }));

  const VAZIO = () => ({ v: 1, perfil: null, pesos: [], refeicoes: [], treinos: [], sugestoes: {} });
  const T = /^\d{4}-\d\d-\d\dT\d\d:\d\d$/, D = /^\d{4}-\d\d-\d\d$/, ID = /^[a-z0-9]{1,24}$/;
  function conferir(o) {
    if (!o || typeof o !== 'object' || !Array.isArray(o.refeicoes)) return null;
    const r = VAZIO(), p = o.perfil, lista = x => Array.isArray(x) ? x.filter(i => i && typeof i === 'object') : [];
    if (p && n(p.altura) && n(p.idade)) r.perfil = {
      sexo: p.sexo === 'f' ? 'f' : 'm', idade: n(p.idade), idadeEm: n(p.idadeEm) || new Date().getFullYear(), altura: n(p.altura),
      gordura: n(p.gordura), fator: faixa(n(p.fator) || 1.2, 1.1, 2), objetivo: ['perder', 'manter', 'ganhar'].includes(p.objetivo) ? p.objetivo : 'manter',
      restricoes: texto(p.restricoes, 300) };
    r.pesos = lista(o.pesos).filter(x => D.test(x.d) && n(x.kg) > 0).map(x => ({ d: x.d, kg: n(x.kg) }));
    r.refeicoes = lista(o.refeicoes).filter(x => T.test(x.t) && ID.test(x.id)).map(x => ({ id: x.id, t: x.t, nome: texto(x.nome, 80) || 'Refeição', itens: itens(x.itens), foto: !!x.foto }));
    r.treinos = lista(o.treinos).filter(x => T.test(x.t) && ID.test(x.id)).map(x => ({ id: x.id, t: x.t, tipo: texto(x.tipo, 30), nome: texto(x.nome, 80) || 'Treino', min: n(x.min), kcal: Math.round(faixa(n(x.kcal), 0, 9000)) }));
    if (o.sugestoes && typeof o.sugestoes === 'object') for (const [k, s] of Object.entries(o.sugestoes)) if ((D.test(k) || k === 'periodo') && s && T.test(s.t)) r.sugestoes[k] = sugestao(s, s.t, texto(s.marca, 40));
    return r;
  }
  const sugestao = (s, t, marca) => ({
    t, marca, analise: texto(s.analise, 900), dica: texto(s.dica, 400),
    proximas: (Array.isArray(s.proximas) ? s.proximas : []).slice(0, 5).filter(x => x && typeof x === 'object')
      .map(x => ({ hora: /^\d\d:\d\d$/.test(x.hora) ? x.hora : '', nome: texto(x.nome, 60) || 'Refeição', itens: itens(x.itens) })).filter(x => x.itens.length),
    pontos: (Array.isArray(s.pontos) ? s.pontos : []).map(x => texto(x, 300)).filter(Boolean).slice(0, 6),
  });

  /** Inclinação da balança, em graus: positivo pende para o gasto. */
  const inclinacao = r => r.gasto ? faixa((r.gasto - r.comeu.kcal) / r.gasto, -1, 1) * 13 : 0;
  const vezes = (l, k) => l.map(i => ({ ...i, g: Math.round(i.g * k), kcal: Math.round(i.kcal * k), p: +(i.p * k).toFixed(1), c: +(i.c * k).toFixed(1), gord: +(i.gord * k).toFixed(1) }));

  return { inclinacao, vezes, n, faixa, dia, agora, somaDias, TREINOS, kcalTreino, pesoEm, tmb, idade, somar, resumo, periodo, json, itens, conferir, sugestao, VAZIO };
})();
if (typeof module !== 'undefined') module.exports = Calc;
