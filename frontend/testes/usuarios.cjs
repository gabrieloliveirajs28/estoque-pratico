const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const ts=require('typescript');

test('administração: contratos, mensagens, revogação durante CSRF e ausência de reenvio',async()=>{
  const fonte=fs.readFileSync(require.resolve('../src/services/api.ts'),'utf8');
  const js=ts.transpileModule(fonte,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
  const modulo={exports:{}}; new Function('exports',js)(modulo.exports);
  const api=modulo.exports, fetchAnterior=global.fetch;
  let expiracoes=0, chamadas=[], status=200, negarCsrf=false;
  const parar=api.observarSessaoExpirada(()=>expiracoes++);
  const dados={id:2,nome:'Nome',email:'nome@teste.local',perfil:'FUNCIONARIO',ativo:true};
  try {
    global.fetch=async(url,opcoes)=>{
      chamadas.push({url,opcoes});
      const csrf=url.endsWith('/csrf');
      return new Response(JSON.stringify(csrf?{headerName:'X-CSRF-TOKEN',token:'fixture'}:
        status===200?dados:{detail:'E-mail já cadastrado, inclusive em contas inativas.'}),
        {status:csrf?(negarCsrf?401:200):status});
    };
    assert.deepEqual(await api.atualizarUsuario(2,{nome:dados.nome,email:dados.email,perfil:dados.perfil}),dados);
    assert.equal(chamadas[1].url,'/api/usuarios/2');
    assert.equal(chamadas[1].opcoes.method,'PUT');
    assert.equal(chamadas[1].opcoes.headers['X-CSRF-TOKEN'],'fixture');
    assert.deepEqual(JSON.parse(chamadas[1].opcoes.body),{nome:dados.nome,email:dados.email,perfil:dados.perfil});
    chamadas=[];
    await api.definirUsuarioAtivo(2,false);
    assert.equal(chamadas[1].url,'/api/usuarios/2/situacao');
    assert.deepEqual(JSON.parse(chamadas[1].opcoes.body),{ativo:false});
    for(const [codigo,mensagem] of [[409,/inclusive em contas inativas/],[403,/gerente ativo/],[404,/não encontrado/],[400,/Confira/],[500,/Atualize a lista/]]){
      status=codigo;
      await assert.rejects(api.definirUsuarioAtivo(2,false),mensagem);
      assert.equal(expiracoes,0);
    }
    status=401; chamadas=[];
    await assert.rejects(api.definirUsuarioAtivo(2,false),/sessão expirou/);
    assert.equal(expiracoes,1);
    assert.equal(chamadas.filter(c=>c.opcoes?.method==='PUT').length,1);
    api.limparSessao();
    assert.equal(chamadas.length,2,'nova sessão não repete a escrita');
    negarCsrf=true; chamadas=[];
    await assert.rejects(api.definirUsuarioAtivo(2,true),/sessão expirou/);
    assert.equal(expiracoes,2);
    assert.equal(chamadas.length,1,'401 no CSRF não envia PUT');
  } finally {parar();global.fetch=fetchAnterior;}
});
