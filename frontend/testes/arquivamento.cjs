const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const ts = require('typescript');

test('itens: filtros, arquivamento com CSRF, conflitos e sessão sem reenvio', async () => {
  const fonte = fs.readFileSync(require.resolve('../src/services/api.ts'), 'utf8');
  const js = ts.transpileModule(fonte, {compilerOptions: {module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022}}).outputText;
  const modulo = {exports: {}};
  new Function('exports', js)(modulo.exports);
  const api = modulo.exports, anterior = global.fetch;
  let chamadas = [], codigo = 200, negarCsrf = false, expiracoes = 0;
  const parar = api.observarSessaoExpirada(() => expiracoes++);
  try {
    global.fetch = async (url, opcoes) => {
      chamadas.push({url, opcoes});
      const csrf = url.endsWith('/csrf');
      return new Response(JSON.stringify(csrf ? {headerName: 'X-CSRF-TOKEN', token: 'fixture'} :
        codigo === 200 ? {id: 3, arquivado: true} : {detail: 'Não é possível arquivar um item com empréstimos abertos.'}),
      {status: csrf ? (negarCsrf ? 401 : 200) : codigo});
    };
    await api.listarItens(); await api.listarItens('arquivados'); await api.listarItens('todos');
    assert.deepEqual(chamadas.map(c => c.url), ['/api/itens', '/api/itens?situacao=arquivados', '/api/itens?situacao=todos']);
    chamadas = [];
    assert.equal((await api.definirItemArquivado(3, true)).arquivado, true);
    assert.equal(chamadas[1].url, '/api/itens/3/arquivamento');
    assert.equal(chamadas[1].opcoes.method, 'PUT');
    assert.equal(chamadas[1].opcoes.headers['X-CSRF-TOKEN'], 'fixture');
    assert.deepEqual(JSON.parse(chamadas[1].opcoes.body), {arquivado: true});
    for (const [status, mensagem] of [[409, /empréstimos abertos/], [403, /permissão/], [404, /não encontrado/]]) {
      codigo = status;
      await assert.rejects(api.definirItemArquivado(3, false), mensagem);
      assert.equal(expiracoes, 0);
    }
    codigo = 401; chamadas = [];
    await assert.rejects(api.definirItemArquivado(3, false), /sessão expirou/);
    assert.equal(expiracoes, 1);
    assert.equal(chamadas.filter(c => c.opcoes?.method === 'PUT').length, 1);
    api.limparSessao();
    assert.equal(chamadas.length, 2);
    negarCsrf = true; chamadas = [];
    await assert.rejects(api.definirItemArquivado(3, true), /sessão expirou/);
    assert.equal(expiracoes, 2);
    assert.equal(chamadas.length, 1, 'CSRF expirado não envia a escrita');
  } finally { parar(); global.fetch = anterior; }
});
