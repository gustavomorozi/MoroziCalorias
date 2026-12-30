const t = require('node:test'), a = require('node:assert'), C = require('../assets/calculo.js');
const D = () => ({ ...C.VAZIO(), perfil: { sexo: 'm', idade: 30, idadeEm: 2026, altura: 180, gordura: 0, fator: 1.2, objetivo: 'manter' }, pesos: [{ d: '2026-12-01', kg: 80 }, { d: '2026-12-20', kg: 78 }] });
t('basal', () => { const p = D().perfil; a.equal(C.tmb(p, 80, '2026-12-30'), 1780); a.equal(C.tmb({ ...p, sexo: 'f' }, 80, '2026-12-30'), 1614); a.equal(Math.round(C.tmb({ ...p, gordura: 20 }, 80, '2026-12-30')), 1752); a.equal(C.idade(p, '2027-02-01'), 31); });
t('treino sem o repouso', () => a.equal(C.kcalTreino(10.3, 60, 80), 744));
t('dia usa o peso da época, treino e meta', () => {
  const d = D(); d.refeicoes.push({ id: 'a', t: '2026-12-10T12:00', nome: 'x', itens: [{ kcal: 700, p: 40, c: 80, gord: 20 }] }); d.treinos.push({ id: 'b', t: '2026-12-10T19:00', kcal: 500 });
  const r = C.resumo(d, '2026-12-10'); a.equal(r.kg, 80); a.equal(r.gasto, 2636); a.equal(r.saldo, -1936); a.equal(r.meta.kcal, 2636);
  a.ok(Math.abs(r.meta.p * 4 + r.meta.c * 4 + r.meta.gord * 9 - r.meta.kcal) < 12);
  d.perfil.objetivo = 'perder'; const q = C.resumo(d, '2026-12-11'); a.ok(q.meta.kcal >= q.tmb);
  const p = C.periodo(d, '2026-12-11', 7); a.equal(p.n, 1); a.equal(C.periodo(d, '2026-12-10', 7), null);
});
t('json no meio do texto', () => { a.deepEqual(C.json('<think>{"x":1}</think>claro! ```json\n{"a":"}\\"","b":{"c":2}}\n``` fim'), { a: '}"', b: { c: 2 } }); a.equal(C.json('nada {'), null); a.deepEqual(C.json('{ruim} {"ok":1}'), { ok: 1 }); });
t('dado de fora é conferido', () => { a.equal(C.conferir({}), null); const r = C.conferir({ refeicoes: [{ id: '../x', t: '2026-12-10T12:00' }, { id: 'ab', t: '2026-12-10T12:00', itens: [{ kcal: '1e9', g: 'abc' }, null] }] }); a.equal(r.refeicoes.length, 1); a.equal(r.refeicoes[0].itens[0].kcal, 9000); a.equal(r.refeicoes[0].itens[0].g, 0); });
t('datas', () => { a.equal(C.somaDias('2026-12-31', 1), '2027-01-01'); a.equal(C.somaDias('2026-03-01', -1), '2026-02-28'); });
