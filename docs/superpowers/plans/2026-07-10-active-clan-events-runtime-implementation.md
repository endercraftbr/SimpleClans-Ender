# Active Clan Events Runtime Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implementar o runtime `events` do SimpleClans como dono da seleção e materialização do clã ativo, remover consultas remotas do TitansBattle e obrigar o aEventos a aguardar essa resolução antes de aceitar jogadores em eventos de clãs.

**Architecture:** O SimpleClans passa a expor um `ActiveClanService` assíncrono, com diretório MySQL remoto, escolha durável em SQLite e espelhos read-only de `Clan`/`ClanPlayer` no runtime `events`. O TitansBattle consome essa API e fixa um `LeagueClanRef` em `ActiveClanGroup`, preservando lock e outbox. O aEventos adiciona um gate assíncrono em `Guerra.join`, mas continua usando `ClanEventSession`, `ClanPlayer` e `Clan` de forma síncrona depois de `READY`.

**Tech Stack:** Java 25 e Maven no SimpleClans; Paper/Bukkit, ACF, JDBC, SQLite, HikariCP 5.1.0, MySQL, Redis/Jedis, JUnit 5 e Mockito. TitansBattle permanece com source/target Java 17 e aEventos com source/target Java 21, ambos compilados, testados e empacotados com JDK 25 e consumindo o artefato Java 25 do SimpleClans.

## Global Constraints

- Repositórios envolvidos:
  - SimpleClans: `C:\Users\tanz\Documents\develop\endercraft\2.forked\1.modified\SimpleClans`
  - TitansBattle: `C:\Users\tanz\Documents\develop\endercraft\2.forked\1.modified\TitansBattle-Ender`
  - aEventos: `C:\Users\tanz\Documents\develop\endercraft\2.forked\1.modified\aEventos-Ender`
- O design aprovado em `docs/superpowers/specs/2026-07-10-active-clan-events-runtime-design.md` é a fonte de verdade. Não reabrir decisões aprovadas durante a implementação.
- Os três worktrees possuem alterações locais relevantes, inclusive implementação parcial do plano anterior de liga. Antes de editar cada arquivo, executar `git diff -- <arquivo>` e integrar os novos hunks sem apagar ou reverter trabalho existente.
- O plano anterior `docs/superpowers/plans/2026-07-09-global-league-isolated-clan-groups-implementation.md` já originou classes de liga, lock, outbox e diretório remoto. Preservar ledger, períodos, lock de 72 horas e outbox; substituir somente a responsabilidade de seleção e consulta remota descrita neste plano.
- Não usar `git reset`, `git checkout --`, substituição integral de arquivos sujos ou commits que misturem alterações preexistentes. Em arquivo compartilhado e sujo, revisar `git diff` e usar staging interativo.
- `mysql.*`, `clan-sources` e `active-clan.selection-worlds` passam a existir somente em `sync.yml`. Não criar fallback, cópia automática ou migração a partir de `config.yml`.
- O runtime `events` nunca inicializa `StorageManager`, banco normal de clãs, economia, homes, requests, relações, KDR, sync de clãs, Discord ou tarefas do runtime completo.
- Todo JDBC remoto e SQLite executa fora da thread principal. Inventário, Bukkit API e mutações de `ClanManager` executam na thread principal.
- Uma falha transitória nunca apaga a escolha persistida nem desmonta um espelho válido. Somente ausência de membership confirmada na origem escolhida permite limpeza destrutiva.
- `ensureActiveClan` coalesce chamadas concorrentes por UUID. Quando abre menu, a mesma `CompletionStage` permanece pendente até `READY`, `NO_CLAN`, `DENIED`, `UNAVAILABLE` ou `CANCELLED`.
- Espelhos permitem apenas estado efêmero de `ClanPlayer` necessário a chat e friendly fire. Mutadores públicos de domínio em `Clan` espelhado lançam `UnsupportedOperationException`.
- O SimpleClans registra `ActiveClanService` no Bukkit `ServicesManager` no runtime `events` e também o expõe por getter. TitansBattle usa o serviço registrado; aEventos usa a instância já obtida pelo hook.
- Cada task usa red-green nos testes focados indicados. A validação completa e os pacotes dos três projetos ficam exclusivamente na task final.
- Para testar consumidores, instalar primeiro o SimpleClans com `2.19.3-SNAPSHOT` no repositório Maven local usando JDK 25.

---

## Milestone 1 — Contrato de runtime e configuração

### Task 1: Elevar o SimpleClans para Java 25 e centralizar configuração em `sync.yml`

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/runtime/ClanRuntime.java`
- Modify: `pom.xml`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SettingsManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/StorageManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`
- Modify: `src/main/resources/sync.yml`
- Modify: `src/main/resources/config.yml`
- Modify: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManagerTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/runtime/ClanRuntimeTest.java`

**Interfaces:**

```java
public enum ClanRuntime {
    FULL("full"),
    LEAGUE_ONLY("league-only"),
    EVENTS("events");

    public static ClanRuntime fromConfig(String raw);
    public boolean supports(LeagueRole role);
}
```

Adicionar ao `SyncSettingsManager`:

```java
public ClanRuntime getRuntime();
public boolean isMainMysqlEnabled();
public String getMainMysqlHost();
public int getMainMysqlPort();
public String getMainMysqlDatabase();
public String getMainMysqlUsername();
public String getMainMysqlPassword();
public String getMainMysqlTablePrefix();
public Set<String> getActiveClanSelectionWorlds();
```

- [ ] **Step 1: Escrever testes de runtime e configuração que falham**

Cobrir exatamente a matriz válida `full + node`, `league-only + core` e `events + core`; rejeitar qualquer outra combinação e valores desconhecidos. Cobrir leitura de `mysql.*` somente do YAML de sync, `sync.require-mysql` exigindo o MySQL principal apenas em `FULL`, e validação de `selection-worlds`/`clan-sources` somente em `EVENTS`.

- [ ] **Step 2: Executar os testes focados e confirmar a falha**

Run:

```powershell
.\mvnw.cmd -Dtest=ClanRuntimeTest,SyncSettingsManagerTest test
```

Expected: falha de compilação ou assertions porque `ClanRuntime`, os getters novos e a matriz ainda não existem.

- [ ] **Step 3: Implementar o contrato de runtime**

Fazer parsing estrito e case-insensitive dos três valores. `SimpleClans` guarda o runtime efetivo em um campo e mantém temporariamente `isLeagueOnly()` como adaptador derivado de `runtime == LEAGUE_ONLY` para não quebrar os consumidores existentes durante a migração.

- [ ] **Step 4: Mover o MySQL principal para `SyncSettingsManager`**

Remover `MYSQL_ENABLE`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_DATABASE`, `MYSQL_USERNAME`, `MYSQL_PASSWORD` e `MYSQL_TABLE_PREFIX` de `SettingsManager.ConfigField`. Alterar todos os pontos de `StorageManager` para obter esses valores do `SyncSettingsManager`. Não consultar `SettingsManager` nem `config.yml` como fallback.

- [ ] **Step 5: Atualizar os YAMLs padrão**

Adicionar a `sync.yml` os blocos completos `instance.runtime`, `mysql`, `active-clan.selection-worlds` e `clan-sources` do design aprovado. Remover o bloco `mysql` de `config.yml`. Manter `league.groups` em `config.yml` como registro canônico compartilhado e rejeitar qualquer fonte local cujo ID não exista nesse registro.

- [ ] **Step 6: Elevar o build inteiro do SimpleClans para Java 25**

Alterar os dois `<release>8</release>` do `pom.xml` — compilador e Javadocs — para 25. Não manter profile ou artefato Java 8. Confirmar que o `java -version` usado pelo shell é 25 antes dos próximos testes.

- [ ] **Step 7: Executar os testes focados e confirmar sucesso**

Run:

```powershell
.\mvnw.cmd -Dtest=ClanRuntimeTest,SyncSettingsManagerTest,StorageManagerClanIdentityTest test
```

Expected: `BUILD SUCCESS`; matriz, validação contextual e MySQL do sync verdes.

- [ ] **Step 8: Commitar somente esta task**

```powershell
git add -p
git commit -m "feat: add explicit clan runtime configuration"
```

---

## Milestone 2 — Infraestrutura de active clan no SimpleClans

### Task 2: Mover o diretório remoto e HikariCP para o SimpleClans

**Repository:** SimpleClans, removendo os equivalentes do TitansBattle somente na Task 8

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/RemoteClanSourceConfig.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/RemoteClanDirectory.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/RemoteClanDirectoryException.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManager.java`
- Modify: `pom.xml`
- Modify: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/SyncSettingsManagerTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/RemoteClanSourceConfigTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/RemoteClanDirectoryTest.java`

**Interfaces:**

```java
public final class RemoteClanDirectory implements AutoCloseable {
    public CompletionStage<List<LeagueClanRef>> findMemberships(UUID playerUuid);
    public CompletionStage<Optional<LeagueClanRef>> findMembership(
            UUID playerUuid, LeagueClanRef selected);
    @Override public void close();
}
```

Adicionar ao `SyncSettingsManager` nesta task, depois que o tipo existir:

```java
public Map<String, RemoteClanSourceConfig> getClanSources();
```

`findMemberships` é all-or-nothing entre todas as fontes. `findMembership` consulta apenas `selected.getGroupId()`, compara também `clanId` e usa `Optional.empty()` exclusivamente para ausência confirmada; indisponibilidade completa a stage excepcionalmente com `RemoteClanDirectoryException`.

- [ ] **Step 1: Portar os testes existentes e adicionar os casos de falha**

Partir dos testes atuais do TitansBattle, mas mudar o package para `activeclan`. Adicionar: mesma tag em duas origens; falha de uma origem invalida toda descoberta; revalidação consulta apenas a origem selecionada; ID diferente com mesma tag é ausência; grupo sem registro canônico é rejeitado.

- [ ] **Step 2: Executar os testes e confirmar a falha**

```powershell
.\mvnw.cmd -Dtest=RemoteClanSourceConfigTest,RemoteClanDirectoryTest test
```

Expected: falha porque as classes ainda não existem no SimpleClans.

- [ ] **Step 3: Implementar configuração e SQL parametrizado**

Usar a consulta aprovada sobre `<prefix>players` e `<prefix>clans`; validar `table-prefix` antes de interpolá-lo e usar `PreparedStatement` para UUID. Ordenar o resultado final por nome canônico do grupo, tag e identidade composta para estabilizar o menu.

- [ ] **Step 4: Configurar pools e executor limitados**

Adicionar HikariCP 5.1.0 ao SimpleClans, um pool por fonte com `maximumPoolSize=2`, timeouts explícitos e nome contendo `groupId`. Usar executor fixo dimensionado por `min(fontes, limite configurado em código)`; não usar cached thread pool.

- [ ] **Step 5: Sombrear e relocar HikariCP**

Relocar `com.zaxxer.hikari` para `net.sacredlabyrinth.phaed.simpleclans.libs.hikari` no shade plugin. Verificar o jar final na task de validação; não expor Hikari na API pública.

- [ ] **Step 6: Implementar fechamento idempotente**

`close()` fecha cada pool e encerra o executor. Futures iniciadas após fechamento falham com erro explícito; nenhuma thread fica viva após `onDisable`.

- [ ] **Step 7: Executar os testes focados**

```powershell
.\mvnw.cmd -Dtest=RemoteClanSourceConfigTest,RemoteClanDirectoryTest test
```

Expected: `BUILD SUCCESS`, inclusive all-or-nothing e revalidação por uma única origem.

- [ ] **Step 8: Commitar**

```powershell
git add -p
git commit -m "feat: move remote clan directory into simpleclans"
```

### Task 3: Implementar o SQLite de escolhas do clã ativo

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/ActiveClanSelection.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/ActiveClanSelectionStore.java`
- Modify: `pom.xml`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/ActiveClanSelectionStoreTest.java`

**Interfaces:**

```java
public final class ActiveClanSelection {
    public UUID getPlayerUuid();
    public LeagueClanRef getClanRef();
    public long getSelectedAt();
}

public final class ActiveClanSelectionStore implements AutoCloseable {
    public CompletionStage<Optional<ActiveClanSelection>> find(UUID playerUuid);
    public CompletionStage<Void> save(ActiveClanSelection selection);
    public CompletionStage<Void> delete(UUID playerUuid);
    @Override public void close();
}
```

- [ ] **Step 1: Escrever testes de schema e durabilidade**

Cobrir criação idempotente de `sc_active_clan_selection`, insert/update, restart com reconstrução, delete, snapshots, operações após fechamento e erro de escrita propagado ao chamador.

- [ ] **Step 2: Executar e confirmar a falha**

```powershell
.\mvnw.cmd -Dtest=ActiveClanSelectionStoreTest test
```

Expected: falha de compilação porque store e value object não existem.

- [ ] **Step 3: Tornar SQLite uma dependência de runtime**

Mover `sqlite-jdbc` do escopo apenas de teste para runtime sombreado do SimpleClans, reutilizando a versão já declarada. O arquivo de produção deve ser `plugins/SimpleClans/active-clans.db` e não pode passar por `StorageManager`.

- [ ] **Step 4: Implementar conexão e executor próprios**

Criar o schema exato do design. Serializar acesso à conexão com executor single-thread; usar transações e `PreparedStatement`; completar stages excepcionalmente em falha. Fornecer construtor package-private com JDBC URL/executor para teste sem expor isso na API.

- [ ] **Step 5: Executar os testes focados**

```powershell
.\mvnw.cmd -Dtest=ActiveClanSelectionStoreTest test
```

Expected: `BUILD SUCCESS`; restart mantém a escolha e close libera conexão/executor.

- [ ] **Step 6: Commitar**

```powershell
git add -p
git commit -m "feat: persist active clan selections"
```

### Task 4: Adicionar identidade composta e espelhos read-only

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/MirrorClanFactory.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/ActiveClanMirrorRegistry.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/Clan.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ClanPlayer.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/ClanManager.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/ClanMirrorIdentityTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/ClanMirrorMutationGuardTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/ActiveClanMirrorRegistryTest.java`

**Interfaces:**

Adicionar a `Clan`:

```java
public boolean isMirror();
public Optional<LeagueClanRef> getLeagueClanRef();
```

Adicionar ao `ClanManager` operações internas explícitas, sem passar por importação/storage normal:

```java
Clan getOrCreateMirror(LeagueClanRef ref);
ClanPlayer attachMirrorPlayer(UUID playerUuid, LeagueClanRef ref);
void detachMirrorPlayer(UUID playerUuid);
void clearMirrors();
```

Esses métodos ficam package-private quando possível e são usados por `ActiveClanMirrorRegistry`; a API pública continua preferindo lookup por jogador ou `LeagueClanRef`.

- [ ] **Step 1: Escrever testes de identidade que falham**

Cobrir: dois espelhos iguais por `groupId + clanId` apesar de snapshot diferente; espelhos de origens diferentes com tag igual não são iguais; espelho nunca igual a clã normal; clãs normais continuam iguais por tag; `compareTo` desempata espelhos pela identidade composta; tag ambígua em `ClanManager.getClan(tag)` retorna `null`.

- [ ] **Step 2: Escrever a matriz de mutadores proibidos**

No teste de guardas, exercitar todas as famílias públicas que alteram domínio: depósito/saque/balanço, nome/descrição/tag, fee, timestamps, FF do `Clan`, BB, roster, promote/demote, allies/rivals/wars, verify/permanent, cape/banner, home, ranks, flags, disband e change tag. Cada chamada em espelho deve lançar `UnsupportedOperationException` antes de acessar storage, economia ou Bukkit.

- [ ] **Step 3: Executar e confirmar a falha**

```powershell
.\mvnw.cmd -Dtest=ClanMirrorIdentityTest,ClanMirrorMutationGuardTest,ActiveClanMirrorRegistryTest test
```

Expected: falha porque `Clan` ainda não possui identidade espelhada nem guardas.

- [ ] **Step 4: Implementar factory e identidade imutável**

`MirrorClanFactory`, no package raiz, cria o objeto com `LeagueClanRef` e usa operações internas para atualizar apenas snapshots de tag/nome. `groupId` e `clanId` nunca mudam. Não reutilizar setters públicos para refresh.

- [ ] **Step 5: Guardar todos os mutadores de domínio**

Adicionar um helper privado `requireMutableClan()` e chamá-lo no início de cada mutador público de domínio. Estado efêmero permitido permanece em `ClanPlayer`: `setFriendlyFire`, `setChannel`, `mute` e associação interna ao espelho. Nenhum método permitido chama `StorageManager` em `EVENTS`.

- [ ] **Step 6: Implementar os índices compostos**

No modo de espelhos, manter mapa por identidade composta, mapa de `ClanPlayer` por UUID e multimap/índice de tag. Reusar a mesma instância de `Clan` para a mesma identidade. Remover o espelho quando o último jogador online for destacado. Atualizar snapshot sem mudar hash/equality.

- [ ] **Step 7: Executar os testes focados**

```powershell
.\mvnw.cmd -Dtest=ClanMirrorIdentityTest,ClanMirrorMutationGuardTest,ActiveClanMirrorRegistryTest test
```

Expected: `BUILD SUCCESS`; tags iguais não colidem e todo mutador proibido falha cedo.

- [ ] **Step 8: Commitar**

```powershell
git add -p
git commit -m "feat: add read-only mirrored clans"
```

### Task 5: Implementar o `ActiveClanService` e sua máquina de resolução

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/api/ActiveClanService.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/api/ActiveClanResult.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/api/ActiveClanStatus.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/ActiveClanSelectionPresenter.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/BukkitMainThreadExecutor.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/DefaultActiveClanService.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/DefaultActiveClanServiceTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/BukkitMainThreadExecutorTest.java`

**Public API:**

```java
public interface ActiveClanService {
    Optional<LeagueClanRef> getActiveClan(UUID playerUuid);
    CompletionStage<ActiveClanResult> ensureActiveClan(Player player);
    CompletionStage<ActiveClanResult> openSelectionMenu(Player player);
    boolean canChangeSelection(Player player);
}

public enum ActiveClanStatus {
    READY, NO_CLAN, UNAVAILABLE, DENIED, CANCELLED
}

public final class ActiveClanResult {
    public ActiveClanStatus getStatus();
    public Optional<LeagueClanRef> getClanRef();
}
```

`ActiveClanSelectionPresenter` é uma porta interna. Ela recebe jogador, geração, memberships e callbacks `select`/`cancel`; não retorna `MENU_OPENED` ao consumidor público.

- [ ] **Step 1: Escrever a matriz de resolução que falha**

Cobrir: escolha persistida válida consulta uma origem e materializa; ausência confirmada apaga seleção/espelho; erro transitório preserva ambos; zero membership é `NO_CLAN`; uma membership auto-seleciona somente em mundo permitido; múltiplas abrem menu somente em mundo permitido; fora do mundo é `DENIED`; falha SQLite na primeira escolha mantém sem ativo; falha SQLite na troca preserva ativo anterior.

- [ ] **Step 2: Cobrir concorrência e gerações**

Adicionar testes com futures controladas para: duas chamadas `ensure` retornando a mesma operação; stage pendente enquanto menu está aberto; seleção completa `READY`; close/quit completa `CANCELLED`; nova resolução/menu invalida a geração anterior; resultado remoto antigo não persiste nem materializa; clique revalida online, mundo e membership exata.

- [ ] **Step 3: Executar e confirmar a falha**

```powershell
.\mvnw.cmd -Dtest=DefaultActiveClanServiceTest,BukkitMainThreadExecutorTest test
```

Expected: falha de compilação porque API, presenter e serviço ainda não existem.

- [ ] **Step 4: Implementar o estado materializado e coalescing**

Manter mapas concorrentes para operação em andamento e geração por UUID. `getActiveClan` consulta apenas `ActiveClanMirrorRegistry`; nunca agenda I/O. Remover a operação do mapa somente quando a stage pública atingir estado terminal.

- [ ] **Step 5: Implementar restauração e descoberta**

Restauração: store → uma origem → refresh/materialização na main thread. Descoberta: todas as origens em paralelo → zero/uma/múltiplas. Apenas ausência confirmada executa `store.delete` e detach; exceções produzem `UNAVAILABLE` sem limpeza.

- [ ] **Step 6: Implementar troca transacional por ordem**

No callback de seleção: validar geração/online/mundo; revalidar origem+ID; persistir; somente depois substituir espelho na main thread. Se persistência falhar, preservar o ativo anterior. O resultado `READY` carrega exatamente o ref materializado.

- [ ] **Step 7: Garantir afinidade de thread**

Encapsular `BukkitScheduler.runTask` em `BukkitMainThreadExecutor`. Toda chamada a presenter, inventário ou mirror registry passa por ele. Diretório e store nunca usam esse executor para I/O.

- [ ] **Step 8: Executar os testes focados**

```powershell
.\mvnw.cmd -Dtest=DefaultActiveClanServiceTest,BukkitMainThreadExecutorTest,ActiveClanMirrorRegistryTest test
```

Expected: `BUILD SUCCESS` para a matriz completa, coalescing e geração.

- [ ] **Step 9: Commitar**

```powershell
git add -p
git commit -m "feat: resolve and materialize active clans"
```

### Task 6: Implementar listener, menu e `/clan-selecionar`

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/ActiveClanPlayerListener.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/CloseAwareFrame.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/ActiveClanSelectionFrame.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/activeclan/ActiveClanSelectionFramePresenter.java`
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/general/ActiveClanSelectionCommand.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/ui/InventoryController.java`
- Modify: `src/main/resources/messages.properties`
- Modify: `src/main/resources/messages_pt_BR.properties`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/listeners/ActiveClanPlayerListenerTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/ui/frames/ActiveClanSelectionFrameTest.java`
- Modify: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/ui/InventoryControllerTest.java`

- [ ] **Step 1: Escrever testes de lifecycle e menu**

Cobrir login chamando `ensureActiveClan`; quit invalidando antes de detach; close sem escolha cancelando a geração; clique marcando a escolha antes do close; clique de menu antigo ignorado; troca de mundo antes do clique impedindo persistência; comando fora do mundo respondendo `DENIED`.

- [ ] **Step 2: Executar e confirmar a falha**

```powershell
.\mvnw.cmd -Dtest=ActiveClanPlayerListenerTest,ActiveClanSelectionFrameTest,InventoryControllerTest test
```

Expected: falha de compilação porque listener, frame e comando não existem.

- [ ] **Step 3: Implementar close awareness sem afetar frames existentes**

Adicionar interface opcional `CloseAwareFrame#onClose()`. `InventoryController.onClose` remove o frame e chama o callback somente quando implementado. `ActiveClanSelectionFrame` mantém flag `selectionSubmitted` para não cancelar depois de um clique válido.

- [ ] **Step 4: Implementar menu estável e geração opaca**

Exibir nome canônico do grupo, tag e nome snapshot do clã. O frame não consulta banco e não decide validade; apenas envia o `LeagueClanRef` e a geração ao presenter/service. Fechar, sair ou substituir menu completa a operação pendente com `CANCELLED`.

- [ ] **Step 5: Implementar comando fixo**

Usar `@CommandAlias("clan-selecionar")`, sem alias configurável nem subcomando de `/clan`. Checar `canChangeSelection`, chamar `openSelectionMenu` e traduzir os cinco resultados públicos em mensagens. Não expor `MENU_OPENED`.

- [ ] **Step 6: Implementar login e quit**

No join, iniciar a resolução sem bloquear a thread principal. No quit, invalidar primeiro a geração/operação, depois remover o `ClanPlayer` do espelho; preservar SQLite.

- [ ] **Step 7: Executar os testes focados**

```powershell
.\mvnw.cmd -Dtest=ActiveClanPlayerListenerTest,ActiveClanSelectionFrameTest,InventoryControllerTest,DefaultActiveClanServiceTest test
```

Expected: `BUILD SUCCESS`; menu obsoleto não persiste e quit produz `CANCELLED`.

- [ ] **Step 8: Commitar**

```powershell
git add -p
git commit -m "feat: add active clan selection flow"
```

### Task 7: Montar o runtime `events` com allowlists estritas

**Repository:** SimpleClans

**Files:**
- Create: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/EventsChatListener.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/SCCommandManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/commands/clan/ChatCommand.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/managers/ChatManager.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/SCPlayerListener.java`
- Modify: `src/main/java/net/sacredlabyrinth/phaed/simpleclans/listeners/FriendlyFire.java`
- Modify: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/commands/LeagueCommandRegistrationPolicyTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/runtime/EventsRuntimeBootstrapTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/managers/EventsChatManagerTest.java`
- Create: `src/test/java/net/sacredlabyrinth/phaed/simpleclans/listeners/EventsChatListenerTest.java`

- [ ] **Step 1: Escrever testes das allowlists**

Comandos permitidos em `EVENTS`: `ActiveClanSelectionCommand`, `ChatCommand`, `LeagueCommands`, `LeaguePeriodAdminCommands`. Rejeitar `GeneralCommands`, staff normal, gestão, `LeaguePointsAdminCommands` e qualquer classe fora da lista explícita. Listeners permitidos: active clan join/quit, events chat, `FriendlyFire`, `InventoryController` e listeners públicos da liga.

- [ ] **Step 2: Escrever teste de bootstrap sem storage**

Fazer o teste verificar a composição/plan de componentes, não subir um servidor real: em `EVENTS`, nenhum `StorageManager`, `ClanBankService`, Request/Protection manager, task normal, proxy clan sync ou Discord handler pode ser criado; falha do active clan não chama `startFullClanRuntime`.

- [ ] **Step 3: Executar e confirmar a falha**

```powershell
.\mvnw.cmd -Dtest=LeagueCommandRegistrationPolicyTest,EventsRuntimeBootstrapTest,EventsChatManagerTest,EventsChatListenerTest test
```

Expected: falha porque as políticas ainda distinguem apenas league-only/full.

- [ ] **Step 4: Implementar `startEventsRuntime` isolado**

Inicializar settings/sync/idioma, `LeagueModule` core, diretório, store, mirror `ClanManager`, active service, permissões Bukkit, chat local, menus e Redis da liga. Registrar `ActiveClanService` no `ServicesManager`. Se um subsistema falhar, mantê-lo indisponível com log acionável; nunca cair para `FULL`.

- [ ] **Step 5: Tornar comandos e contextos runtime-aware**

Substituir condicionais baseadas somente em `isLeagueOnly` por `ClanRuntime`. Registrar dependências/contextos/completions apenas quando necessários pela allowlist. Garantir que a resolução de `ClanPlayer` no events usa o estado materializado e não chama `StorageManager`.

- [ ] **Step 6: Remover a dependência obrigatória de storage do chat**

Trocar `ChatCommand` para depender de `SimpleClans` e chamar um método `persistClanPlayerStateIfSupported(ClanPlayer)`: em `FULL`, delega a `StorageManager.updateClanPlayer`; em `EVENTS`, é no-op documentado porque channel/mute são efêmeros. Nenhum outro mutador recebe no-op.

- [ ] **Step 7: Restringir handlers e listener de chat**

Fazer `ChatManager` receber o runtime/política de handlers e, em `EVENTS`, instanciar somente `SpigotChatHandler`. Extrair para `EventsChatListener` apenas o atalho `@` e o channel routing de `SCPlayerListener`; não registrar tag display, quit/storage, requests, presença proxy ou lógica normal.

- [ ] **Step 8: Confirmar friendly fire composto**

Manter FF efêmero por `ClanPlayer`. O check de mesmo clã usa `Clan.equals`; mirrors não têm allies. Adicionar caso com tags iguais em grupos distintos para provar que dano não é cancelado como mesmo clã.

- [ ] **Step 9: Fechar lifecycle no `onDisable`**

Invalidar operações, limpar mirrors, desregistrar serviço, fechar store, diretório, pools/executores e módulo de liga na ordem inversa do bootstrap. Suportar bootstrap parcial sem NPE.

- [ ] **Step 10: Executar os testes focados**

```powershell
.\mvnw.cmd -Dtest=LeagueCommandRegistrationPolicyTest,EventsRuntimeBootstrapTest,EventsChatManagerTest,EventsChatListenerTest,DefaultActiveClanServiceTest,ClanMirrorIdentityTest test
```

Expected: `BUILD SUCCESS`; nenhuma dependência normal é necessária em `EVENTS`.

- [ ] **Step 11: Commitar**

```powershell
git add -p
git commit -m "feat: bootstrap isolated events runtime"
```

---

## Milestone 3 — TitansBattle como consumidor

### Task 8: Substituir infraestrutura remota por `ActiveClanGroup`

**Repository:** TitansBattle

**Files:**
- Create: `src/main/java/me/roinujnosde/titansbattle/types/ActiveClanGroup.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/managers/ActiveClanGroupManager.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/ActiveClanJoinService.java`
- Create: `src/main/java/me/roinujnosde/titansbattle/league/LeagueRuntime.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/TitansBattle.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/managers/ConfigManager.java`
- Modify: `src/main/resources/config.yml`
- Modify: `pom.xml`
- Delete: `src/main/java/me/roinujnosde/titansbattle/types/RemoteClanGroup.java`
- Delete: `src/main/java/me/roinujnosde/titansbattle/managers/RemoteClanGroupManager.java`
- Delete: `src/main/java/me/roinujnosde/titansbattle/league/RemoteLeagueRuntime.java`
- Delete: `src/main/java/me/roinujnosde/titansbattle/league/RemoteClanDirectory.java`
- Delete: `src/main/java/me/roinujnosde/titansbattle/league/RemoteClanDirectoryException.java`
- Delete: `src/main/java/me/roinujnosde/titansbattle/league/RemoteClanSourceConfig.java`
- Delete: `src/main/java/me/roinujnosde/titansbattle/league/ClanSelectionService.java`
- Delete: `src/main/java/me/roinujnosde/titansbattle/league/menu/ClanSelectionHolder.java`
- Delete: `src/main/java/me/roinujnosde/titansbattle/listeners/ClanSelectionMenuListener.java`
- Replace test: `src/test/java/me/roinujnosde/titansbattle/types/RemoteClanGroupTest.java` → `ActiveClanGroupTest.java`
- Replace test: `src/test/java/me/roinujnosde/titansbattle/league/ClanSelectionServiceTest.java` → `ActiveClanJoinServiceTest.java`
- Delete: `src/test/java/me/roinujnosde/titansbattle/league/RemoteClanDirectoryTest.java`
- Delete: `src/test/java/me/roinujnosde/titansbattle/league/RemoteClanSourceConfigTest.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/league/RemoteLeagueBootstrapTest.java`

**Interfaces:**

```java
public final class ActiveClanGroup extends Group {
    public LeagueClanRef getClanRef();
    public String getGroupDisplayName();
    @Override public String getId(); // groupId + ":" + clanId
}

public final class ActiveClanJoinService {
    public CompletionStage<ActiveClanJoinResult> resolve(Player player);
}
```

`ActiveClanJoinResult` mantém o `ActiveClanStatus` recebido e, somente em `READY`, um `ActiveClanGroup` resolvido com o mesmo ref.

- [ ] **Step 1: Escrever testes para o novo consumidor**

Cobrir ID composto, tags iguais sem colisão, membership apenas dos participantes atribuídos, `disband` proibido e mapeamento de cada status do `ActiveClanService`. Garantir que o join service nunca abre menu, consulta SQL ou faz polling.

- [ ] **Step 2: Executar e confirmar a falha**

```powershell
mvn.cmd -Dtest=ActiveClanGroupTest,ActiveClanJoinServiceTest,RemoteLeagueBootstrapTest test
```

Expected: falha porque os tipos novos ainda não existem.

- [ ] **Step 3: Implementar grupo e manager sem diretório**

`ActiveClanGroupManager` recebe `LeagueGroupRegistry` somente para snapshot do nome canônico do grupo. `resolveGroup(ref, uuid)` mantém o ref original e associa o participante; `releaseMembership` remove o UUID. Não consultar banco nem SimpleClans `ClanManager`.

- [ ] **Step 4: Implementar bootstrap por serviços**

Obter `ActiveClanService`, `LeagueGroupRegistry` e `LeaguePointsService` do Bukkit `ServicesManager`. Criar `LeagueRuntime` apenas com active join/group manager e outbox worker/storage. Se o serviço ativo não existir, bloquear novas entradas de grupo com log explícito; não voltar silenciosamente para seleção local.

- [ ] **Step 5: Remover infraestrutura proprietária**

Excluir menu/listener/diretório/config remotos. Remover `ConfigManager.getClanSources`, bloco `clan-sources` de `config.yml`, dependência HikariCP e relocation Hikari do `pom.xml` se não houver outro import. Preservar SQLite/outbox e `LeaguePointsClient`.

- [ ] **Step 6: Executar os testes focados**

```powershell
mvn.cmd -Dtest=ActiveClanGroupTest,ActiveClanJoinServiceTest,RemoteLeagueBootstrapTest test
```

Expected: `BUILD SUCCESS`; bootstrap não possui fonte/pool/menu remoto.

- [ ] **Step 7: Commitar somente os hunks desta task**

```powershell
git add -p
git commit -m "refactor: consume active clans from simpleclans"
```

### Task 9: Fixar o clã ativo no fluxo de entrada, lock e outbox

**Repository:** TitansBattle

**Files:**
- Modify: `src/main/java/me/roinujnosde/titansbattle/commands/TBCommands.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/BaseGame.java`
- Modify: `src/main/java/me/roinujnosde/titansbattle/league/LeaguePointsAccumulator.java`
- Modify: `src/main/resources/language-en.yml`
- Modify: `src/main/resources/language-pt_BR.yml`
- Modify: other `src/main/resources/language-*.yml` only if the language loader does not fall back to English
- Modify: `src/test/java/me/roinujnosde/titansbattle/commands/TBCommandsMessageTest.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/listeners/JoinGameListenerTest.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/events/PlayerJoinGameEventTest.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/LeaguePointsAccumulatorTest.java`
- Modify: `src/test/java/me/roinujnosde/titansbattle/managers/ClanLockManagerTest.java`

- [ ] **Step 1: Escrever testes do pipeline único de entrada**

Cobrir que elegibilidade vinda do cache e do lookup assíncrono chama o mesmo método `continueEligibleJoin`; ambos aguardam `ActiveClanJoinService.resolve`. `READY` revalida jogador online e o mesmo game atual antes de chamar `BaseGame.onJoin(warrior, activeGroup)`. Os quatro resultados negativos têm mensagens distintas e não entram.

- [ ] **Step 2: Escrever testes de identidade fixada**

Depois do join, mudar o ativo no SimpleClans não pode alterar `BaseGame.getAssignedGroup(warrior)`. Lock, `recordParticipation`, accumulator e outbox devem receber o `LeagueClanRef` armazenado em `ActiveClanGroup`, não consultar o ativo novamente.

- [ ] **Step 3: Executar e confirmar a falha**

```powershell
mvn.cmd -Dtest=TBCommandsMessageTest,JoinGameListenerTest,PlayerJoinGameEventTest,LeaguePointsAccumulatorTest,ClanLockManagerTest test
```

Expected: pelo menos os casos de elegibilidade em cache e tipos `RemoteClanGroup` falham.

- [ ] **Step 4: Unificar os dois caminhos de elegibilidade**

Remover o bypass atual em que eligibility cacheada chama `game.onJoin(warrior)` diretamente. Tanto cache quanto resultado remoto devem passar por `continueEligibleJoin(player, requestedGame)` e pelo active clan service.

- [ ] **Step 5: Adaptar `BaseGame` e accumulator**

Substituir todos os `instanceof RemoteClanGroup` por `ActiveClanGroup`, incluindo `canJoin`, `onJoin`, acúmulo de pontos e release. Registrar participação somente depois de `canJoin` e antes de finalizar o join, com rollback existente em falha.

- [ ] **Step 6: Mapear resultados e mensagens**

`NO_CLAN`, `DENIED`, `UNAVAILABLE` e `CANCELLED` têm chaves separadas. Remover title/menu/membership-changed do TitansBattle; seleção pertence ao SimpleClans. A stage pode ficar pendente enquanto o menu do SimpleClans está aberto, sem mensagem terminal prematura.

- [ ] **Step 7: Executar os testes focados**

```powershell
mvn.cmd -Dtest=ActiveClanJoinServiceTest,TBCommandsMessageTest,JoinGameListenerTest,PlayerJoinGameEventTest,LeaguePointsAccumulatorTest,ClanLockManagerTest,LeagueOutboxStorageTest test
```

Expected: `BUILD SUCCESS`; lock e outbox usam o ref fixado no join.

- [ ] **Step 8: Commitar**

```powershell
git add -p
git commit -m "feat: gate battle joins on active clan"
```

---

## Milestone 4 — Gate no aEventos

### Task 10: Aguardar `ensureActiveClan` antes de entrar em Guerra

**Repository:** aEventos

**Files:**
- Create: `src/main/java/com/ars3ne/eventos/hooks/clans/ClanReadiness.java`
- Modify: `src/main/java/com/ars3ne/eventos/hooks/clans/ClanHook.java`
- Modify: `src/main/java/com/ars3ne/eventos/hooks/clans/ClanHooks.java`
- Modify: `src/main/java/com/ars3ne/eventos/hooks/clans/ClanEventSession.java`
- Modify: `src/main/java/com/ars3ne/eventos/eventos/Guerra.java`
- Modify: `src/main/resources/eventos/gladiador.yml`
- Modify: `pom.xml`
- Create: `src/test/java/com/ars3ne/eventos/hooks/clans/ClanEventSessionActiveClanTest.java`
- Create: `src/test/java/com/ars3ne/eventos/eventos/GuerraActiveClanGateSourceTest.java`

**Interfaces:**

```java
public enum ClanReadiness {
    READY, NO_CLAN, UNAVAILABLE, DENIED, CANCELLED
}

public interface ClanHook {
    CompletionStage<ClanReadiness> ensureReady(Player player);
    Optional<ClanMember> findMember(Player player);
    // friendly-fire methods existentes
}
```

O default de hooks síncronos retorna `READY` quando `findMember` existe e `NO_CLAN` caso contrário. `SimpleClansHook` chama `getActiveClanService().ensureActiveClan(player)` e mapeia os cinco statuses sem polling.

- [ ] **Step 1: Escrever testes do contrato assíncrono**

Usar os testes `main` já adotados no repositório, sem adicionar framework. Cobrir hook síncrono, stage pendente, mapeamento dos cinco estados e que `findMember` só é consultado depois de `READY`.

- [ ] **Step 2: Escrever teste de contrato do `Guerra.join`**

O source-contract test deve exigir: set de UUIDs pendentes; `ensureReady` antes de `hasClan`/`track`; retorno à thread Bukkit; revalidação de online, evento aberto e jogador ainda não presente; remoção do pending em sucesso, falha e exceção.

- [ ] **Step 3: Executar e confirmar a falha**

```powershell
mvn.cmd -q -DskipTests test-compile
mvn.cmd -q -DincludeScope=test dependency:build-classpath -Dmdep.outputFile=target/test-classpath.txt
$cp = "target\test-classes;target\classes;" + (Get-Content -Raw target/test-classpath.txt)
java -cp $cp com.ars3ne.eventos.hooks.clans.ClanEventSessionActiveClanTest
java -cp $cp com.ars3ne.eventos.eventos.GuerraActiveClanGateSourceTest
```

Expected: compilação/testes falham porque o contrato assíncrono não existe.

- [ ] **Step 4: Atualizar a dependência do SimpleClans**

Usar `2.19.3-SNAPSHOT` instalado localmente. Manter source/target Java 21, mas executar Maven com JDK 25 para ler o bytecode da dependência Java 25. Não adicionar Hikari ou acesso a banco.

- [ ] **Step 5: Implementar o gate no hook e sessão**

`ClanEventSession.ensureReady(player)` delega ao hook. `SimpleClansHook` obtém o serviço do plugin e retorna `UNAVAILABLE` se o runtime não o expuser. Após `READY`, `findMember` continua síncrono e produz o `Clan` espelhado como ID composto da sessão.

- [ ] **Step 6: Separar início e conclusão de `Guerra.join`**

`join` faz o gate; `completeJoin(Player)` contém os checks de clan/limite, track, teleporte, efeitos e evento Bukkit atuais. Usar `pending_clan_joins` para coalescer cliques/comando/autojoin/Bungee repetidos. No callback, voltar à main thread e revalidar estado antes de `completeJoin`.

- [ ] **Step 7: Tratar resultados sem entrada parcial**

`NO_CLAN` usa `Messages.No guild`; adicionar mensagens específicas para `UNAVAILABLE` e `DENIED`. `CANCELLED`, offline ou evento fechado encerram silenciosamente. Exceção é logada e tratada como indisponibilidade. Nenhum inventário, teleporte, track ou FF ocorre antes de `READY`.

- [ ] **Step 8: Executar os testes focados**

```powershell
mvn.cmd -q -DskipTests test-compile
mvn.cmd -q -DincludeScope=test dependency:build-classpath -Dmdep.outputFile=target/test-classpath.txt
$cp = "target\test-classes;target\classes;" + (Get-Content -Raw target/test-classpath.txt)
java -cp $cp com.ars3ne.eventos.hooks.clans.ClanEventSessionActiveClanTest
java -cp $cp com.ars3ne.eventos.eventos.GuerraActiveClanGateSourceTest
```

Expected: ambos encerram com exit code 0.

- [ ] **Step 9: Commitar**

```powershell
git add -p
git commit -m "feat: await active clan before guild events"
```

---

## Milestone 5 — Documentação e validação integrada

### Task 11: Documentar o corte de configuração e validar os três projetos

**Repositories:** SimpleClans, TitansBattle e aEventos

**Files:**
- Create: `wiki/how-to-setup/runtime-and-sync.md`
- Modify: `wiki/SUMMARY.md`
- Verify only: todos os arquivos alterados nas Tasks 1–10

- [ ] **Step 1: Documentar a migração manual obrigatória**

Explicar os três runtimes, a matriz válida, o bloco completo de `sync.yml`, a remoção de `mysql.*` de `config.yml`, ausência deliberada de fallback e ordem operacional: mover config → atualizar SimpleClans → atualizar TitansBattle/aEventos → iniciar com Java 25.

- [ ] **Step 2: Confirmar JDK 25 e instalar o SimpleClans localmente**

```powershell
java -version
.\mvnw.cmd clean install
```

Workdir: SimpleClans.

Expected: `java version "25..."` e `BUILD SUCCESS`; testes completos verdes e `2.19.3-SNAPSHOT` instalado localmente.

- [ ] **Step 3: Inspecionar o jar do SimpleClans**

```powershell
jar tf target\SimpleClans.jar | Select-String "libs/hikari|activeclan/api/ActiveClanService|org/sqlite"
jar tf target\SimpleClans.jar | Select-String "com/zaxxer/hikari"
```

Expected: API, SQLite e Hikari relocada presentes; a segunda busca não retorna `com/zaxxer/hikari` não relocada.

- [ ] **Step 4: Testar e empacotar TitansBattle com JDK 25**

```powershell
mvn.cmd clean test
mvn.cmd package
```

Workdir: TitansBattle.

Expected: `BUILD SUCCESS` nos dois comandos.

- [ ] **Step 5: Provar que o TitansBattle não contém infraestrutura remota**

```powershell
rg -n "RemoteClanDirectory|RemoteClanSourceConfig|ClanSelectionService|ClanSelectionHolder|ClanSelectionMenuListener|RemoteClanGroup|clan-sources|com\.zaxxer\.hikari" pom.xml src/main/java src/test/java src/main/resources
```

Expected: nenhum resultado. Ocorrência somente em changelog/documentação histórica deve ser revisada, não ignorada automaticamente.

- [ ] **Step 6: Compilar testes e empacotar aEventos com JDK 25**

```powershell
mvn.cmd -q -DskipTests test-compile
mvn.cmd -q -DincludeScope=test dependency:build-classpath -Dmdep.outputFile=target/test-classpath.txt
$cp = "target\test-classes;target\classes;" + (Get-Content -Raw target/test-classpath.txt)
java -cp $cp com.ars3ne.eventos.hooks.clans.ClanEventSessionActiveClanTest
java -cp $cp com.ars3ne.eventos.eventos.GuerraActiveClanGateSourceTest
mvn.cmd -q package
```

Workdir: aEventos.

Expected: testes focados exit 0 e package exit 0. Se dependências locais do repositório impedirem o build, registrar o artefato ausente exato; não mascarar como sucesso.

- [ ] **Step 7: Executar verificação estática de proibições no SimpleClans**

```powershell
rg -n "MYSQL_(ENABLE|HOST|PORT|DATABASE|USERNAME|PASSWORD|TABLE_PREFIX)" src/main/java src/test/java
rg -n "mysql:" src/main/resources/config.yml
rg -n "new StorageManager|startFullClanRuntime" src/main/java/net/sacredlabyrinth/phaed/simpleclans/SimpleClans.java
```

Expected: os dois primeiros comandos sem resultado; o terceiro mostra apenas o branch `FULL`, nunca o branch `EVENTS`.

- [ ] **Step 8: Smoke test manual com duas origens e mesma tag**

Em servidor de teste Java 25, configurar `survival` e `oneblock` com a mesma tag e IDs diferentes. Validar, nesta ordem:

1. restauração da escolha persistida consultando apenas a origem selecionada;
2. descoberta bloqueada se uma das fontes falhar;
3. `/clan-selecionar` apenas nos mundos permitidos;
4. close/quit/menu antigo sem persistência;
5. `/g` isolado por identidade composta;
6. friendly fire permitindo dano entre tags iguais de origens distintas e bloqueando membros do mesmo ref;
7. Guerra aguardando seleção e só entrando após `READY`;
8. TitansBattle mantendo o grupo original após troca do ativo;
9. lock e outbox usando o mesmo `LeagueClanRef` fixado;
10. nenhuma escrita em `sc_clans`, `sc_players`, economia, homes, ranks ou relações no servidor events.

- [ ] **Step 9: Verificar shutdown e restart**

Com operação/menu pendente, desligar o servidor e confirmar ausência de thread/pool pendente no log. Reiniciar, confirmar reconstrução por `active-clans.db` e testar restauração enquanto uma origem não selecionada está offline.

- [ ] **Step 10: Revisar diffs e commits finais**

Em cada repositório:

```powershell
git status --short
git diff --check
git log -5 --oneline
```

Expected: sem erro de whitespace; alterações preexistentes continuam preservadas e fora dos commits desta implementação.

- [ ] **Step 11: Commitar a documentação no SimpleClans**

```powershell
git add wiki/how-to-setup/runtime-and-sync.md wiki/SUMMARY.md
git commit -m "docs: explain runtime and sync configuration"
```

---

## Completion Criteria

- [ ] O SimpleClans inteiro compila, testa e executa em Java 25.
- [ ] `sync.yml` é a única fonte de `instance.runtime`, MySQL principal, fontes remotas e mundos de seleção.
- [ ] `EVENTS` inicia sem `StorageManager` e somente com comandos/listeners da allowlist.
- [ ] `ActiveClanService` coalesce chamadas, preserva escolha em falhas transitórias e invalida resultados obsoletos.
- [ ] Espelhos possuem identidade composta, tag ambígua não resolve arbitrariamente e mutadores proibidos lançam.
- [ ] Menu, comando, login e quit respeitam mundo, geração e lifecycle.
- [ ] TitansBattle não contém pool, SQL, config ou menu remoto de clãs.
- [ ] TitansBattle fixa um único `LeagueClanRef` para grupo, lock, participação, accumulator e outbox.
- [ ] aEventos aguarda `READY` antes de qualquer `ClanEventSession.track` em Guerra.
- [ ] Suites/pacotes dos três projetos e o smoke manual em Java 25 foram concluídos com evidência registrada.
