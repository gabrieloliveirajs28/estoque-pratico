// Executa o serviço TypeScript com fetch controlado, sem navegador ou banco.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const ts = require('typescript');

test('sessão: 401, 403, credenciais, respostas atrasadas e ausência de reenvio', async () => {
  const fonte = fs.readFileSync(require.resolve('../src/services/api.ts'), 'utf8');
  const js = ts.transpileModule(fonte, { compilerOptions: { module: ts.ModuleKind.CommonJS } }).outputText;
  const modulo = { exports: {} };
  new Function('exports', js)(modulo.exports);
  const api = modulo.exports;
  const fetchOriginal = global.fetch;
  let expiracoes = 0;
  const parar = api.observarSessaoExpirada(() => expiracoes++);
  const resposta = (status, dados = {}) => new Response(JSON.stringify(dados), { status });
  try {
    for (const consulta of ['consultarDashboard', 'listarUsuarios', 'listarItens',
      'listarMovimentacoes', 'listarSaidas', 'listarEmprestimos']) {
      global.fetch = async () => resposta(401);
      const antes = expiracoes;
      await assert.rejects(api[consulta](), /Sua sessão expirou/);
      assert.equal(expiracoes, antes + 1, consulta);
      global.fetch = async () => resposta(403);
      await assert.rejects(api[consulta](), /permissão/);
      assert.equal(expiracoes, antes + 1, '403 mantém a sessão');
    }
    const antes = expiracoes;
    global.fetch = async url => resposta(url.endsWith('/csrf') ? 200 : 401,
      { headerName: 'X-CSRF-TOKEN', token: 'teste' });
    await assert.rejects(api.entrar('teste@local', 'invalida'), /E-mail ou senha inválidos/);
    assert.equal(expiracoes, antes, 'login inválido não dispara expiração');
    assert.equal(await api.usuarioAtual(), null);

    let terminar;
    global.fetch = () => new Promise(resolve => { terminar = resolve; });
    const antiga = api.listarItens();
    api.limparSessao();
    terminar(resposta(401));
    await assert.rejects(antiga, /sessão anterior/);
    assert.equal(expiracoes, antes, '401 antigo não encerra sessão nova');

    let escritas = 0;
    global.fetch = async (url, opcoes) => {
      if (opcoes?.method === 'POST') escritas++;
      return resposta(url.endsWith('/csrf') ? 200 : 401,
        { headerName: 'X-CSRF-TOKEN', token: 'teste' });
    };
    await assert.rejects(api.registrarSaida(1, 2), /Sua sessão expirou/);
    assert.equal(escritas, 1);
    api.limparSessao();
    assert.equal(escritas, 1, 'nova sessão não reenvia a retirada');

    global.fetch = () => new Promise(resolve => { terminar = resolve; });
    const pendente = api.registrarEntrada(1, 2);
    api.limparSessao();
    terminar(resposta(200, { headerName: 'X-CSRF-TOKEN', token: 'antigo' }));
    await assert.rejects(pendente, /sessão anterior/);
    assert.equal(escritas, 1, 'CSRF da sessão anterior não autoriza escrita');
  } finally {
    parar();
    global.fetch = fetchOriginal;
  }
});
