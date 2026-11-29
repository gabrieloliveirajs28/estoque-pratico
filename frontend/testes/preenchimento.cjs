// Valida as decisões de descarte, envio e recarga sem navegador nem banco.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const ts = require('typescript');
const fonte = fs.readFileSync(require.resolve('../src/services/protecaoPreenchimento.ts'), 'utf8');
const js = ts.transpileModule(fonte, {compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
const modulo = {exports:{}};
new Function('exports',js)(modulo.exports);
const protecao = modulo.exports;

async function ambiente(executar) {
  const chamadas = {confirmacoes:0,avisos:0,aceitar:false};
  const parar=protecao.configurarAviso(async enviando=>{
    if(enviando) chamadas.avisos++; else chamadas.confirmacoes++;
    return chamadas.aceitar;
  });
  protecao.limparPreenchimentos();
  try { await executar(chamadas); }
  finally { protecao.limparPreenchimentos(); parar(); }
}

test('formulário limpo ou retornado à origem permite sair sem confirmação',()=>ambiente(async c=>{
  const id=Symbol();
  protecao.registrarPreenchimento(id,false,false);
  assert.equal(await protecao.confirmarSaida(),true);
  protecao.registrarPreenchimento(id,true,false);
  protecao.registrarPreenchimento(id,false,false);
  assert.equal(await protecao.confirmarSaida(),true);
  assert.equal(c.confirmacoes,0);
}));

test('cancelar preserva a proteção; aceitar permite descartar sem limpar outros formulários',()=>ambiente(async c=>{
  const a=Symbol(), b=Symbol();
  protecao.registrarPreenchimento(a,true,false);
  protecao.registrarPreenchimento(b,true,false);
  assert.equal(await protecao.confirmarSaida(),false);
  c.aceitar=true;
  assert.equal(await protecao.confirmarSaida(),true);
  protecao.removerPreenchimento(a);
  c.aceitar=false;
  assert.equal(await protecao.confirmarSaida(),false);
  protecao.removerPreenchimento(b);
  assert.equal(await protecao.confirmarSaida(),true);
  assert.equal(c.confirmacoes,3);
}));

test('envio em andamento bloqueia descarte sem pedir confirmação de perda',()=>ambiente(async c=>{
  protecao.registrarPreenchimento(Symbol(),false,true);
  c.aceitar=true;
  assert.equal(await protecao.confirmarSaida(),false);
  assert.equal(await protecao.confirmarDescarte(true,true),false);
  assert.equal(c.avisos,2);
  assert.equal(c.confirmacoes,0);
}));

test('beforeunload avisa somente enquanto há alteração ou envio',()=>ambiente(()=>{
  const id=Symbol();
  let impedido=0;
  const evento={preventDefault:()=>impedido++,returnValue:'original'};
  protecao.avisarAntesDeSair(evento);
  assert.equal(impedido,0);
  protecao.registrarPreenchimento(id,true,false);
  protecao.avisarAntesDeSair(evento);
  assert.equal(impedido,1);
  assert.equal(evento.returnValue,'');
  protecao.registrarPreenchimento(id,false,true);
  protecao.avisarAntesDeSair(evento);
  assert.equal(impedido,2);
  protecao.limparPreenchimentos();
  protecao.avisarAntesDeSair(evento);
  assert.equal(impedido,2);
}));
