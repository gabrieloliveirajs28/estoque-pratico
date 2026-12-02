# Resgate Prático

Para publicar a demonstração Estoque Prático, consulte o [guia de implantação no Render](deploy/README.md).

Sistema web acadêmico para controle de materiais e equipamentos de um centro de treinamento de bombeiros e resgate.

O projeto possui login, sessão, alteração da própria senha, controle básico de usuários, Dashboard, cadastro e consulta de estoque, entradas, saídas, empréstimos e devoluções com histórico. Os perfis são `GERENTE` e `FUNCIONARIO`.

## Tecnologias

- Frontend: React, TypeScript e Vite
- Backend: Java 17, Spring Boot, Spring Security e Maven
- Banco de dados: PostgreSQL com Spring Data JPA e Hibernate
- Comunicação: API REST em JSON

## Estrutura

```text
frontend/  Aplicação React executada no navegador
backend/   API REST Spring Boot
```

## Pré-requisitos

- Node.js 20.19 ou superior
- Java JDK 17 ou superior
- PostgreSQL em execução

Não é necessário instalar Maven, pois o backend inclui o Maven Wrapper.

**Sem PostgreSQL, o backend não inicia.** O login consulta a tabela de usuários durante a inicialização. No Windows, obtenha o instalador na [página oficial do PostgreSQL](https://www.postgresql.org/download/windows/) e confirme que o serviço está em execução antes de iniciar a aplicação.

## Preparar o banco e o primeiro gerente

Crie um banco de dados vazio chamado `resgate_pratico` no PostgreSQL. Se o comando `psql` estiver disponível:

```powershell
psql -U postgres -c "CREATE DATABASE resgate_pratico;"
```

Se `psql` não estiver no `PATH`, crie o banco pelo pgAdmin instalado junto com o PostgreSQL. Confira se a porta local está aceitando conexões:

```powershell
Test-NetConnection localhost -Port 5432
```

O resultado esperado é `TcpTestSucceeded : True`. Se o servidor usar outra porta ou outro computador, ajuste `DB_URL` no comando abaixo.

Antes de iniciar o backend pela primeira vez, configure as variáveis de ambiente no terminal. Substitua as credenciais de exemplo pelas suas e não as coloque no repositório:

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/resgate_pratico'
$env:DB_USERNAME = 'postgres'
$env:DB_PASSWORD = 'senha_do_postgres'
$env:BOOTSTRAP_MANAGER_NAME = 'Gerente inicial'
$env:BOOTSTRAP_MANAGER_EMAIL = 'gerente@exemplo.com'
$env:BOOTSTRAP_MANAGER_PASSWORD = 'senha_do_gerente'
```

Execute `mvnw.cmd` **no mesmo terminal** em que definiu essas variáveis. Se iniciar pela IDE, configure as mesmas variáveis na configuração de execução da IDE; variáveis definidas em outro PowerShell não são transferidas para ela.

Se não houver usuários, o backend cria o primeiro gerente com esses dados. A senha é armazenada como hash BCrypt. Depois da primeira criação, as variáveis do gerente deixam de ser usadas para cadastrar contas adicionais.

Preencher outro e-mail ou senha no script de inicialização não altera uma conta existente. Para trocar uma senha conhecida, use **Minha conta → Alterar senha** depois de entrar no sistema.

## Executar o backend

No PowerShell:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

No Windows, se ainda não configurou as variáveis de ambiente, use `.\iniciar-local.ps1` na pasta `backend`. O script solicita a senha do PostgreSQL, o e-mail e a senha do primeiro gerente no terminal e não grava esses dados em arquivos. O banco `resgate_pratico` deve existir antes da execução.

No Linux ou macOS:

```bash
cd backend
./mvnw spring-boot:run
```

O backend ficará disponível em `http://localhost:8080`.

Ao executar pela IDE, selecione a classe `br.com.resgatepratico.ResgatePraticoApplication`. A classe `BackendApplication` não faz parte desta pasta do projeto.

Ao iniciar, o Hibernate cria ou atualiza as tabelas `usuarios`, `itens`, `movimentacoes` e `emprestimos`. A coluna `itens.retornavel` começa com `false` nos itens já cadastrados.

Na E12, `itens.arquivado` também começa com `false`: os cadastros existentes permanecem ativos. O arquivamento preserva os registros e permite reativação.

Na E11, `usuarios.ativo` tem default `true` e `usuarios.versao_acesso` tem
default `0`, ambos obrigatórios. Assim, a atualização de um banco anterior
mantém suas contas ativas e preserva os cadastros existentes. Novas
inicializações preservam os estados e as versões já gravados. A atualização
foi conferida em base isolada; o banco da equipe não foi acessado nesta rodada.

Depois da preparação das tabelas, o Spring executa `backend/src/main/resources/db/ajustar-tipos-movimentacao.sql`. O script substitui de forma atômica a restrição `movimentacoes_tipo_check` para aceitar `ENTRADA`, `SAIDA` e `DEVOLUCAO`. Pode ser reaplicado e preserva as linhas existentes. A configuração `spring.jpa.defer-datasource-initialization=true` garante que a tabela exista antes desse ajuste.

Se a inicialização mostrar `Connection to localhost:5432 refused` e depois `Unable to determine Dialect without JDBC metadata`, verifique primeiro o serviço PostgreSQL, a porta e `DB_URL`. O erro sobre dialeto aparece porque o Hibernate não conseguiu consultar o banco; definir manualmente um dialeto não restabelece a conexão.

## Testar a API

Com o backend em execução, acesse `http://localhost:8080/api/health` no navegador ou execute:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

Resposta esperada:

```json
{"status":"UP"}
```

## Executar o frontend

Em outro terminal:

```powershell
cd frontend
npm install
npm run dev
```

Abra o endereço informado pelo Vite, normalmente `http://localhost:5173`.

### Endereços das seções e sessão

As seções usam `#/dashboard`, `#/estoque`, `#/entradas`, `#/saidas`,
`#/emprestimos`, `#/movimentacoes`, `#/usuarios` e `#/conta`. Por exemplo,
`http://localhost:5173/#/estoque` pode ser aberto diretamente. Recarregar,
voltar e avançar preservam a seção. Essa navegação por fragmento funciona no
Vite e na prévia estática sem regras de reescrita de caminhos no servidor.

Sem sessão, o endereço mostra o login e abre a seção solicitada após autenticar.
Funcionários que tentam abrir Entradas, Movimentações ou Usuários são encaminhados ao Dashboard
com aviso. As permissões também continuam sendo verificadas no backend.

Quando uma requisição protegida retorna 401, a interface limpa os dados da conta
e os formulários, apresenta o login e informa que a sessão expirou. O endereço
da seção é mantido. Nenhuma operação é reenviada após entrar novamente; confira
o histórico antes de repetir uma movimentação. Respostas 403 continuam indicando
falta de permissão ou problema de CSRF, sem encerrar a sessão automaticamente.

Teste do serviço de sessão, sem banco: na raiz, execute
`node --test frontend/testes/sessao.cjs` depois de instalar as dependências do frontend.

### Preenchimentos em andamento — E09

Cadastros e edições de itens, entradas/saídas, devoluções, cadastro de usuários
e Minha conta avisam antes de perder alterações reais ao navegar, sair da
conta ou cancelar/fechar um painel. **Continuar editando** mantém os dados;
**Descartar preenchimento** confirma a saída. Escape na confirmação também
mantém o preenchimento e devolve o foco. Durante um envio, a saída fica
bloqueada até sua conclusão, sem opção de descartar a requisição.

Abrir um formulário, usar filtros ou devolver os campos aos valores iniciais
não gera aviso. Um item pré-selecionado pelo atalho não é considerado mudança
até o preenchimento mudar. Após salvar com sucesso, a proteção é limpa. Após
erro, o preenchimento continua protegido. Usuários passa a montar somente na
seção correspondente, para descartar os campos após a confirmação em vez de
manter um formulário de senha oculto.

O aplicativo também registra `beforeunload` para recarga e fechamento enquanto
há preenchimento ou envio pendente. O navegador decide quando exibir esse
aviso e qual texto usar. Não há salvamento automático: os campos ficam apenas
na memória do formulário; o controle compartilhado guarda somente indicadores
booleanos, sem gravar senhas ou rascunhos em localStorage, sessionStorage ou
IndexedDB. Ao expirar a sessão, os dados protegidos continuam sendo removidos
imediatamente, sem transportar rascunhos para outra conta nem reenviar operações.

Teste local da proteção e sessão, sem banco:
`node --test frontend/testes/preenchimento.cjs frontend/testes/sessao.cjs`.

Para conferir em um banco isolado, preencha o nome de um novo item e tente
abrir outra seção. Continue editando e confirme que o texto permanece. Tente
novamente e descarte; ao voltar, o formulário deve estar vazio. Edite um item,
teste Cancelar/Fechar/Escape e salve uma alteração válida: depois do sucesso,
navegar não deve pedir confirmação. Repita em uma movimentação e uma devolução.
[Validação atual, evidências e limites da E09](docs/testes/e09-20261128/relatorio.md).

### Exportar consultas em CSV — E10

Estoque, Movimentações e Empréstimos oferecem **Exportar em CSV** depois de
carregar a consulta. O arquivo inclui **todo o resultado dos filtros atuais,
na mesma ordem da tela**. Não há paginação nessas consultas. Sem resultados,
o botão fica desabilitado; um período invertido impede a exportação do histórico.

O gerente exporta o histórico geral e os empréstimos de todos; o funcionário
exporta o estoque e somente os próprios empréstimos recebidos da API. As
colunas são selecionadas explicitamente e não incluem e-mail, senha, hash,
cookie ou token. O arquivo reflete a consulta carregada; para dados mais
recentes, atualize a consulta ou reabra o Estoque antes de exportar.

Formato: UTF-8 com BOM, separador **ponto e vírgula**, campos entre aspas e
aspas internas duplicadas. Datas usam o horário de Brasília. Textos iniciados
por sinais de fórmula recebem um apóstrofo de proteção, inclusive depois de
espaços/controles; esse apóstrofo pode aparecer em alguns importadores.

Para conferir, entre em uma conta de teste, aplique filtros e clique em
**Exportar estoque em CSV**, **Exportar movimentações em CSV** ou
**Exportar empréstimos em CSV**. Abra o arquivo na planilha; se necessário,
importe como UTF-8, delimitador `;` e qualificador `"`. Compare as linhas com
a consulta e confira que nomes como `=1+1` permanecem texto, sem fórmula.
Repita com funcionário: o CSV de empréstimos deve conter somente a sua conta.

Teste local do formato e do acionamento do download, com DOM simulado:
`node --test frontend/testes/csv.cjs`. A validação de 29/11/2026 passou em build,
testes e arquivos controlados. Na retomada após E11, **um CSV original do Estoque
foi capturado do navegador e conferido contra a API**. A abertura direta em
planilha e as demais capturas dessa retomada continuam pendentes por falha ou
restrição das ferramentas de interface.
[Resultados, arquivos alterados e roteiro da E10](docs/testes/e10-20261129/relatorio.md).
[Conferência complementar e CSV original](docs/testes/e10-20261129-complemento/relatorio.md).

### Administração de usuários — E11

Em **Usuários**, o gerente pode editar nome, e-mail e perfil, desativar e
reativar contas. A lista mantém as contas inativas com identificação explícita.
Desativar exige confirmação e preserva o cadastro, as movimentações e os
empréstimos; o gerente continua podendo registrar devoluções de conta inativa.
O e-mail de uma conta inativa continua ocupado. Editar o e-mail libera o
endereço anterior, preservando o ID da conta e seus vínculos.

Ninguém pode desativar a própria conta ou alterar seu próprio perfil. A API
protege essas regras e mantém pelo menos um gerente ativo, inclusive em
alterações simultâneas. Não existe exclusão de usuários ou redefinição de
senha de terceiros nesta entrega. A edição do cadastro não altera a senha.

Desativação, reativação e mudanças de e-mail/perfil incrementam uma versão de
acesso. Cada requisição compara a sessão com a conta no banco: conta inativa,
ausente ou com versão diferente recebe **401** e tem a sessão invalidada.
Reativar exige novo login com a senha atual; cookies anteriores continuam
inválidos. Alterar somente o nome mantém as sessões. Essa verificação bloqueia
as próximas requisições e não cancela uma operação que já estava em execução.

Ao alterar o próprio e-mail, o gerente volta ao login com o novo endereço
preenchido e usa sua senha atual. O frontend também trata 401 ao obter CSRF,
removendo o formulário anterior sem reenviar a operação. A proteção de
preenchimento da E09 foi aplicada à edição e à troca entre cadastro e painel.

Contrato: `PUT /api/usuarios/{id}` recebe `nome`, `email` e `perfil`;
`PUT /api/usuarios/{id}/situacao` recebe `ativo`. Ambos exigem gerente ativo,
sessão válida e CSRF. O resumo de usuário acrescenta `ativo`; senha/hash e
versão de acesso não são retornados. Conflitos de e-mail/autoproteção retornam
409, conta inexistente 404 e dados inválidos 400.

Para testar, use contas e banco exclusivos de teste: edite um funcionário,
desative e tente usar uma sessão já aberta; ela deve ser recusada na próxima
requisição. Reative e confira que só um novo login funciona. Repita com troca
de perfil e de e-mail. Tente desativar a própria conta e rebaixar o próprio
perfil: a API deve impedir. Confira que o histórico e as pendências continuam
consultáveis pelo gerente. O roteiro completo também testa concorrência e
atualização do esquema anterior.

**Validação de 29/11/2026:** build, dez testes frontend, 66 testes Maven,
34 conferências registradas de API, atualização de esquema e 19 conferências
de interface passaram em ambiente isolado. A conferência após reiniciar a API
preservou contas inativas e versões. Trocas de perfil/e-mail e reativação
efetivas foram conferidas pela API; a interface foi exercitada em edição de
nomes, desativação, confirmação/cancelamento, teclado, tela estreita e 401.
[Evidências, arquivos alterados e limites da E11](docs/testes/e11-20261129/relatorio.md).

## Itens no backend

Cada item possui `nome`, `categoria`, `quantidadeDisponivel`, `retornavel` e `arquivado`. Ao cadastrar, a quantidade começa em `0` e o item fica ativo; a edição altera o cadastro sem mudar o saldo nem a situação. O saldo aumenta pelas entradas e devoluções e diminui pelas saídas, sem poder ficar negativo.

Gerente pode cadastrar e editar itens. Gerente e funcionário podem consultar. As rotas exigem sessão autenticada; `POST` e `PUT` também exigem o token de `/api/auth/csrf`.

```text
GET  /api/itens       Lista os itens ativos por nome e número
GET  /api/itens?situacao=arquivados  Lista os arquivados
GET  /api/itens?situacao=todos       Lista ativos e arquivados
GET  /api/itens/{id}  Consulta um item
POST /api/itens       Cadastra um item (GERENTE)
PUT  /api/itens/{id}  Edita nome, categoria e opção retornável (GERENTE)
PUT  /api/itens/{id}/arquivamento  Arquiva ou reativa (GERENTE)
```

Corpo do cadastro e da edição: `{"nome":"Corda","categoria":"Equipamentos","retornavel":true}`. Se `retornavel` for omitido, o cadastro novo usa `false` e a edição preserva a opção atual. A resposta também contém `id`, `quantidadeDisponivel` e `arquivado`.

### Arquivamento de itens — E12

Regra definida em 01/12/2026: somente o gerente arquiva e reativa. Para arquivar,
o saldo deve ser zero e não pode haver empréstimo aberto do item. A API devolve
409 com a condição pendente quando a regra impede a operação. O corpo é
`{"arquivado":true}` para arquivar ou `{"arquivado":false}` para reativar, com
sessão e CSRF. Repetir a mesma situação não altera o saldo nem cria movimentação.

No Estoque, **Situação** oferece Ativos (padrão), Arquivados e Todos, combinada
com os demais filtros. O gerente confirma **Arquivar** ou **Reativar** em um
painel. Arquivados não oferecem edição, entrada ou saída; a API também bloqueia
essas operações, inclusive quando a tela estava aberta antes do arquivamento.
As seleções de entrada e saída recebem somente ativos. O CSV do Estoque inclui
a coluna **Situação** e segue a consulta filtrada.

O histórico, as saídas e os empréstimos permanecem consultáveis. Se um registro
legado já estiver arquivado com pendência, as devoluções continuam possíveis,
com as mesmas permissões e limites, e seu saldo é preservado ao reativar.
Os contadores de itens do Dashboard consideram somente ativos; movimentos e
pendências continuam considerando também o histórico dos arquivados.

Para testar: arquive um item com saldo zero e sem empréstimos; confira que ele
sai da lista Ativos e aparece em Arquivados; reative e confira as ações de
estoque. Tente arquivar outro item com saldo ou empréstimo aberto: a API deve
recusar e a tela deve explicar a condição, sem alterar saldo ou histórico.
Funcionários consultam os filtros, mas não recebem ações de arquivamento.

Para conferir a leitura no banco real, reinicie o backend, entre como Gerente no frontend e abra `http://localhost:5173/api/itens` na mesma janela do navegador. Antes de cadastrar itens, a resposta esperada é `[]`.

## Tela de estoque — Semana 2

Depois do login, a tela inicial é **Dashboard**. Abra **Estoque** na navegação para consultar nome, categoria e quantidade disponível e buscar por nome ou categoria. Gerente e funcionário podem consultar; em telas estreitas, a tabela permite rolagem horizontal.

O gerente também vê o formulário **Cadastrar item** e o botão **Editar** em cada linha. Ao editar, o formulário recebe os dados do item; **Salvar alterações** atualiza a linha, e **Cancelar edição** descarta o preenchimento sem enviar uma alteração. A quantidade não é um campo editável. A seção **Usuários** continua disponível para o gerente pela navegação acima do estoque.

As chamadas de estoque ficam em `frontend/src/services/api.ts` e a tela em `frontend/src/components/Estoque.tsx`. O formulário envia nome, categoria e a opção retornável e usa o token CSRF nas operações de escrita. As permissões continuam sendo verificadas pelo backend.

### Consulta do estoque — E04

Gerente e funcionário podem combinar a busca com os filtros **Categoria**,
**Retornável** (Todos, Sim ou Não) e **Disponibilidade** (Todos, Com saldo ou
Sem estoque). Com saldo significa quantidade maior que zero; Sem estoque,
quantidade igual a zero. A contagem mostra quantos cadastros correspondem ao
conjunto selecionado. Desde a E12, **Limpar filtros** restaura a lista de ativos.

Cada saldo recebe também a indicação textual Com saldo ou Sem estoque. Um
estoque sem cadastros apresenta uma mensagem diferente de uma consulta sem
resultados. Os filtros são locais à tela e voltam ao padrão ao sair dela ou
recarregar, exceto quando o endereço contém o filtro inicial da E08; nesse
caso, a recarga reaplica Sem estoque. Desde a E12, o Estoque solicita
`situacao=todos` e filtra localmente; as operações solicitam somente ativos.

No formulário do gerente, Categoria oferece sugestões dos textos já cadastrados
e aceita uma categoria nova. Não existe um cadastro separado de categorias.
Ao salvar um cadastro ou uma edição com sucesso, a tela limpa os filtros para
exibir o item salvo. A edição continua sem campo de saldo e os novos itens
começam em zero. [Validação da E04 e roteiro de repetição](docs/testes/e04-20261116/relatorio.md).

### Operações a partir do item — E05

Na linha do estoque, **Registrar saída** abre a operação com o item selecionado.
O gerente também pode usar **Registrar entrada**. O endereço inclui o item,
por exemplo `#/saidas?item=1`; recarregar mantém o item indicado e limpa a
quantidade preenchida. A lista de itens do formulário continua disponível para
escolher outro. Um identificador inexistente mostra aviso e exige nova seleção.

O formulário mostra saldo consultado, prévia após a quantidade informada e aviso
quando a saída abrir um empréstimo. A prévia depende do saldo carregado; somente
o backend confirma a operação. Após erro, item e quantidade são mantidos. Confira
o estoque e o histórico antes de tentar novamente se houver dúvida sobre uma
gravação. Entrar novamente nunca reenvia uma operação.

**Editar** no estoque e **Devolver** nos empréstimos abrem um painel sobre a
lista. O foco entra no primeiro campo; Fechar, Cancelar ou Escape devolvem o
foco ao botão de origem. Durante a gravação, os campos e botões ficam bloqueados
e o painel aguarda a resposta. Ao concluir uma devolução total, o foco vai para
a confirmação, pois o empréstimo deixa de oferecer o botão Devolver.
[Evidências e roteiro da E05](docs/testes/e05-20261116/relatorio.md).

### Movimentações gerais — E06

O gerente pode abrir **Movimentações**, em `#/movimentacoes`, para consultar
entradas, saídas e devoluções. Os filtros por data inicial/final, item, tipo e
autor podem ser combinados. As datas seguem o horário de Brasília e incluem
os dois dias informados; um limite pode ficar em branco. Limpar filtros volta
ao histórico completo. Atualizar preserva os filtros; sair da seção ou
recarregar volta ao padrão.

A ordem é da movimentação mais recente para a mais antiga, com desempate pelo
maior número de registro. Os filtros usam IDs; os números ao lado dos nomes
permitem distinguir itens ou pessoas com nomes iguais. As opções vêm dos
registros existentes no histórico.

**Ver vínculos**, nas saídas e devoluções, mostra a retirada original e suas
devoluções, mesmo que estejam fora dos filtros da tabela. O painel identifica
o responsável pela retirada e o autor de cada devolução separadamente.
Uma saída sem devoluções mostra essa ausência, sem presumir que exista um
empréstimo para ela.

Reinicie o backend e compile/atualize o frontend para usar a E06. O DTO mantém
os campos anteriores e acrescenta `responsavelId`, `emprestimoId` e
`saidaOrigemId`; os dois últimos identificam os vínculos de uma devolução e
ficam nulos nos outros tipos. Não há alteração de esquema ou de permissões:
o histórico geral permanece exclusivo do gerente. A consulta carrega a lista
completa e aplica os filtros no navegador.
[Validação, evidências e roteiro da E06](docs/testes/e06-20261124/relatorio.md).

### Teste manual com PostgreSQL

Inicie o PostgreSQL, o backend e o frontend conforme as instruções acima. Use itens de teste identificáveis, pois o cadastro grava no banco real.

1. Entre como Gerente e abra **Estoque**. Se o banco ainda não tiver itens, deve aparecer **Nenhum item cadastrado**.
2. Cadastre **Corda de teste**, categoria **Equipamentos**. A linha deve aparecer com quantidade `0` e uma mensagem de sucesso.
3. Clique em **Editar**, altere o nome para **Corda de resgate de teste** e salve. A linha deve mostrar o novo nome e manter a quantidade `0`.
4. Edite novamente, mude o nome e clique em **Cancelar edição**. A tabela deve manter o último valor salvo.
5. Busque por **Equipamentos** e depois por um texto inexistente. O primeiro filtro deve mostrar o item; o segundo deve informar que nenhum item foi encontrado para a busca.
6. Limpe a busca e recarregue a página. O item deve continuar com o nome e a categoria salvos, confirmando a persistência no banco.
7. Abra **Usuários** e confirme que o cadastro de usuários continua disponível.
8. Saia e entre como Funcionário. O estoque e a busca devem estar disponíveis; o formulário de itens, os botões de edição e a seção Usuários não devem aparecer.

### Validação desta etapa

O comando `npm run build` na pasta `frontend` passou. Também foram verificados em navegador, com respostas de API simuladas: cadastro, edição sem alteração de quantidade, cancelamento, busca, validação de campos, erros de gravação, recuperação de falha de leitura, navegação, troca de sessão entre perfis e layout em computador e celular. Esses testes não gravaram no PostgreSQL.

**Pendente no ambiente da equipe:** executar o roteiro manual acima com o backend e o PostgreSQL do projeto em execução. A leitura da API no banco já havia sido confirmada na Semana 1. Entradas, saídas e devoluções estão descritas nas seções abaixo.

## Entradas de estoque

O Gerente pode abrir **Entradas de estoque**, selecionar um item e informar a **Quantidade recebida**. A quantidade deve ser inteira e maior que zero. O saldo retornado pelo backend aparece na tela, junto com o histórico das entradas, da mais recente para a mais antiga. O responsável é obtido pela sessão e a data é gerada pelo backend; esses dados não são escolhidos no formulário. O Funcionário continua consultando o saldo na seção **Estoque**. Nesta etapa, o registro e o histórico de entradas são exclusivos do Gerente, com permissão verificada no backend.

Cada `Movimentacao` se relaciona com um `Item` e um `Usuario` responsável por meio de relações muitos-para-um: um item e um usuário podem participar de várias movimentações. O registro guarda o tipo `ENTRADA`, `SAIDA` ou `DEVOLUCAO`, a quantidade e o instante da operação. Os DTOs retornam apenas as informações necessárias, sem senhas ou hashes. Nomes exibidos no histórico correspondem aos nomes atuais dos cadastros relacionados. A tela de entradas exibe apenas o tipo `ENTRADA`; o endpoint geral de histórico, exclusivo do Gerente, retorna todos os tipos.

O saldo e a movimentação são salvos na mesma transação: se a gravação falhar, a operação é revertida. Durante uma entrada, o banco bloqueia a linha do item até a transação terminar. Outra entrada no mesmo item aguarda para ler o saldo atualizado. A edição do nome e da categoria usa o mesmo bloqueio para evitar sobrescrever um saldo com dados antigos. O sistema também recusa entradas que ultrapassem o limite de `2147483647` unidades do campo inteiro.

Rotas, ambas exclusivas do Gerente:

```text
POST /api/movimentacoes/entrada  Registra uma entrada (exige token CSRF)
GET  /api/movimentacoes          Consulta o histórico geral, mais recentes primeiro
```

Corpo da entrada: `{"itemId":1,"quantidade":5}`. Sucesso retorna `201` com `item` (incluindo o novo `quantidadeDisponivel`) e `movimentacao` (id, item, tipo, quantidade, data e nome do responsável). O histórico retorna os mesmos resumos de movimentação. Dados inválidos retornam `400`, item inexistente retorna `404`, ausência de autenticação retorna `401` com CSRF válido, e perfil sem permissão ou CSRF ausente retorna `403`. Números fracionados não são convertidos silenciosamente para quantidades inteiras.

O formulário fica bloqueado durante o envio. Se houver falha de conexão e a confirmação da operação não chegar, confira o estoque e o histórico antes de reenviar: a primeira operação pode ter sido gravada. O sistema não repete entradas automaticamente.

### Teste manual das entradas no PostgreSQL

1. Com o PostgreSQL ativo, reinicie o backend para criar a tabela `movimentacoes` e carregar as novas rotas. Atualize o frontend.
2. Entre como Gerente. Em **Estoque**, cadastre um item identificável de teste. A quantidade deve começar em `0`. Edite o nome, recarregue e confirme a persistência.
3. Abra **Entradas de estoque**, selecione esse item e registre `5`. O saldo deve passar a `5`, e o histórico deve mostrar item, quantidade, responsável e data.
4. Registre mais `2` para o mesmo item. O saldo deve passar a `7`, com duas linhas no histórico.
5. Volte ao **Estoque**, edite o nome e recarregue. A quantidade deve continuar em `7`. Abra novamente as entradas: o saldo e os registros devem continuar presentes.
6. Tente quantidades `0`, negativas e fracionadas. Elas devem ser rejeitadas sem alterar o saldo nem criar histórico.
7. Saia e entre como Funcionário. Ele deve ver o saldo `7` no estoque e não deve ver a seção de entradas.
8. Para conferir duas entradas simultâneas no PostgreSQL, abra a mesma conta de Gerente em duas janelas, selecione esse item em ambas e registre `1` em cada. Depois de atualizar, o saldo deve ser `9`, e devem existir quatro registros para esse item.

**Validação automatizada desta etapa:** `mvnw.cmd test` passou com **38 testes** (incluindo autenticação, itens e 19 testes de movimentações), e `npm run build` passou. A verificação da tela de entradas com API simulada foi repetida após compartilhar o formulário com as saídas. Ela cobre validação, permissão visual, CSRF, payload, saldo acumulado, histórico, falhas de negócio/servidor/conexão, bloqueio durante envio, recuperação de leitura, edição após entrada e layout em computador e celular. A validação em PostgreSQL está descrita na seção de saídas; a execução mais recente dos testes está na seção Dashboard.

### Arquivos desta etapa

- Backend: `model/Item.java`, `model/Movimentacao.java`, `model/TipoMovimentacao.java`, `repository/ItemRepository.java`, `repository/MovimentacaoRepository.java`, `service/ItemService.java`, `service/MovimentacaoService.java`, `controller/MovimentacaoController.java`, `dto/MovimentacaoEstoqueRequest.java`, `dto/MovimentacaoEstoqueResponse.java`, `dto/MovimentacaoResumo.java` e `config/SecurityConfig.java` em `backend/src/main/java/br/com/resgatepratico/`, além de `backend/src/main/resources/application.properties` e `backend/src/main/resources/db/ajustar-tipos-movimentacao.sql`. Os DTOs foram renomeados para atender às duas operações com o mesmo contrato JSON.
- Testes: `backend/src/test/java/br/com/resgatepratico/MovimentacaoTest.java`, `ItemTest.java` e `AutenticacaoTest.java` (incluindo o novo repositório simulado).
- Frontend: `frontend/src/components/MovimentacoesEstoque.tsx` (formulário compartilhado de entradas e saídas), `frontend/src/services/api.ts` e `frontend/src/App.tsx`.
- Documentação: `README.md`.

## Saídas de estoque

Gerente e Funcionário podem abrir **Saídas de estoque**, selecionar um item e informar a **Quantidade retirada**. O backend consulta o saldo com bloqueio da linha, impede retirar mais do que está disponível e grava a redução de saldo e o histórico na mesma transação. Uma retirada igual ao saldo disponível é permitida e deixa o saldo zero. Zero, números negativos, fracionados e campos ausentes são rejeitados.

O tipo `SAIDA`, a data e o responsável são determinados pelo backend, usando a conta autenticada. O formulário não permite escolher outro responsável. O Gerente consulta as saídas de todos os usuários; o Funcionário consulta apenas suas próprias saídas. O histórico de saídas não mostra entradas. As entradas continuam exclusivas do Gerente.

```text
POST /api/movimentacoes/saida   Registra retirada (GERENTE e FUNCIONARIO, exige CSRF)
GET  /api/movimentacoes/saidas  Histórico de saídas (todas para Gerente, próprias para Funcionário)
```

O corpo usa `itemId` e `quantidade`, como na entrada. Sucesso retorna `201` com o item atualizado e a movimentação. Saldo insuficiente retorna `409` com o saldo disponível em `detail`, sem alterar o item nem criar um registro. Os demais erros seguem o contrato das entradas. O endpoint de consulta determina o responsável pela sessão; parâmetros de e-mail ou id de outro usuário não alteram o filtro de acesso.

O formulário limita a quantidade ao saldo exibido e bloqueia o envio se o item está zerado. Se outra pessoa retirar unidades depois do carregamento, o backend pode recusar a operação com `409`. Use **Atualizar saldo e histórico** para consultar os valores atuais antes de ajustar a quantidade. Uma falha de conexão não provoca reenvio automático; consulte o saldo e o histórico antes de tentar novamente.

### Teste manual das saídas no ambiente da equipe

1. Reinicie o backend para carregar as novas rotas e atualizar a restrição dos tipos de movimentação. Atualize o navegador.
2. Como Gerente, prepare um item de teste com saldo `7` usando uma entrada. Entre como Funcionário e abra **Saídas de estoque**.
3. Retire `2`. O saldo deve passar para `5`, com uma saída vinculada ao funcionário. Recarregue e confira a persistência.
4. Tente retirar `6`. O formulário deve impedir o envio. Saldo e histórico devem permanecer iguais.
5. Como Gerente, abra as saídas: a retirada do funcionário deve aparecer. O histórico de entradas deve continuar mostrando somente as entradas.
6. Como Funcionário, retire as `5` unidades restantes. O saldo deve passar para `0`; o registro de outra retirada desse item deve ficar bloqueado na tela.
7. Para conferir concorrência, o Gerente pode repor `1` unidade e abrir o item em duas sessões. Enviando uma retirada de `1` em cada sessão, somente uma deve ser aceita, deixando saldo `0`. A outra deve receber a mensagem de saldo insuficiente. Atualize ambas as telas para conferir o saldo e o histórico.

Os testes de navegador com API simulada cobriram os dois perfis, histórico por usuário, saldo `7 → 5`, retirada exata até zero, limites do formulário, saldo desatualizado, atualização manual, falhas de servidor/conexão, proteção durante envio, continuidade das entradas e layout em computador e celular. O teste isolado do ajuste SQL no PostgreSQL confirmou preservação de registros, aceitação dos dois tipos, rejeição de tipo inválido e reaplicação da restrição.

**Integração real verificada:** também foi iniciado um PostgreSQL 18 temporário e separado, com uma instância do backend na porta `18081` e contas de teste. Foram confirmados: inicialização das tabelas e do script SQL, cadastro e edição de item, entrada, atualização de uma restrição antiga que só aceitava `ENTRADA` preservando os registros, retirada pelos dois perfis, consulta de histórico por responsável, recusa de saldo insuficiente e quantidades inválidas, duas retiradas simultâneas disputando uma unidade (uma aceita, outra recusada), reversão do saldo após falha forçada ao gravar o histórico e fluxo completo pelo navegador com persistência após recarregar. O banco temporário ficou na porta `55439`; essa verificação não usou o estoque nem as contas do banco da equipe. Os serviços temporários foram encerrados após os testes.

## Empréstimos e devoluções

O Gerente pode marcar **Item retornável** no Estoque. Uma saída de item retornável reduz o saldo e abre um empréstimo para o usuário da sessão, na mesma transação. Saídas de itens comuns continuam sem empréstimo. Saídas antigas não geram empréstimos retroativos. Mudar a opção no cadastro afeta as próximas saídas; empréstimos já abertos continuam disponíveis para devolução.

A seção **Empréstimos e devoluções** lista retiradas, quantidades devolvidas, pendências e situação. Funcionários consultam e devolvem somente os próprios empréstimos. Gerentes podem consultar e registrar devoluções de todos. Uma devolução parcial repõe a quantidade informada no estoque e mantém o empréstimo aberto. Ao zerar a pendência, o empréstimo encerra e novas devoluções são recusadas. A movimentação de devolução identifica quem a registrou, inclusive quando um Gerente a registra para outro usuário.

O backend vincula cada empréstimo a uma única saída. Cada devolução cria uma movimentação `DEVOLUCAO` vinculada ao empréstimo e é registrada junto com a reposição do saldo e a atualização da pendência. O bloqueio do empréstimo e do item protege esses valores durante solicitações simultâneas. O histórico recente do Dashboard identifica devoluções; os cartões diários de entradas e saídas continuam contando apenas seus respectivos tipos.

```text
GET  /api/emprestimos                  Lista empréstimos conforme o perfil e a sessão
POST /api/emprestimos/{id}/devolucoes  Registra uma devolução (exige CSRF)
```

Envie `{"quantidade":8}` ao registrar a devolução. Sucesso retorna `201` com o empréstimo, o item atualizado e a movimentação. A API recusa quantidade inválida (`400`), empréstimo ausente ou de outro Funcionário (`404`) e quantidade acima da pendência ou empréstimo encerrado (`409`). Se a conexão cair no envio, atualize a lista para conferir a pendência antes de tentar novamente.

### Filtros e pendências — E07

Em **Empréstimos e devoluções**, combine os filtros por item e situação
(Todos, Em aberto ou Encerrados). O gerente também filtra pelo responsável
pela retirada. Itens e pessoas com o mesmo nome aparecem separados pelo ID.
Funcionários recebem somente seus próprios empréstimos, conforme a sessão
validada pela API; não há filtro para consultar outra pessoa.

**Limpar filtros** restaura a consulta completa permitida ao perfil. **Atualizar
empréstimos** preserva os filtros; recarregar a página ou sair da seção os
reinicia. No endereço filtrado da E08, a recarga reaplica Em aberto.
Os resultados seguem o número do empréstimo em ordem decrescente.
Datas e horários usam Brasília. A pendência tem destaque numérico e a situação
também aparece por texto. No celular, cartões resumem os registros e deixam
a ação Devolver junto de cada pendência; no computador, permanece a tabela.

No painel **Devolver**, informe uma quantidade parcial ou pressione **Usar toda
a pendência** para preencher o total. Esse botão apenas preenche: confirme em
**Registrar devolução**. A prévia informa quanto faltará e se o empréstimo será
encerrado. Os limites continuam sendo validados pelo backend. Uma devolução
total deixa de aparecer no filtro Em aberto; o aviso de sucesso permanece
visível. Após conflito, o preenchimento é mantido: cancele e atualize a lista
antes de decidir por outra tentativa.

Para usar a E07, reinicie o backend e compile/atualize o frontend juntos.
O DTO de empréstimo mantém seus campos e acrescenta `responsavelId` para
distinguir pessoas com nomes iguais. Não há alteração de esquema, endpoint
ou regra de acesso. A consulta carrega a lista autorizada completa e filtra
no navegador. [Validação e roteiro da E07](docs/testes/e07-20261128/relatorio.md).

### Teste manual

Reinicie o backend para aplicar a atualização do esquema e atualize o frontend.

1. Como Gerente, cadastre um item retornável e registre entrada de **10** unidades.
2. Como Funcionário, registre a saída das **10** unidades. O estoque deve ficar em **0** e deve aparecer um empréstimo aberto em seu nome.
3. Em **Empréstimos e devoluções**, registre **8** unidades. O saldo deve subir para **8**, a pendência deve ficar em **2** e o empréstimo deve continuar aberto.
4. Devolva as **2** restantes. O saldo deve voltar a **10** e o empréstimo deve aparecer como **Encerrado**, sem opção de devolver novamente. Recarregue para conferir os valores gravados.
5. Confira que outro Funcionário não vê esse empréstimo. O Gerente deve vê-lo e encontrar as devoluções no Dashboard.

**Validação de 03/11/2026:** 48 testes Maven aprovados, incluindo UNI-02; compilação do frontend concluída; INT-02 aprovado com PostgreSQL real, incluindo tentativa simultânea de devolver o restante e isolamento por usuário. A atualização preservou itens e movimentações do banco de teste existente. Também foi executado o fluxo completo no navegador com cadastro retornável, retirada, devoluções parciais, recarga, encerramento e Dashboard.

Principais arquivos: `Emprestimo.java`, `EmprestimoRepository.java`, `EmprestimoService.java` e `EmprestimoController.java`, com integração a `MovimentacaoService.java`, `ItemService.java` e à atualização SQL. No frontend, `Emprestimos.tsx` usa as chamadas de `services/api.ts` e é acessível pelo `App.tsx`.

## Dashboard

O Dashboard é a tela inicial ao abrir o sistema sem indicar uma seção. Após login ou recarga com um endereço como `#/estoque`, a seção solicitada é preservada. A consulta `GET /api/dashboard` usa a conta da sessão e verifica o perfil no backend. Não recebe identificador de usuário nem perfil do navegador.

O Gerente vê seis indicadores:

- **Itens cadastrados:** número de cadastros, sem somar as unidades disponíveis.
- **Itens sem estoque:** número de itens com quantidade disponível igual a zero.
- **Entradas hoje:** quantidade de registros de entrada do dia, de todos os responsáveis.
- **Saídas hoje:** quantidade de registros de retirada do dia, de todos os responsáveis.
- **Empréstimos em aberto:** quantidade de empréstimos com devolução pendente, de todos os responsáveis e de todas as datas.
- **Unidades pendentes:** soma das quantidades ainda a devolver nesses empréstimos.

O Gerente também vê até cinco movimentações recentes, com data, item, tipo, quantidade e responsável. A lista inclui dias anteriores, ordenada da mais recente para a mais antiga, com desempate pelo maior ID. O banco limita a consulta a cinco registros.

O Funcionário vê os dois indicadores do estoque, **Minhas saídas hoje**, **Meus empréstimos em aberto** e **Minhas unidades pendentes**. Saídas e pendências consideram somente a própria conta, validada pela sessão na API. A resposta da API não traz o total de entradas (`entradasHoje: null`) nem o histórico geral (`movimentacoesRecentes: []`). Alterar parâmetros na URL não libera dados administrativos.

Os indicadores diários contam **registros**, não unidades: uma entrada de 20 unidades conta como uma entrada. O dia começa à meia-noite em `America/Sao_Paulo` e termina antes da meia-noite seguinte. A API devolve `dataReferencia`, `fusoHorario` e `atualizadoEm`; o frontend exibe as datas no horário de Brasília mesmo se o computador usar outro fuso.

Os atalhos abrem Estoque, Entradas (Gerente) e Saídas. Ao voltar ao Dashboard, os dados são consultados novamente. O botão **Atualizar Dashboard** permite repetir a consulta; não há atualização automática em segundo plano. Durante carregamento ou erro, os indicadores ficam ocultos para não apresentar uma falha como saldo zero. Há mensagem e botão para tentar novamente. Nenhuma tabela ou dependência foi adicionada para esta funcionalidade.

### Indicadores e consultas filtradas — E08

**Ver itens sem estoque** abre `#/estoque?disponibilidade=sem-estoque`.
**Ver empréstimos em aberto** e **Consultar unidades pendentes** abrem
`#/emprestimos?situacao=aberto`. Os botões também funcionam quando o número
é zero; a consulta apresenta seu estado vazio. Voltar, avançar, recarregar e
entrar pela URL preservam o filtro inicial. Abrir a seção pelo menu usa a
consulta normal, sem esse filtro.

Os filtros ajustados dentro das telas continuam locais e não mudam o endereço.
Assim, Limpar filtros mostra todos os registros permitidos, mas recarregar um
endereço filtrado reaplica o filtro inicial. Não são enviados IDs de outros
responsáveis por esses atalhos; a API mantém as permissões existentes.

Os novos campos `emprestimosAbertos` e `unidadesPendentes` são adicionais ao
DTO do Dashboard. A API calcula as duas medidas na mesma consulta agregada,
usando quantidade retirada menos quantidade devolvida e considerando apenas
pendências positivas. Empréstimos encerrados não entram, e uma retirada antiga
continua pendente até ser devolvida. As contagens usam `long` no backend.
Não houve mudança de entidade, esquema ou regra de movimentação.

Atualize backend e frontend juntos para usar os campos e endereços da E08.
[Validação atual, evidências e limites](docs/testes/e08-20261128/relatorio.md).

### Teste manual do Dashboard

Reinicie o backend para carregar a rota e atualize o frontend. Com os dois em execução:

1. Em um banco isolado de teste, entre como Gerente. A tela inicial deve ser Dashboard, com seis indicadores e até cinco movimentações recentes.
2. Confira os itens em Estoque. Um item recém-cadastrado deve aumentar tanto o total cadastrado quanto o total sem estoque.
3. Registre uma entrada de 7 unidades nesse item. Volte ao Dashboard: Entradas hoje deve aumentar em **1** e Itens sem estoque deve diminuir em **1**. A entrada deve aparecer no início da lista recente.
4. Entre como Funcionário e registre uma retirada de 2 unidades. Volte ao Dashboard: Minhas saídas hoje deve aumentar em **1**. Não devem aparecer entradas nem o histórico geral.
5. Confira com outra conta de Funcionário: a retirada anterior não deve aumentar seu indicador pessoal. Como Gerente, a retirada deve contar no total de saídas e aparecer no histórico recente.
6. Recarregue a página e use Atualizar Dashboard: os valores devem continuar correspondendo aos registros gravados. Em celular, os cartões ficam em uma coluna e a tabela permite rolagem horizontal.
7. Abra Ver itens sem estoque: a quantidade de resultados deve corresponder ao indicador. Recarregue e use voltar/avançar para conferir o filtro.
8. Retire 6 unidades de um item retornável. O indicador de empréstimos deve aumentar em 1 e o de unidades pendentes em 6. Abra o atalho e confira a lista Em aberto.
9. Devolva 2 unidades e volte ao Dashboard: o empréstimo deve continuar contado e restar 4 unidades. Devolva as 4 restantes: ambos os indicadores devem diminuir. Como Funcionário, confira somente seus próprios números e registros.

**Validação histórica anterior à E08 (não valida a versão atual):** `mvnw.cmd test` passou com **45 testes**, incluindo sete do Dashboard (login, perfis, parâmetros forjados, base vazia, conta removida e virada do dia de Brasília). `npm run build` passou. Em PostgreSQL 18 temporário, separado do banco da equipe, foram verificados os limites inclusivo/exclusivo do dia, contagens por registro e responsável, os cinco registros recentes e o desempate por ID. O navegador foi conectado à API e ao banco reais para conferir login na tela inicial, entrada e retirada pelos atalhos, retorno ao Dashboard, persistência após recarregar, horário de Brasília com navegador em outro fuso e layout em computador e celular. Falhas HTTP, falha de conexão, recuperação, carregamento e estado vazio também foram verificados com respostas controladas no navegador. Os serviços temporários foram encerrados após os testes.

### Arquivos desta etapa

- Backend: `config/RelogioConfig.java`, `config/SecurityConfig.java`, `controller/DashboardController.java`, `dto/DashboardResumo.java`, `service/DashboardService.java`, `repository/ItemRepository.java` e `repository/MovimentacaoRepository.java`, em `backend/src/main/java/br/com/resgatepratico/`.
- Testes: `backend/src/test/java/br/com/resgatepratico/DashboardTest.java`.
- Frontend: `frontend/src/components/Dashboard.tsx`, `frontend/src/App.tsx`, `frontend/src/services/api.ts` e `frontend/src/styles.css`.
- Documentação: `README.md`.

## Testar o login e os perfis

1. Entre no frontend com o e-mail e a senha do primeiro gerente.
2. Confirme que seu nome e o perfil `Gerente` aparecem.
3. Cadastre um usuário com perfil `Funcionário`.
4. Saia e entre com a conta do funcionário. Ele deve ver seu perfil, sem acesso ao cadastro de usuários.
5. Tente uma senha errada. A tela deve informar que as credenciais são inválidas.

O backend também verifica as permissões. As consultas, cadastros, edições e
mudanças de situação em `/api/usuarios` só são permitidos para gerente ativo
com sessão válida; funcionário recebe HTTP `403`.

## Minha conta — Alterar senha

Gerente e funcionário podem abrir **Minha conta** na navegação e preencher **Senha atual**, **Nova senha** e **Confirmar nova senha**. O backend identifica a conta pela sessão, verifica a senha atual com BCrypt e confirma se os dois campos da nova senha são iguais. Os campos são obrigatórios, senhas só de espaços são rejeitadas e a nova senha respeita o limite de 72 bytes do BCrypt (acentos podem ocupar mais de um byte). As senhas não são aparadas: espaços nas extremidades, quando acompanhados de outros caracteres, fazem parte da senha.

A operação grava apenas o novo hash na conta autenticada. Ao concluir, encerra a sessão usada na troca e retorna à tela de login com uma confirmação. A senha anterior deixa de ser aceita em novos logins. O recurso não redefine uma senha esquecida sem conhecer a senha atual, nem encerra automaticamente sessões em outros navegadores.

Contrato: `POST /api/auth/senha`, com sessão autenticada e token CSRF. Corpo: `senhaAtual`, `novaSenha`, `confirmacaoSenha`. Sucesso retorna `204`, sem corpo. Erros de preenchimento ou senha atual incorreta retornam `400`; ausência de login retorna `401` com token CSRF válido, e token ausente ou inválido retorna `403`. As mensagens de negócio são retornadas em `detail`, sem incluir senhas ou hashes.

### Como testar a troca de senha

Reinicie o backend para carregar a nova rota e atualize o frontend. Prefira uma conta de teste cujo acesso você conheça.

1. Entre e abra **Minha conta**. Confira o nome e o e-mail exibidos.
2. Preencha a nova senha e uma confirmação diferente. Deve aparecer uma mensagem de confirmação divergente, mantendo a sessão e a senha anterior.
3. Corrija a confirmação e informe uma senha atual incorreta. Deve aparecer **Senha atual incorreta**, sem salvar a troca.
4. Informe a senha atual correta e clique em **Salvar nova senha**. O sistema deve voltar ao login, com o e-mail preenchido e a senha em branco.
5. Tente a senha anterior: o login deve ser recusado. Entre com a nova senha: o acesso deve funcionar.
6. Repita com uma conta de Funcionário. Ela deve poder alterar a própria senha, mantendo seu perfil.

Os testes de backend usam repositórios simulados e cobrem os dois perfis, a proteção CSRF, o acesso autenticado, a verificação da senha atual, a confirmação, campos obrigatórios, o limite do BCrypt, a preservação de espaços, o hash, a conta vinculada à sessão, o encerramento da sessão e os logins com senha antiga e nova. A tela também foi verificada em navegador com API simulada, incluindo mensagens de erro, bloqueio durante envio e layout em computador e celular. A persistência desta nova operação no PostgreSQL deve ser confirmada pelo roteiro manual acima.

As rotas desta etapa são:

```text
GET  /api/health       Verifica se o backend está no ar
GET  /api/dashboard    Consulta indicadores conforme o perfil e a conta autenticada
GET  /api/auth/csrf    Fornece o token necessário para operações de escrita
POST /api/auth/login   Autentica por e-mail e senha
GET  /api/auth/me      Retorna a conta autenticada
POST /api/auth/logout  Encerra a sessão
POST /api/auth/senha   Altera a própria senha e encerra a sessão atual
GET  /api/usuarios     Lista usuários (GERENTE)
POST /api/usuarios     Cadastra usuário (GERENTE)
PUT  /api/usuarios/{id} Edita nome, e-mail e perfil (GERENTE)
PUT  /api/usuarios/{id}/situacao Desativa ou reativa conta (GERENTE)
GET  /api/itens        Lista itens (GERENTE e FUNCIONARIO)
GET  /api/itens/{id}   Consulta item (GERENTE e FUNCIONARIO)
POST /api/itens        Cadastra item (GERENTE)
PUT  /api/itens/{id}   Edita item (GERENTE)
GET  /api/movimentacoes          Consulta histórico geral (GERENTE)
POST /api/movimentacoes/entrada  Registra entrada de estoque (GERENTE)
POST /api/movimentacoes/saida    Registra retirada (GERENTE e FUNCIONARIO)
GET  /api/movimentacoes/saidas   Consulta saídas conforme perfil e conta autenticada
```

O frontend usa o proxy de desenvolvimento do Vite para acessar `/api` no backend. Por isso, inicie os dois processos para testar pelo navegador.

Para executar os testes automatizados do backend, use `cd backend` e `./mvnw test` (Linux/macOS) ou `.\mvnw.cmd test` (PowerShell). Esses testes simulam os repositórios de usuários, itens e movimentações; o teste manual com PostgreSQL confirma a integração real com o banco.

## Casos de teste fornecidos pela equipe

O registro dos testes unitários UNI-01, UNI-02 e UNI-03 está em [docs/testes/unitarios.md](docs/testes/unitarios.md). UNI-01 e UNI-02 foram aprovados. UNI-03 segue bloqueado pelo controle de manutenção e elegibilidade do equipamento.

O registro dos testes de integração INT-01, INT-02 e INT-03 está em [docs/testes/integracao.md](docs/testes/integracao.md), com evidências SQL e script para repetição no ambiente isolado. INT-01 permanece bloqueado por ausência de local, com entrada e vínculos existentes verificados. INT-02 e INT-03 foram aprovados.
