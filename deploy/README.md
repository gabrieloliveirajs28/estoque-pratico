# Estoque Prático no Render

O Web Service compila o React com `npm ci` e Vite, inclui `dist` em `classpath:/static/` e executa o JAR do Spring Boot em Java 17. A interface, inclusive endereços como `/#/estoque`, e a API usam a mesma origem. O PostgreSQL 18 fica na rede privada da mesma região.

## Executar localmente

Com um PostgreSQL local vazio, configure `DB_URL` (JDBC), `DB_USERNAME`, `DB_PASSWORD`, `BOOTSTRAP_MANAGER_EMAIL` e `BOOTSTRAP_MANAGER_PASSWORD`. O nome do gerente pode ser definido em `BOOTSTRAP_MANAGER_NAME`. Em `backend`, execute `.\mvnw.cmd spring-boot:run` no Windows ou `sh mvnw spring-boot:run` no Linux. Em outro terminal, em `frontend`, execute `npm ci` e `npm run dev`. O proxy do Vite aponta para a API na porta 8080.

## Publicar e conferir

1. No workspace correto, confira os serviços existentes, as cotas de uso e a disponibilidade de um banco Free. Confira também a cobrança de excedentes de tráfego e de build antes de aplicar.
2. Em **New → Blueprint**, conecte `gabrieloliveirajs28/estoque-pratico`, escolha a branch `codex/render-demo` e use `render.yaml` na raiz. A prévia deve propor um Web Service e um Postgres novos, ambos **Free**, em Virginia. Se os nomes já pertencerem a outro ambiente, altere os nomes e referências antes da sincronização.
3. Acompanhe **Events** e **Logs** do serviço até finalizar o build e iniciar o Java. Abra o endereço HTTPS exibido pelo Render e consulte `/api/health`. O resultado esperado é `{"status":"UP"}`.
4. O Blueprint referencia `RENDER_DATABASE_URL`, `DB_USERNAME` e `DB_PASSWORD` no banco. O script de entrada constrói `DB_URL` em formato JDBC. `PORT` vem do Render. `SPRING_PROFILES_ACTIVE=render` ativa o cookie seguro. No banco vazio, a aplicação cria o gerente de demonstração indicado em `BOOTSTRAP_MANAGER_EMAIL`, usando a senha gerada pelo Render em `BOOTSTRAP_MANAGER_PASSWORD`. O proprietário pode consultá-la em **Environment** e entrar pela interface.
5. Teste login, dashboard, estoque, movimentações e empréstimos. Crie um item de demonstração, registre seu ID, reinicie apenas o Web Service, entre de novo e consulte o mesmo ID. A sessão fica na memória do processo.

## Esquema e dados

Na inicialização, o Hibernate aplica `ddl-auto=update` às entidades e o Spring executa `db/ajustar-tipos-movimentacao.sql` depois da criação das tabelas. O SQL substitui a restrição dos tipos de movimentação em uma operação atômica. É o mecanismo existente do projeto. Em um banco com dados, exporte uma cópia antes de publicar alterações no esquema.

O Web Service Free adormece após 15 minutos ocioso e o workspace compartilha 750 horas gratuitas de serviço por mês. O banco Free aceita até 1 GB, expira 30 dias após a criação e fica inacessível na expiração. Consulte a data real no painel e exporte antes dela. O plano Free não inclui backups gerenciados. [Limites e excedentes do Render](https://render.com/docs/free)

Para exportar, permita temporariamente apenas o IP público do operador em **Networking** do banco. Use o host externo, a porta, o usuário e o banco mostrados em **Connect**. Com o cliente PostgreSQL 18 e `PGSSLMODE=require` no ambiente, execute o comando abaixo em uma pasta privada. A opção `-W` pede a senha de forma interativa. Restaure a lista de acesso externo vazia após a cópia e confira o arquivo.

```text
pg_dump -h HOST_EXTERNO -p PORTA -U USUARIO -d BANCO -W -Fc -f estoque-pratico.dump
pg_restore --list estoque-pratico.dump
```
