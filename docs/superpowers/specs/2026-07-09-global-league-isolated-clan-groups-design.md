# Liga Global com Grupos de Clãs Isolados

## Status

Design aprovado. Não haverá migração, fallback ou suporte aos dados globais
anteriores. Os bancos locais de clãs, o banco global da liga e as tabelas novas
do TitansBattle começarão vazios.

## Objetivo

Separar os clãs por grupo de instâncias, mantendo uma única liga global. Um
jogador no servidor central de eventos escolhe qual dos seus clãs disputará o
evento. A pontuação será atribuída somente ao clã escolhido, mesmo se ele tiver
clãs em vários grupos ou se tags iguais existirem em grupos diferentes.

A escolha respeita um bloqueio de 72 horas independente por grupo de origem. O
jogador pode disputar eventos por clãs de grupos diferentes durante o mesmo
intervalo, mas não pode trocar de clã dentro do mesmo `groupId` antes do fim do
bloqueio.

Exemplo de grupos iniciais:

| Grupo | Instâncias |
| --- | --- |
| `survival` | `survival`, `survival-coragem`, `survival-fertilidade` |
| `oneblock` | `oneblock`, `oneblock-afk` |

## Limites de Escopo

Incluído:

- MySQL local exclusivo para os dados normais do SimpleClans de cada grupo.
- MySQL global exclusivo para períodos, pontuação, ranking e histórico da liga.
- Modo `league-only` no SimpleClans central, sem armazenamento local de clãs.
- Registro canônico dos grupos e de seus nomes visíveis no SimpleClans.
- Seleção de clã no TitansBattle central e atribuição de pontos ao clã escolhido.
- Bloqueio de troca de clã por 72 horas, persistido no TitansBattle e isolado por
  `groupId`.
- Outbox durável no TitansBattle para entrega e retry de pontuação.
- Exibição do grupo de origem no ranking, histórico e detalhes da liga.
- Pontuação da liga pela API e por comandos executados nas instâncias de origem.

Excluído:

- Migração, fallback ou suporte aos dados globais atuais.
- Sincronização de clãs entre grupos.
- Entrega automática ou manual de prêmios.
- `reward-master`, `LeagueRewardRunner`, comandos de execução de prêmios e
  histórico de execução de prêmios.
- Avisos de pontuação no mural ou chat do clã de origem.
- Comandos de pontuação no servidor `core`.
- Interface administrativa para a outbox; registros com falha serão tratados por
  logs e SQL manual.

## Topologia e Responsabilidades

Cada instância `node` conecta o armazenamento normal do SimpleClans ao MySQL do
seu grupo. Instâncias do mesmo grupo usam o mesmo banco local. Clãs, membros,
relações, banco, taxa e os demais dados normais nunca saem desse grupo.

Todas as instâncias da liga também conectam `LeagueStorage` ao mesmo MySQL
global, independente do banco local de clãs. O SimpleClans terá dois papéis:

- `core`: executado no servidor central de eventos. Ativa automaticamente o
  modo `league-only`, cria ou atualiza o schema global, controla o ciclo de vida
  dos períodos e aceita pela API pontos para qualquer grupo cadastrado.
- `node`: executado nas instâncias de jogo. Inicializa o SimpleClans completo,
  consulta a liga e registra pontos somente para seu próprio `instance.group-id`.
  Não cria schema nem controla períodos.

O modo `league-only` carrega somente configuração, idioma, conexão global da
liga, registro de grupos, ciclo de períodos, API pública, Redis da liga,
ranking, histórico, detalhes e comandos administrativos de períodos. Ele não
inicializa `StorageManager` local, `ClanManager`, economia, relações, chats,
hooks, tarefas ou comandos normais de clãs.

O servidor central não é uma fonte de clãs e não consulta os MySQLs locais dos
grupos. O TitansBattle é o único responsável pelo diretório remoto de clãs. Ele
usa a API Java do SimpleClans para pontuar e nunca grava diretamente nas tabelas
globais da liga.

## Configuração do SimpleClans

`sync.yml` mantém a identidade por instância e a conexão global. `server-id` é
único por instância e serve para auditoria. `group-id` é obrigatório somente em
`node` e é compartilhado pelas instâncias do mesmo grupo.

Exemplo de `node`:

```yaml
instance:
  server-id: survival-01
  group-id: survival

league:
  role: node
  mysql:
    host: mysql-global.example
    port: 3306
    database: simpleclans_league
    username: simpleclans_league_node
    password: ''
    table-prefix: sc_
```

Exemplo do `core`:

```yaml
instance:
  server-id: events-core

league:
  role: core
  mysql:
    host: mysql-global.example
    port: 3306
    database: simpleclans_league
    username: simpleclans_league_core
    password: ''
    table-prefix: sc_
```

`config.yml` é compartilhável entre as instâncias e contém o registro canônico
de grupos:

```yaml
league:
  enabled: true
  time-zone: America/Sao_Paulo
  groups:
    survival:
      display-name: Survival
    oneblock:
      display-name: OneBlock
```

`groupId` deve existir nesse registro antes de receber pontos. O serviço resolve
`groupDisplayName` pelo registro e não confia em um nome fornecido pelo chamador.
As descrições atuais de prêmios podem permanecer nas configurações e menus
somente como conteúdo visual. `league.auto-rewards` e toda configuração de
execução deixam de ter efeito e serão removidos do contrato.

O usuário global usado pelo `core` recebe DDL e DML somente nas tabelas
`sc_league_*`. O usuário usado por um `node` recebe leitura e escrita nessas
tabelas, mas não pode criá-las nem alterá-las.

## Configuração do TitansBattle

Cada fonte do diretório remoto é identificada pelo próprio `groupId` e contém
apenas conexão MySQL de leitura e prefixo de tabela:

```yaml
clan-sources:
  survival:
    mysql:
      host: mysql-survival.example
      port: 3306
      database: simpleclans_survival
      username: titansbattle_reader
      password: ''
      table-prefix: sc_
  oneblock:
    mysql:
      host: mysql-oneblock.example
      port: 3306
      database: simpleclans_oneblock
      username: titansbattle_reader
      password: ''
      table-prefix: sc_
```

Essas credenciais recebem somente `SELECT` nas tabelas locais de clãs e
jogadores. O TitansBattle obtém nomes visíveis pelo registro de grupos exposto
pelo SimpleClans central; não mantém uma segunda fonte para esses nomes.

## Identidade e Modelo de Dados da Liga

A identidade de um participante será `LeagueClanRef`:

- `groupId`: identificador estável da origem, como `survival`.
- `clanId`: valor imutável de `sc_clans.id` no MySQL daquela origem.
- `clanTagSnapshot`: tag observada quando a operação foi criada.
- `clanNameSnapshot`: nome observado quando a operação foi criada.

`groupId + clanId` é a chave lógica de ranking, histórico, auditoria e grupos
de evento. Tag e nome são somente snapshots. Alterar tag ou nome não divide a
pontuação do clã. Se uma tag for reutilizada por outro registro após um disband,
o novo `clanId` cria uma identidade distinta e não herda histórico.

O MySQL global conterá somente dados da liga. Como o schema começará vazio,
`sc_league_point_entries` será criado diretamente com:

- `id`;
- `period_id`;
- `clan_group_id`;
- `clan_id`;
- `clan_group_name_snapshot`;
- `clan_tag_snapshot`;
- `clan_name_snapshot`;
- `points_delta`;
- `reason`;
- `operation`;
- `created_at`;
- `created_by`;
- `server_name`;
- `operation_key`.

Consultas, índices e agrupamentos usarão `period_id`, `clan_group_id` e
`clan_id`. A unicidade idempotente será `period_id + operation_key`. Não haverá
tabela `sc_league_reward_runs` no novo schema vazio.

O TitansBattle gerará uma chave por clã e por execução de evento:

```text
titans:<eventRunId>:<groupId>:<clanId>
```

Comandos locais usarão `command:<serverId>:<uuid>`, com um UUID novo por
execução do comando. A mesma `operationKey` com o mesmo payload retorna
`ALREADY_APPLIED`. Reutilizar a chave com grupo, clã, pontos, escopo ou conteúdo
divergente retorna `CONFLICT` e não altera o ledger.

Uma solicitação com escopo mensal e temporada grava no máximo uma linha por
período. Todas as linhas da solicitação são confirmadas na mesma transação. Em
retry após timeout ou reinício, períodos já confirmados não recebem duplicatas.

Ranking e detalhes usam a identidade composta. Para exibição atual dentro de
um período, prevalecem os snapshots da entrada mais recente, ordenada por
`created_at` e `id`. O histórico preserva os snapshots de cada operação.

## API Pública de Pontuação

O SimpleClans expõe um `LeaguePointsService` Java assíncrono. A solicitação
recebe `LeagueClanRef`, pontos, escopo, motivo, criador e `operationKey`.

O serviço:

1. valida se a liga está disponível;
2. valida o `groupId` no registro canônico;
3. no `core`, aceita qualquer grupo cadastrado;
4. no `node`, aceita somente `instance.group-id`;
5. resolve o nome canônico do grupo;
6. resolve os períodos sem permitir que um `node` crie ou altere períodos;
7. grava a solicitação em uma transação fora da thread principal;
8. publica invalidação Redis somente depois do commit.

O resultado distingue `APPLIED`, `ALREADY_APPLIED`, `CONFLICT`, `REJECTED` e
falha transitória. Nenhum método público de pontuação executa JDBC ou espera por
I/O na thread principal. Interações posteriores com Bukkit retornam à thread
principal explicitamente.

## Comandos de Pontuação

`addpoints` e `removepoints` ficam disponíveis somente em `node`. O comando
recebe um clã local, obtém `groupId` de `sync.yml` e `clanId`, tag e nome do
registro local. Ele pode criar a primeira pontuação global de um clã que nunca
foi enviado pelo TitansBattle ou por outra integração.

No `core`, esses comandos ficam indisponíveis. Pontuação multigrupo no servidor
central ocorre somente pelo `LeaguePointsService`. Comandos de criação,
promoção e encerramento de períodos ficam disponíveis somente no `core`.

## Seleção de Clã no TitansBattle

Para eventos em modo de grupos remotos:

1. Após a validação atual de cadastro, o diretório consulta todas as fontes em
   paralelo e fora da thread principal, usando o UUID do jogador.
2. Cada consulta relaciona `sc_players` com `sc_clans` e retorna `groupId`,
   `clanId`, tag e nome.
3. Falha em qualquer fonte cancela a entrada; resultados parciais nunca são
   usados.
4. Sem clã, a entrada é negada. Com um clã, a seleção é automática. Com vários,
   o jogador recebe um menu de escolha.
5. O menu mostra nome, tag e grupo de origem. O nome visível do grupo vem do
   registro global do SimpleClans.
6. O clique consulta novamente a mesma fonte e confirma que o jogador ainda
   pertence ao mesmo `clanId`.
7. Vínculo alterado, fonte indisponível, lobby encerrado ou vaga esgotada
   cancelam somente aquela entrada.

O grupo remoto do evento usa o identificador `groupId:clanId`. A seleção é
passada explicitamente ao `onJoin` e permanece fixa até saída, cancelamento ou
fim. `canJoin`, `JoinGameListener`, `BaseGame`, subclasses, late join,
placeholders e acumuladores do evento usam o grupo fixado e não resolvem
dinamicamente `Warrior.getGroup()`.

O modo remoto substitui `SimpleClansGroupManager` no servidor central. O
SimpleClans em modo `league-only` não fornece `ClanManager` local.

## Bloqueio de 72 Horas por Origem

O bloqueio continua no banco do TitansBattle e usa uma tabela vazia com a nova
identidade:

```text
tb_clan_history
- player_uuid
- group_id
- clan_id
- participated_at
```

Para o mesmo jogador e `groupId`, o último `clanId` usado nas últimas 72 horas
é a identidade permitida. O mesmo clã pode entrar novamente; outro `clanId` do
mesmo grupo é bloqueado. Registros de outro `groupId` são independentes e não
interferem na escolha.

O bloqueio é consultado com a seleção remota antes da entrada e registrado
somente depois que o jogador entra com sucesso. A consulta não depende da tag e
continua válida após renome ou mudança de tag.

## Outbox Durável do TitansBattle

Cada execução de evento recebe um `eventRunId` estável. Na finalização, o
acumulador agrupa pontos por `groupId + clanId` e persiste uma operação por clã
antes de tentar enviá-la:

```text
tb_league_point_outbox
- id
- event_run_id
- operation_key
- group_id
- clan_id
- clan_tag_snapshot
- clan_name_snapshot
- points
- scope
- reason
- status
- attempts
- next_attempt_at
- last_error
- created_at
```

`operation_key` terá uma restrição única na outbox para que chamadas repetidas
do encerramento do mesmo evento não criem duas operações locais para o mesmo
clã.

Um único worker assíncrono processa operações `PENDING` na inicialização e
durante a execução:

- `APPLIED` ou `ALREADY_APPLIED`: remove a operação da outbox;
- falha transitória de conexão ou timeout: mantém `PENDING` e tenta novamente
  indefinidamente com backoff entre 5 segundos e 5 minutos;
- `CONFLICT`, grupo inexistente ou payload inválido: marca `FAILED` e não tenta
  novamente automaticamente.

O registro permanece `PENDING` durante o envio. Se o processo cair depois do
commit global e antes da remoção local, o próximo retry recebe
`ALREADY_APPLIED` e conclui sem duplicar pontos.

Não haverá comandos ou GUI para a outbox. Cada `FAILED` gera log explícito com
ID, `operationKey`, motivo e indicação de tratamento por SQL. A equipe poderá
recolocar a linha em `PENDING` ou removê-la manualmente.

## Recompensas Visuais

Recompensas permanecem somente como descrições de posições nos menus. Nenhum
papel executa comandos de prêmio automática ou manualmente. A implementação
remove ou desativa:

- `LeagueRewardRunner`;
- tarefas de recompensa;
- `league.auto-rewards`;
- `league.reward-master`;
- comandos `rewards run` e `rewards status`;
- criação e uso de `sc_league_reward_runs`.

Encerrar um período altera apenas seu estado. Não existe estado pendente de
entrega nem repasse entre servidores.

## Redis e Consistência

MySQL é a fonte definitiva. Redis publica somente invalidações compactas depois
de commits duráveis. Eventos de período e pontuação incluem `groupId` e
`clanId` quando aplicável.

Perda, atraso ou indisponibilidade do Redis pode deixar uma visualização em
cache temporariamente desatualizada, mas não altera pontuação nem bloqueia o
ledger. Leituras posteriores consultam o MySQL global.

## Fluxo Operacional

1. O `core` inicia em modo `league-only`, cria ou atualiza o schema global e
   inicia o ciclo de períodos.
2. Cada `node` conecta o armazenamento normal ao MySQL do grupo e a liga ao
   MySQL global. Ele apenas valida a versão do schema.
3. O TitansBattle abre pools somente de leitura para as fontes e obtém
   `LeaguePointsService` e o registro de grupos do SimpleClans central.
4. Na entrada, o TitansBattle resolve e fixa o clã remoto, aplica o bloqueio por
   origem e registra a participação bem-sucedida.
5. Na finalização, grava a outbox antes de enviar qualquer pontuação.
6. O worker chama a API; o serviço grava mensal e temporada de modo transacional
   e idempotente.
7. `node`s e `core` consultam o MySQL global para ranking e histórico.

Se o schema estiver ausente em um `node`, somente o módulo de liga é desativado
e um erro explícito orienta iniciar ou corrigir o `core`. Falha no MySQL global
não interrompe clãs locais. No `core`, a liga entra em estado degradado e não
aceita pontos. O TitansBattle preserva operações na outbox até a recuperação.

## Validação

SimpleClans:

- `core` inicia sem `StorageManager` ou banco local de clãs;
- o modo `league-only` expõe API, períodos, ranking, histórico e detalhes;
- somente o `core` executa DDL e controla o ciclo de períodos;
- `node` aceita API e comandos apenas para seu `instance.group-id`;
- comandos de pontuação não são registrados no `core`;
- clã sem entrada anterior recebe pontos por comando local e pela API;
- mudança de tag ou nome preserva a mesma posição e histórico;
- reutilização de tag com outro `clanId` não herda pontuação;
- dois clãs com a mesma tag em grupos distintos permanecem separados;
- uma `operationKey` repetida com o mesmo payload não duplica pontos;
- uma `operationKey` repetida com payload divergente retorna `CONFLICT`;
- lançamentos concorrentes mantêm no máximo uma linha por período;
- escopo mensal e temporada é transacional;
- nenhuma execução automática ou manual de prêmio permanece acessível;
- Redis só é publicado depois do commit.

TitansBattle:

- diretório retorna nenhum, um ou vários clãs entre fontes diferentes;
- falha de uma fonte impede uso de resultados parciais;
- menu contém origem correta e pula seleção para um único clã;
- clique revalida o mesmo `groupId + clanId`;
- tag igual entre fontes mantém escolhas e grupos de evento distintos;
- vínculo revogado, banco indisponível, lobby encerrado e vaga esgotada não
  adicionam o jogador;
- `canJoin`, listeners, late join e jogos usam o grupo fixado;
- bloqueio impede outro clã dentro do mesmo `groupId` por 72 horas;
- bloqueios de grupos diferentes são independentes;
- participação é registrada somente após entrada bem-sucedida;
- vitória, morte e bônus acumulam por `groupId + clanId`;
- outbox é persistida antes do primeiro envio;
- reinício retoma operações `PENDING`;
- retry após commit sem confirmação recebe `ALREADY_APPLIED`;
- falhas transitórias respeitam backoff e falhas permanentes viram `FAILED`;
- logs de `FAILED` fornecem dados suficientes para correção por SQL.

Validação final: testes Maven focados nos dois projetos, `git diff --check` e
teste manual com um jogador pertencente a `survival:ALPHA` e
`oneblock:ALPHA`, incluindo troca bloqueada dentro de um grupo e escolha
independente entre grupos.
