# Active Clan Events Runtime Design

## Status

Design revisado e aprovado. Substitui o modelo em que o TitansBattle consulta
MySQLs remotos e materializa grupos próprios. O SimpleClans no servidor de
eventos passa a ser o hub de presença de clã: resolve a seleção, persiste a
escolha e mantém um espelho read-only no `ClanManager`.

Este documento evolui
`2026-07-09-global-league-isolated-clan-groups-design.md` na parte do servidor
central de eventos. Ledger global, identidade `groupId + clanId`, papéis
`core`/`node`, lock de 72 horas e outbox do TitansBattle permanecem válidos,
salvo onde este documento os altera explicitamente.

## Objetivo

No servidor de eventos, cada jogador possui um **clã ativo** escolhido entre os
clãs das origens configuradas, como `survival` e `oneblock`. O SimpleClans
espelha esse clã no `ClanManager` local para que:

- chat de clã funcione entre jogadores com o mesmo clã ativo;
- aEventos continue consumindo `ClanPlayer` e `Clan` após aguardar a resolução;
- TitansBattle deixe de consultar os bancos de clãs;
- a identidade de grupos e pontuação permaneça `groupId + clanId`;
- nenhuma operação do servidor de eventos altere os clãs reais das origens.

## Decisões aprovadas

| Tema | Decisão |
|------|---------|
| Runtime | `EVENTS` dedicado, selecionado por `instance.runtime` |
| Identidade do espelho | `LeagueClanRef` associado ao `Clan` |
| Persistência da escolha | SQLite dedicado `active-clans.db` |
| Diretório remoto | SimpleClans `EVENTS`, com HikariCP |
| Restauração | Revalida somente a origem persistida |
| Descoberta/troca | Consulta todas as fontes, all-or-nothing |
| Seleção permitida | Somente em `active-clan.selection-worlds` |
| Comando | Alias fixo `/clan-selecionar` |
| Gestão do espelho | Read-only com falha explícita em mutações |
| TitansBattle | `ActiveClanGroup` com identidade composta |
| aEventos | Aguarda `ensureActiveClan` antes da entrada |
| Configuração local | `mysql.*`, `clan-sources` e active-clan em `sync.yml` |
| Compatibilidade de config | Corte direto, sem fallback de `config.yml` |
| Java | SimpleClans inteiro passa a exigir Java 25 |

## Fora de escopo

- Migrar o lock de 72 horas para o SimpleClans
- Bridge de chat entre events e nodes de origem
- Espelhar a roster completa da origem
- Espelhar ranks, relações, homes, banco, economia ou KDR
- Permitir gestão de clã no servidor de eventos
- Migrar o ledger global antigo
- Suportar mais de um servidor central compartilhando escolhas ativas
- Preservar compatibilidade com Java anterior ao 25
- Ler ou migrar `mysql.*` antigo de `config.yml`

## Topologia

```text
Nodes de origem (survival / oneblock)
  - instance.runtime: full
  - league.role: node
  - MySQL local de clãs (fonte de verdade)
  - SimpleClans completo
  - LeaguePointsService limitado ao próprio groupId

Servidor de liga sem presença, quando necessário
  - instance.runtime: league-only
  - league.role: core
  - liga global, períodos e API
  - sem ClanManager e sem diretório remoto

Servidor central de eventos
  - instance.runtime: events
  - league.role: core
  - liga global e períodos
  - RemoteClanDirectory read-only
  - ActiveClanSelectionStore em active-clans.db
  - ActiveClanService
  - ClanManager com espelhos read-only
  - chat de clã local e friendly fire

TitansBattle
  - elegibilidade
  - lock de 72 horas
  - ActiveClanGroup fixo durante o evento
  - outbox de pontos

aEventos
  - aguarda ActiveClanService
  - usa ClanPlayer / Clan / friendly fire
```

Os bancos de origem continuam sendo os únicos donos de `sc_clans` e
`sc_players`. O servidor de eventos persiste apenas a escolha ativa e o ledger
global da liga.

## Runtime e bootstrap

### Seleção explícita

`sync.yml` define `instance.runtime` com um dos valores:

- `full`: runtime normal do SimpleClans;
- `league-only`: somente liga e interfaces associadas;
- `events`: liga central mais presença de clãs ativos.

Combinações suportadas:

| `instance.runtime` | `league.role` | Resultado |
|--------------------|---------------|-----------|
| `full` | `node` | Válido |
| `league-only` | `core` | Válido |
| `events` | `core` | Válido |

Qualquer outra combinação falha no startup com mensagem explícita. Runtime e
papel não são inferidos um do outro.

### Componentes do runtime `EVENTS`

Inicializa:

1. Settings, `sync.yml` e idioma
2. `LeagueModule` no papel `core`
3. `RemoteClanDirectory`
4. `ActiveClanSelectionStore`
5. `ActiveClanService`
6. `ClanManager` no modo de espelhos
7. `PermissionsManager` somente para checks Bukkit, sem grupos automáticos
8. Chat local, friendly fire e menu de seleção
9. Comandos públicos permitidos
10. Redis da liga, se configurado

Não inicializa:

- `StorageManager` normal
- banco local de clãs
- economia e `ClanBankService`
- homes e proteção territorial
- KDR e gravação de kills
- ranks, relações, requests ou permissões automáticas de clã
- sync de clãs e threads Discord
- tarefas periódicas do runtime completo
- listeners e comandos normais fora das allowlists

Falha de um subsistema não deve transformar o runtime em `full`. O módulo
afetado fica indisponível e registra um erro acionável.

## Configuração em `sync.yml`

O arquivo local por instância passa a concentrar identidade, runtime, conexões e
seleção:

```yaml
sync:
  method: redis
  require-mysql: false
  redis:
    uri: redis://localhost:6379
    channel: simpleclans:sync

instance:
  runtime: events
  server-id: events-core
  group-id: ''

# Armazenamento principal dos clãs no runtime full.
# O runtime events ignora este bloco.
mysql:
  enable: false
  host: localhost
  port: 3306
  database: ''
  username: ''
  password: ''
  table_prefix: sc_

league:
  role: core
  mysql:
    host: localhost
    port: 3306
    database: simpleclans_league
    username: simpleclans_league
    password: ''
    table-prefix: sc_

active-clan:
  selection-worlds:
    - world
    - lobby

clan-sources:
  survival:
    mysql:
      host: localhost
      port: 3306
      database: simpleclans_survival
      username: simpleclans_events_reader
      password: ''
      table-prefix: sc_
  oneblock:
    mysql:
      host: localhost
      port: 3306
      database: simpleclans_oneblock
      username: simpleclans_events_reader
      password: ''
      table-prefix: sc_
```

O bloco `mysql.*` é removido de `config.yml`. Não existe migração automática,
fallback ou leitura legada: o operador deve mover os valores antes de iniciar a
nova versão. `SettingsManager` deixa de ser a fonte dessas chaves e os
consumidores passam a usar `SyncSettingsManager`.

A validação de `sync.require-mysql` considera o runtime. Ela exige o MySQL
principal somente em `full`; `events` e `league-only` não dependem desse banco.

`clan-sources` e `active-clan.selection-worlds` são obrigatórios somente no
runtime `EVENTS`. Cada chave de `clan-sources` deve existir em `league.groups`.
Grupos canônicos sem fonte não participam da seleção no events.

## Java 25 e HikariCP

O projeto inteiro passa a compilar com `release 25` e a exigir Java 25 em build,
testes e runtime. Não será mantido artefato compatível com Java 8.

O HikariCP 5.1.0 usado pelo diretório remoto sai do TitansBattle e passa a ser
dependência sombreada e relocada do SimpleClans. O diretório usa:

- um pool por origem;
- no máximo duas conexões por pool;
- timeouts explícitos de conexão e aquisição;
- executor limitado em vez de cached thread pool;
- fechamento de pools e executor no `onDisable`.

O TitansBattle remove HikariCP quando nenhuma outra classe continuar usando a
dependência.

## Identidade dos espelhos

A identidade canônica permanece:

- `groupId`: origem, como `survival`;
- `clanId`: `sc_clans.id` no banco da origem;
- tag e nome: snapshots de exibição.

### `Clan` espelhado

Um `Clan` espelhado é criado por factory interna e possui:

- `LeagueClanRef` atual;
- `isMirror() == true`;
- `groupId` e `clanId` imutáveis;
- tag e nome atualizáveis apenas por operação interna de refresh de snapshot.

Semântica de igualdade:

- dois espelhos são iguais somente por `groupId + clanId`;
- espelho e clã normal nunca são iguais;
- dois clãs normais mantêm a semântica legada por tag;
- `hashCode` segue a mesma identidade;
- `compareTo` usa tag para ordenação visual e identidade composta como
  desempate de espelhos.

### Índices no `ClanManager`

No runtime `EVENTS`, o manager mantém:

- `Map<LeagueClanRef, Clan>` lógico por identidade composta;
- `Map<UUID, ClanPlayer>` por jogador;
- índice auxiliar de tags somente para busca inequívoca.

`getClan(tag)` retorna um espelho apenas quando existe exatamente um resultado.
Tags ambíguas retornam vazio/null e nunca escolhem uma origem arbitrariamente.
Integrações devem preferir lookup por jogador ou `LeagueClanRef`.

Jogadores com o mesmo `groupId + clanId` compartilham a mesma instância de
`Clan`. Tags iguais em grupos distintos produzem objetos diferentes e não
colidem em mapas, sets, aEventos ou TitansBattle.

## Diretório remoto

### Consulta de descoberta

A descoberta consulta todas as fontes configuradas em paralelo:

```sql
SELECT c.id, c.tag, c.name
FROM `<prefix>players` p
JOIN `<prefix>clans` c ON c.tag = p.tag
WHERE p.uuid = ?
```

Falha em qualquer fonte descarta o resultado completo e retorna
`UNAVAILABLE`. Resultados parciais nunca são usados para auto-seleção ou menu.

### Revalidação de escolha persistida

Quando existe uma escolha persistida, o serviço consulta somente a pool do
`groupId` escolhido e compara `c.id`. Uma origem saudável não depende da
disponibilidade das demais para restaurar o jogador.

Os resultados distinguem:

- membership válida;
- membership definitivamente ausente;
- origem indisponível ou erro transitório.

Somente ausência confirmada permite apagar a escolha. Erro transitório nunca
remove seleção persistida ou espelho válido já existente.

## Persistência da escolha

O runtime `EVENTS` usa `plugins/SimpleClans/active-clans.db`, independente de
`StorageManager`:

```sql
CREATE TABLE IF NOT EXISTS sc_active_clan_selection (
  player_uuid VARCHAR(36) NOT NULL PRIMARY KEY,
  group_id VARCHAR(64) NOT NULL,
  clan_id BIGINT NOT NULL,
  clan_tag_snapshot VARCHAR(25) NOT NULL,
  clan_name_snapshot VARCHAR(100) NOT NULL,
  selected_at BIGINT NOT NULL
);
```

`ActiveClanSelectionStore` possui conexão e executor próprios. Operações SQLite
não executam na thread principal. O store fecha conexão e executor no shutdown.

Somente a escolha é persistida. `Clan` e `ClanPlayer` são reconstruídos no login
e descartados quando deixam de representar jogadores online.

## API pública

```java
public interface ActiveClanService {
    Optional<LeagueClanRef> getActiveClan(UUID playerUuid);

    CompletionStage<ActiveClanResult> ensureActiveClan(Player player);

    CompletionStage<ActiveClanResult> openSelectionMenu(Player player);

    boolean canChangeSelection(Player player);
}
```

`ActiveClanResult` distingue:

- `READY`: ativo válido e materializado;
- `NO_CLAN`: nenhuma membership remota;
- `UNAVAILABLE`: diretório ou persistência indisponível;
- `DENIED`: troca necessária fora de mundo permitido;
- `CANCELLED`: jogador offline ou operação obsoleta.

`getActiveClan` é consulta síncrona apenas do estado materializado. Nunca executa
JDBC ou SQLite.

Quando a resolução precisa abrir o menu, a `CompletionStage` retornada por
`ensureActiveClan` permanece pendente. Ela só completa depois de uma seleção
válida (`READY`) ou de um resultado terminal. `MENU_OPENED` é estado interno da
sessão de seleção, não resultado público. Fechar o inventário sem escolher,
sair do servidor ou invalidar a geração completa a operação com `CANCELLED`.

## Fluxo de resolução

O SimpleClans chama `ensureActiveClan` no `PlayerJoinEvent` do runtime `EVENTS`.
Consumidores podem chamar o mesmo método para aguardar o resultado; chamadas
simultâneas do mesmo UUID compartilham uma única operação em andamento.

### Com escolha persistida

1. Ler a escolha no SQLite.
2. Revalidar somente a origem escolhida.
3. Se válida, atualizar snapshots quando necessário.
4. Materializar o espelho na thread principal.
5. Retornar `READY`.

Restaurar uma escolha válida não depende de `selection-worlds`, pois não é uma
troca.

### Sem escolha válida

1. Consultar todas as fontes.
2. Zero memberships: `NO_CLAN`.
3. Uma membership: auto-selecionar somente em mundo permitido.
4. Várias memberships: abrir menu somente em mundo permitido.
5. Fora de mundo permitido: `DENIED`.

### Troca e confirmação

O comando fixo `/clan-selecionar` abre o menu apenas quando
`canChangeSelection` é verdadeiro.

Cada resolução/menu recebe uma geração por jogador. Quit, nova resolução ou
novo menu invalidam gerações anteriores. No clique, o serviço confirma:

- jogador ainda online;
- mundo ainda permitido;
- menu ainda atual;
- membership ainda vinculada ao mesmo `groupId + clanId`.

A troca segue a ordem:

1. Revalidar a membership escolhida.
2. Persistir a nova seleção.
3. Substituir o espelho na thread principal.

Falha de persistência mantém o ativo anterior. Na primeira seleção, deixa o
jogador sem ativo.

### Threading

- JDBC remoto e SQLite: executores limitados fora da thread principal;
- Bukkit, inventários e mutação de `ClanManager`: thread principal;
- continuações obsoletas: descartadas pela geração do jogador;
- quit: invalida operações pendentes antes de remover o espelho.

## Espelho read-only

### Estado permitido

- `getClanPlayer()` e `getClan()`
- tag e nome de exibição
- chat de clã local
- friendly fire efêmero por `ClanPlayer`
- canal/mute e preferências efêmeras necessárias ao chat
- agrupamento por objeto `Clan`

### Estado proibido

- create e disband
- invite, kick, promote e demote
- tag, nome ou descrição por API pública
- home, bank, taxa e economia
- ranks, allies, rivals e guerras persistentes
- writes em tabelas normais do SimpleClans

Comandos são bloqueados por não registro. Se outro plugin chamar diretamente um
mutador proibido de um espelho, o método lança `UnsupportedOperationException`.
Não existe no-op silencioso nem alteração somente em memória.

O `ActiveClanService` usa operações internas específicas para criação, refresh
de snapshot, associação e limpeza; esses caminhos não ficam expostos como
mutadores públicos.

## Allowlists do runtime `EVENTS`

### Comandos

- `ActiveClanSelectionCommand`: `/clan-selecionar`
- `ChatCommand`
- `LeagueCommands`
- `LeaguePeriodAdminCommands`

Não registrar `GeneralCommands`, comandos staff normais, comandos de gestão ou
comandos cujas consultas dependam da roster completa.

### Listeners

- listener próprio de login/quit do active clan
- listener próprio de chat do events
- `FriendlyFire`
- inventário/menu de seleção
- inventários e eventos públicos da liga

Não reutilizar `SCPlayerListener` completo, `PlayerDeath`, proteção, broadcast,
Discord/thread sync ou listeners que chamem `StorageManager`.

O `ChatManager` do runtime `EVENTS` registra somente o `SpigotChatHandler`.
Handlers de proxy e Discord não são carregados, porque bridge com nodes de
origem está fora de escopo.

## Ciclo de vida dos espelhos

- Login/ensure válido: cria ou reutiliza o espelho composto.
- Troca: remove o jogador do espelho anterior após persistir o novo ativo.
- Quit: remove o jogador do espelho, mas preserva a escolha no SQLite.
- Último membro online removido: descarta o `Clan` espelhado.
- Membership revogada: apaga seleção e remove espelho.
- Falha transitória: não executa limpeza destrutiva.
- Shutdown: invalida operações, limpa memória e fecha recursos.

## Impacto no TitansBattle

Remover:

- `RemoteClanDirectory` e suas pools;
- `RemoteClanSourceConfig`;
- `ClanSelectionService` e menu/listener próprios;
- `RemoteClanGroup` e `RemoteClanGroupManager`;
- `clan-sources` do `config.yml`;
- HikariCP, se não houver outro consumidor.

Adicionar `ActiveClanGroup`, que:

- contém o `LeagueClanRef` selecionado;
- usa `groupId + ":" + clanId` como ID;
- mantém somente participantes atribuídos;
- não consulta banco;
- não expõe `disband` ou outra mutação de clã.

Fluxo de entrada:

1. Validar elegibilidade existente.
2. Aguardar `ActiveClanService.ensureActiveClan(player)`.
3. `READY`: obter o `LeagueClanRef` ativo.
4. Avaliar lock de 72 horas.
5. Resolver `ActiveClanGroup`.
6. Chamar `BaseGame.onJoin` com o grupo explícito.
7. Preservar o mesmo ref na atribuição e na outbox.

Se o menu for necessário, a mesma `CompletionStage` permanece pendente até
`READY` ou cancelamento; o TitansBattle não registra listener adicional nem faz
polling. `NO_CLAN`, `DENIED`, `UNAVAILABLE` e `CANCELLED` produzem mensagens
diferentes. O grupo fixado não muda quando o ativo do SimpleClans muda depois
da entrada.

## Impacto no aEventos

A integração SimpleClans deixa de ser totalmente síncrona no início da entrada.
Antes de Guerra ou outro evento de clãs chamar `ClanEventSession.track`, o
aEventos deve aguardar `ensureActiveClan` e aceitar somente `READY`.

Depois do gate:

- `ClanHooks.findMember` continua síncrono;
- o objeto `Clan` continua sendo o identificador da sessão;
- igualdade composta separa tags iguais de origens diferentes;
- friendly fire continua sendo alterado apenas no `ClanPlayer` espelhado;
- clear/leave restaura o friendly fire efêmero.

Essa adaptação é obrigatória; não existe garantia baseada apenas em ordem de
listeners ou tempo esperado da consulta remota.

## Liga e pontuação

O contrato permanece:

- nodes pontuam somente o próprio `groupId`;
- events/core aceita qualquer grupo canônico;
- TitansBattle envia o `LeagueClanRef` fixado pela outbox;
- ranking e histórico usam `groupId + clanId`;
- tag e nome continuam snapshots de exibição.

## Tratamento de falhas

| Falha | Comportamento |
|-------|---------------|
| Configuração inválida | Subsistema afetado indisponível e erro acionável |
| Origem da escolha indisponível | `UNAVAILABLE`, preserva seleção |
| Outra origem indisponível durante restauração | Não interfere |
| Origem indisponível durante descoberta | Descarta todos os resultados |
| Membership ausente com consulta válida | Remove seleção e espelho |
| SQLite falha antes da primeira seleção | Sem ativo, `UNAVAILABLE` |
| SQLite falha durante troca | Mantém ativo anterior |
| Jogador sai durante operação | `CANCELLED`, sem materialização |
| Mundo muda com menu aberto | Clique cancelado, sem persistência |
| Resultado antigo chega depois de nova operação | Resultado descartado |

Falhas do active clan não alteram o ledger, lock ou outbox. Elas impedem apenas
novas entradas que exigem um clã ativo.

## Validação

### SimpleClans

- matriz de `instance.runtime + league.role` aceita somente combinações válidas;
- `mysql.*` é lido somente de `sync.yml`;
- não existe fallback para `config.yml`;
- runtime `EVENTS` inicia sem `StorageManager` e sem tarefas normais;
- duas origens com a mesma tag permanecem distintas;
- busca ambígua por tag não escolhe arbitrariamente;
- mutações de espelhos lançam `UnsupportedOperationException`;
- restauração consulta somente a origem persistida;
- descoberta continua all-or-nothing;
- falha transitória não apaga seleção;
- membership revogada remove seleção;
- falha no SQLite preserva o ativo anterior;
- chamadas concorrentes são coalescidas;
- operação aguardando menu completa após seleção ou cancelamento;
- resultados e menus obsoletos são ignorados;
- restart reconstrói o espelho;
- último quit remove o espelho;
- chat e friendly fire respeitam identidade composta;
- pools, executor e SQLite fecham no shutdown;
- nenhum caminho `EVENTS` escreve em tabelas normais.

### TitansBattle

- `ActiveClanGroup` usa ID composto;
- tags iguais de origens diferentes não colidem;
- grupo atribuído permanece fixo durante o evento;
- cada status do serviço gera resposta correta;
- lock e outbox usam o mesmo `LeagueClanRef`;
- nenhuma configuração, pool ou consulta remota de clãs permanece.

### aEventos

- entrada aguarda `ensureActiveClan`;
- somente `READY` prossegue;
- tags iguais de origens diferentes permanecem separadas;
- friendly fire é ativado e restaurado corretamente.

### Smoke final

Usar duas origens com a mesma tag e validar:

1. restauração e seleção;
2. `/clan-selecionar` e rejeição de menu obsoleto;
3. `/g` isolado por identidade composta;
4. Guerra/aEventos;
5. TitansBattle, lock e outbox;
6. pontuação no mesmo `LeagueClanRef` atribuído;
7. restauração com outra origem indisponível;
8. descoberta bloqueada quando uma origem está indisponível;
9. ausência de writes em `sc_clans`, `sc_players`, economia, homes e relações.

Todos os projetos são testados e empacotados com Java 25.

## Riscos e mitigações

| Risco | Mitigação |
|-------|-----------|
| Colisão de tags | Identidade no `Clan` e índices compostos |
| Código assume storage local | Runtime dedicado sem registro desses caminhos |
| Mutação direta por plugin | `UnsupportedOperationException` em espelhos |
| Resultado assíncrono obsoleto | Geração por jogador e mutações na thread principal |
| Troca por menu antigo | Rechecagem de mundo, online, geração e membership |
| Queda de origem não selecionada | Restauração consulta somente a origem persistida |
| Resultado parcial na escolha | Descoberta all-or-nothing |
| Divergência SQLite/memória | Persistir antes de substituir o espelho |
| Grupo muda durante TitansBattle | `ActiveClanGroup` e ref fixados no join |
| aEventos consulta cedo demais | Gate assíncrono obrigatório antes de track |

## Ordem sugerida de implementação

1. Elevar SimpleClans para Java 25.
2. Mover `mysql.*` para `sync.yml` e adicionar `instance.runtime`.
3. Implementar bootstrap e allowlists do runtime `EVENTS`.
4. Mover HikariCP e o diretório remoto para SimpleClans.
5. Implementar `ActiveClanSelectionStore`.
6. Implementar `ActiveClanService`, concorrência e gerações.
7. Adicionar identidade composta e guardas read-only aos espelhos.
8. Implementar listener, menu e `/clan-selecionar`.
9. Validar chat e friendly fire no events.
10. Substituir grupos remotos por `ActiveClanGroup` no TitansBattle.
11. Adicionar gate assíncrono no aEventos.
12. Executar suites e smoke final em Java 25.
