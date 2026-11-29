// Formato e proteção do arquivo; não usa navegador nem banco.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const ts = require('typescript');
const fonte = fs.readFileSync(require.resolve('../src/services/csv.ts'), 'utf8');
const js = ts.transpileModule(fonte, {compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
const modulo = {exports:{}};
new Function('exports', js)(modulo.exports);
const {gerarCsv} = modulo.exports;

test('CSV preserva acentos, separadores, aspas e linhas dentro da célula', () => {
  assert.equal(gerarCsv(['Nome', 'Categoria'], [['Corda; "Ação", azul\n5 m', 'Resgate']]),
    '\uFEFF"Nome";"Categoria"\r\n"Corda; ""Ação"", azul\n5 m";"Resgate"\r\n');
});

test('textos com prefixos de fórmula ou controles são neutralizados', () => {
  for (const texto of ['=1+1', '+1', '-2', '@SOMA(A1)', '  =1', '\t=1', '\r+2', '\n@A1', '\u0000=1', '\ttexto']) {
    assert.equal(gerarCsv(['Texto'], [[texto]]), `\uFEFF"Texto"\r\n"'${texto}"\r\n`);
  }
  assert.equal(gerarCsv(['=Coluna'], [['Corda = segura']]), '\uFEFF"\'=Coluna"\r\n"Corda = segura"\r\n');
});

test('números, zero e referências ausentes mantêm seu valor, sem inventar colunas', () => {
  assert.equal(gerarCsv(['Número', 'Saldo', 'Origem'], [[1, 0, null], [2, -3, '004']]),
    '\uFEFF"Número";"Saldo";"Origem"\r\n"1";"0";""\r\n"2";"-3";"004"\r\n');
  assert.equal(gerarCsv(['Item'], []), '\uFEFF"Item"\r\n');
});

test('download entrega Blob UTF-8, nome CSV e libera o endereço depois do clique', async () => {
  let blob, temporizador, removido=false, clicado=false, revogado=false;
  const link={click(){clicado=true;},remove(){removido=true;}};
  const baixar = new Function('exports','document','URL','window',js+'; return exports.baixarCsv;')({},
    {createElement(tag){assert.equal(tag,'a');return link;},body:{append(el){assert.equal(el,link);}}},
    {createObjectURL(arquivo){blob=arquivo;return 'blob:teste';},revokeObjectURL(url){assert.equal(url,'blob:teste');revogado=true;}},
    {setTimeout(acao,tempo){assert.equal(tempo,1000);temporizador=acao;}});
  baixar('resgate-estoque.csv',['Nome'],[['Ação; "A"']]);
  assert.equal(link.download,'resgate-estoque.csv'); assert.equal(link.href,'blob:teste');
  assert.equal(blob.type,'text/csv;charset=utf-8');
  assert.deepEqual([...new Uint8Array(await blob.arrayBuffer()).slice(0,3)],[239,187,191]);
  assert.equal(await blob.text(),'"Nome"\r\n"Ação; ""A"""\r\n');
  assert.ok(clicado && removido && !revogado);
  temporizador(); assert.equal(revogado,true);
});
