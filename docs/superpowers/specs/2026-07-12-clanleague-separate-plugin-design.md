# ClanLeague como Plugin Separado

Date: 2026-07-12  
Repository: SimpleClans-Ender (SimpleClans na raiz + ClanLeague irmão)

## Status

Design aprovado em brainstorming. Layout do repositório revisado para manter
SimpleClans na raiz (paths iguais ao upstream) e ClanLeague como projeto irmão.
Pronto para plano de implementação.

## Objetivo

Extrair o sistema de liga de clãs para um plugin próprio (`ClanLeague`), com jar
separado. A liga é global na rede; os dados normais de clãs permanecem isolados
por grupo de instâncias no SimpleClans.

SimpleClans nos nodes consome a API do ClanLeague só para menus e exibição.
O servidor de eventos roda apenas ClanLeague — sem SimpleClans.

## Acordos de produto

- Topologia híbrida `core` / `node` (jar em todos os servers relevantes).
- MVP: períodos, ledger, ranking/histórico, API Java, comandos admin, Redis
  apenas para invalidação de cache.
- Pontuação: comando admin + API Java local (Bukkit Services). TitansBattle e
  outbox ficam fora do MVP.
- Menus da liga somente nos nodes, via SimpleClans.
- Sem overengineering: sem modo `league-only`, sem outbox, sem HTTP entre
  servers, sem execução de prêmios.

## Topologia e responsabilidades

### Artefatos

| Artefato | Papel |
| --- | --- |
| `ClanLeague` | Plugin + API pública: MySQL global, períodos, ledger, ranking, Services API, admin, Redis de invalidação |
| `SimpleClans` | Soft-depend de ClanLeague: menus/placeholders; clãs no MySQL local do grupo |

### Papéis

| | **core** (eventos) | **node** (survival, oneblock…) |
| --- | --- | --- |
| SimpleClans | não instala | sim |
| ClanLeague | sim | sim |
| MySQL clãs | — | banco do grupo |
| MySQL liga | mesmo global | mesmo global |
| DDL / schema da liga | só o core | só valida |
| Ciclo de períodos | só o core | não cria/altera |
| Pontos (API/comando) | qualquer `groupId` cadastrado | só o `groupId` da instância |
| Menus da liga | não | via SimpleClans |

### Identidade

Participante da liga: `groupId + clanId`.

- `groupId`: origem estável (`survival`, `oneblock`, …).
- `clanId`: id imutável do registro no MySQL local daquele grupo.
- Tag e nome são snapshots de exibição; mudança de tag/nome não divide
  pontuação.
- Mesma tag em grupos diferentes = participantes distintos.
- Após disband, reutilizar a tag com outro `clanId` não herda histórico.

### Fluxo resumido

1. Core sobe, cria/atualiza schema global e controla períodos.
2. Node conecta clãs ao MySQL do grupo e liga ao MySQL global.
3. Pontos entram por API ou comando admin → ledger global (transação fora da
   thread principal).
4. Após commit, Redis publica invalidação compacta.
5. Nodes leem ranking/histórico via `LeagueQueryService` e renderizam menus.

## Modelo de dados (MySQL global)

Somente dados da liga. Sem tabelas de reward runs no MVP.

### `league_periods`

- `id`, `type` (`MONTHLY` | `SEASON`), `slug`, `display_name`
- `starts_at`, `ends_at`
- `status` (`SCHEDULED` | `ACTIVE` | `CLOSED`)
- `closed_at`, `closed_by`, `created_at`, `created_by`

Regras:

- Mensal: criado automaticamente no core pela timezone configurada.
- Temporada: criada por admin no core; no máximo uma temporada ativa recebendo
  pontos; temporadas não se sobrepõem.
- Histórico permanece consultável após `CLOSED`.

### `league_point_entries`

Ledger imutável:

- `id`, `period_id`
- `clan_group_id`, `clan_id`
- `clan_group_name_snapshot`, `clan_tag_snapshot`, `clan_name_snapshot`
- `points_delta`, `reason`, `operation` (`ADD` | `REMOVE`)
- `created_at`, `created_by`, `server_name`, `operation_key`

Regras:

- Ranking = soma por `period_id + clan_group_id + clan_id`.
- Unicidade idempotente: `period_id + operation_key`.
- Mesma chave + mesmo payload → `ALREADY_APPLIED`.
- Mesma chave + payload divergente → `CONFLICT` (não altera o ledger).
- Escopo mensal + temporada: no máximo uma linha por período, mesma transação.
- Exibição atual usa snapshots da entrada mais recente; histórico preserva cada
  operação.

## API pública (Bukkit Services)

ClanLeague registra serviços no mesmo processo. Sem I/O JDBC na thread
principal.

### `LeaguePointsService`

- `submit(LeaguePointsRequest) → CompletionStage<LeaguePointsResult>`
- Request: `LeagueClanRef`, pontos, escopo, motivo, autor, `operationKey`
- Resultado: `APPLIED`, `ALREADY_APPLIED`, `CONFLICT`, `REJECTED`, falha
  transitória

Comportamento:

1. Liga disponível?
2. `groupId` existe no registro canônico?
3. Core: qualquer grupo; node: somente `instance.group-id`
4. Resolve display name do grupo pelo registro (não confia no caller)
5. Resolve períodos (node não cria/altera períodos)
6. Grava fora da thread principal
7. Publica Redis só depois do commit

### `LeagueQueryService`

Leitura para menus/placeholders: período atual, ranking, histórico de um clã,
detalhes.

### `LeagueGroupRegistry`

Grupos canônicos e display names a partir da config do ClanLeague.

## Comandos admin (ClanLeague)

- **core:** criar/promover/encerrar temporada; `addpoints`/`removepoints` por
  `groupId + clanId` (qualquer grupo cadastrado).
- **node:** `addpoints`/`removepoints` só para clãs do grupo local (resolve
  `clanId`/tag/nome via SimpleClans quando presente).
- Jogador comum não usa ranking via ClanLeague; isso fica nos menus do
  SimpleClans.

## Integração SimpleClans (nodes)

- Soft-depend: se ClanLeague estiver ausente ou indisponível, menus da liga
  ocultam ou mostram indisponível.
- Consome `LeagueQueryService` / registry; não implementa ledger nem períodos.
- Exibe display name do grupo junto da tag quando fizer sentido (ranking
  global).
- Recompensas, se existirem nos YAML, são só texto visual — sem execução.

## Redis

- Pub/sub de invalidação após commit MySQL (período alterado; pontos de
  `groupId+clanId`).
- MySQL é a fonte da verdade.
- Redis fora do ar não para a liga; no máximo atrasa refresh de cache.

## Configuração mínima (ClanLeague)

- `role`: `core` | `node`
- `group-id`: obrigatório no node
- MySQL global da liga
- Redis
- timezone
- registro de grupos (`id` → display name)

Sem sync de clãs entre grupos. Sem outbox.

## Estrutura do repositório

Layout pensado para **facilitar merges com o upstream** do SimpleClans:

```text
/
  pom.xml              # continua sendo o POM do SimpleClans
  src/                 # código SimpleClans — paths idênticos ao upstream (NÃO mover)
  clanleague/
    pom.xml            # plugin ClanLeague (Maven próprio)
    src/
```

- SimpleClans permanece na raiz (`pom.xml` + `src/`), como no projeto upstream.
- `clanleague/` é um projeto Maven **irmão**, não exige relocação de fontes do SC.
- Dois jars por release; versões alinhadas no mesmo repo (mesma versão ou BOM/combinada no CI).
- Build: instalar/compilar `clanleague` e em seguida o SimpleClans da raiz (CI pode orquestrar os dois). Reactor Maven único é opcional e **não** deve mover `src/`.

Dependências:

- ClanLeague **não** depende de SimpleClans
- SimpleClans **opcionalmente** depende da API do ClanLeague (`provided`)
- Node: ambos os jars; core: só ClanLeague

Atualizações do upstream:

- Merges tocam sobretudo `src/` e o `pom.xml` da raiz — conflitos da liga ficam isolados em `clanleague/` e nos poucos arquivos de integração (softdepend, menus, `databaseId`, hook).

## Fora do MVP

- TitansBattle, outbox, bloqueio de 72h
- SimpleClans no servidor de eventos / modo `league-only`
- Execução automática ou manual de prêmios
- Sincronização ou migração de clãs entre grupos
- Transporte HTTP/remoto entre servers (API local + MySQL + Redis)

## Critérios de pronto

1. Core sobe, cria schema e gerencia períodos.
2. Node pontua só o próprio grupo; core pontua qualquer grupo via API/comando.
3. Ranking/histórico corretos com `groupId+clanId` (tags iguais em grupos
   diferentes não se misturam).
4. Idempotência por `operation_key` funciona.
5. Menus no SimpleClans (node) leem a API; Redis invalida cache.
6. Sem SimpleClans no eventos, admin da liga ainda funciona.
7. Falha do MySQL global não derruba clãs locais no node; node sem schema
   desliga só o módulo de liga com log claro.

## Referência

Ideias e domínio reaproveitados da implementação embutida em
`SimpleClans_old` (ledger, períodos, `LeagueClanRef`, papéis core/node, Redis
de invalidação), com superfície deliberadamente menor e fronteira de plugin
separada.
