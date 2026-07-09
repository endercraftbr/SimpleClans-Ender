# Liga Global com Grupos de Clãs Isolados

## Status

Design aprovado para implementação posterior. Não há migração de dados: os
bancos locais de clãs e o banco global da liga começarão vazios.

## Objetivo

Separar os clãs por grupo de instâncias, mantendo uma única liga global. Um
jogador no servidor central de eventos escolhe qual dos seus clãs disputará
cada evento de clãs. A pontuação será atribuída somente ao clã selecionado,
mesmo se ele tiver clãs em vários grupos ou tags iguais existirem em grupos
diferentes.

Exemplo de grupos iniciais:

| Grupo | Instâncias |
| --- | --- |
| `survival` | `survival`, `survival-coragem`, `survival-fertilidade` |
| `oneblock` | `oneblock`, `oneblock-afk` |

## Limites de Escopo

Incluído:

- MySQL local exclusivo para os dados normais do SimpleClans de cada grupo.
- MySQL global exclusivo para períodos, pontuação, ranking e histórico da liga.
- Seleção de clã no TitansBattle central e atribuição de pontos ao clã escolhido.
- Exibição do grupo de origem na lore do ranking e dos detalhes da liga.
- Pontuação da liga por instâncias de jogo adicionais.

Excluído:

- Migração, fallback ou suporte aos dados globais atuais.
- Sincronização de clãs entre grupos.
- Entrega automática de prêmios, comandos de prêmio ou repasse de prêmio entre servidores.
- Avisos de pontuação no mural/chat do clã de origem.

## Topologia e Responsabilidades

Cada instância de jogo conecta o armazenamento normal do SimpleClans ao MySQL
do seu grupo. Instâncias do mesmo grupo usam o mesmo banco local. Clãs, membros,
relações, banco, taxa e todos os demais dados normais nunca saem desse grupo.

Todas as instâncias que participam da liga também conectam o módulo de liga ao
mesmo MySQL global, independente do banco local de clãs. O SimpleClans terá
somente dois papéis de liga:

- `core`: executado no servidor central de eventos; cria/atualiza o schema da
  liga e é o único responsável por criar, promover e encerrar períodos.
- `node`: executado nas instâncias de jogo; lê a liga e pode lançar pontos,
  mas não controla o ciclo de vida de períodos nem executa prêmios.

O servidor central de eventos instala o SimpleClans como provedor da API da
liga. Ele não é uma fonte de clãs e não consulta os bancos locais dos grupos.
O TitansBattle usa essa API para pontuar; ele nunca grava SQL nas tabelas da
liga.

## Configuração

`sync.yml` mantém a identidade por instância e recebe a identidade por grupo e
a conexão global da liga. O valor de `server-id` é único por instância e serve
para auditoria; o `group-id` é compartilhado pelas instâncias de um grupo.

```yaml
instance:
  server-id: survival-01
  group-id: survival

league:
  role: node # core somente no servidor de eventos
  mysql:
    host: mysql-global.example
    port: 3306
    database: simpleclans_league
    username: simpleclans_league_node
    password: ''
    table-prefix: sc_
```

`config.yml` conserva `league.auto-rewards: false`. Não haverá papel
`viewer`, nem `reward-master` para este desenho.

O `config.yml` do TitansBattle no servidor central terá as fontes locais de
clãs. Cada fonte define o `group-id`, o nome visível na lore, a conexão MySQL
de leitura e o prefixo de tabela:

```yaml
clan-sources:
  survival:
    display-name: Survival
    mysql:
      host: mysql-survival.example
      port: 3306
      database: simpleclans_survival
      username: titansbattle_reader
      password: ''
      table-prefix: sc_
  oneblock:
    display-name: OneBlock
    mysql:
      host: mysql-oneblock.example
      port: 3306
      database: simpleclans_oneblock
      username: titansbattle_reader
      password: ''
      table-prefix: sc_
```

As credenciais do TitansBattle recebem somente `SELECT` em `sc_players` e
`sc_clans` de cada fonte. O usuário global da liga usado por um `node` recebe
leitura e escrita somente nas tabelas `sc_league_*`; o usuário usado pelo
`core` também pode criar e alterar essas tabelas.

## Modelo de Dados da Liga

A identidade de um participante será `LeagueClanRef`:

- `groupId`: identificador estável, como `survival`.
- `groupDisplayName`: nome exibido na lore, como `Survival`.
- `clanTag`: tag do SimpleClans.
- `clanName`: nome atual do clã para o snapshot da operação.

`groupId + clanTag` é a chave lógica de ranking, histórico e auditoria. A tag
isolada deixa de identificar um clã da liga.

O MySQL global conterá apenas as tabelas da liga. `sc_league_point_entries`
adicionará `clan_group_id`, `clan_group_name_snapshot` e `operation_key`. As
consultas, índices e agrupamentos usarão `period_id`, `clan_group_id` e
`clan_tag`. A unicidade de reenvio será `period_id + operation_key`.

Uma solicitação de pontos terá uma `operationKey` estável, gerada pelo modo que
originou a pontuação. Uma repetição após timeout, reinício ou retry não cria
uma segunda linha para o mesmo período. Uma solicitação que vale para mensal e
temporada gera no máximo uma linha por período.

O ranking mostra `clanName` e a lore mostra `groupDisplayName`. Histórico e
detalhes recebem a chave composta; clãs com a mesma tag em grupos diferentes
permanecem entradas distintas.

## Alterações no SimpleClans

1. Separar `LeagueStorage` de `StorageManager`: ele passa a receber sua própria
   conexão MySQL global e não cria mais tabelas de liga no banco local de clãs.
2. Introduzir a configuração de papel `core`/`node` e bloquear tarefas de
   período, comandos administrativos de ciclo de vida e qualquer execução de
   prêmio fora do `core`.
3. Substituir APIs internas que recebem `Clan` por APIs que recebem
   `LeagueClanRef`. A API não tentará localizar um `Clan` local para inserir
   pontos, notificar membros ou criar mural.
4. Expor um serviço Java público para outros plugins, por exemplo
   `LeaguePointsService`, que recebe a referência, os pontos, o escopo, o
   motivo, o criador e a chave de operação.
5. Atualizar `LeagueManager`, calculadora de ranking, GUI, histórico, filtros,
   Redis de invalidação existente e testes para usar a chave composta.
6. Manter recompensas apenas como dados visuais. Nenhum papel executa
   `LeagueRewardRunner` automaticamente.

## Alterações no TitansBattle

1. Criar um diretório remoto de clãs que consulta todas as fontes configuradas
   fora da thread principal e retorna `LeagueClanRef` para o jogador.
2. Para um evento em modo de grupos, executar a consulta depois da atual
   validação de cadastro:
   - sem clã: negar entrada;
   - um clã: selecionar e entrar diretamente;
   - vários clãs: abrir inventário de seleção.
3. O menu mostra um item por clã elegível. O nome exibe o clã, e a lore exibe
   a tag e o servidor/grupo de origem. O clique valida de novo o vínculo do
   jogador com o mesmo banco antes de permitir a entrada.
4. Criar um grupo remoto de evento com identificador único `groupId:clanTag`.
   `BaseGame` e as subclasses usarão esse grupo fixado no participante em vez
   de resolver dinamicamente `Warrior.getGroup()` durante o evento.
5. Descartar a seleção em saída, cancelamento ou fim. Se a consulta falhar, o
   vínculo deixar de existir, o lobby acabar ou as vagas acabarem antes do
   clique, cancelar somente a entrada e informar o jogador.
6. Trocar o comando de console `clanleague addevent ...` por chamada ao
   `LeaguePointsService`. O acumulador agrupa por `groupId + clanTag` e envia
   a `operationKey` da finalização do evento.

## Fluxos Operacionais

1. O `core` inicia primeiro e verifica/cria o schema global da liga.
2. Cada `node` conecta seu armazenamento local ao MySQL do próprio grupo e a
   liga ao MySQL global.
3. O TitansBattle central abre seus pools somente de leitura para as fontes de
   clãs e obtém o `LeaguePointsService` do SimpleClans central.
4. Ao fim de um evento, o serviço global grava pontos de forma idempotente.
5. As instâncias `node` consultam o MySQL global ao montar ranking e histórico.
   Redis pode invalidar cache visual, mas MySQL é a fonte definitiva e o fluxo
   continua correto sem entrega de mensagem Redis.

## Validação

SimpleClans:

- tabelas de liga são criadas somente no MySQL global;
- `core` controla períodos e `node` é bloqueado de controlá-los;
- dois clãs `ALPHA`, em grupos distintos, geram rankings e históricos distintos;
- a mesma `operationKey` não duplica pontuação em retry nem em lançamentos
  concorrentes de `node`;
- recompensas automáticas nunca são disparadas.

TitansBattle:

- diretório retorna nenhum, um ou vários clãs entre fontes diferentes;
- menu contém a origem correta e pula a seleção para um único clã;
- tag igual entre fontes mantém escolhas e grupos de evento distintos;
- vínculo revogado, banco indisponível, lobby encerrado e vaga esgotada não
  adicionam o jogador;
- a escolha permanece estável até o fim;
- pontos de vitória, morte e bônus chegam à identidade escolhida, com retry
  idempotente.

Validação final: testes Maven focados nos dois projetos, `git diff --check` e
teste manual com um jogador que pertence a `survival:ALPHA` e
`oneblock:ALPHA`.
