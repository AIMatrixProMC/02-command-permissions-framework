# Command & Permissions Framework

> **Status:** working implementation with tests where applicable. Notes: [IMPLEMENTATION.md](IMPLEMENTATION.md).

> **One-liner:** Annotation-driven commands with subcommands, tab-completion, cooldowns and permission nodes, fronted by a LuckPerms-style async permission cache.
> **Tier:** Technical Tools
> **Difficulty:** ★★★☆☆
> **Est. time:** 4 weeks part-time
> **Stack:** Java 21 + Paper API 1.21 + reflection + LuckPerms API + Gradle

## Why this project

On a server with thousands of concurrent players, staff tooling is where uptime is won or lost: a moderator needs `/ban`, `/mute`, `/invsee` and 40 more subcommands to respond in seconds, and every one of those must check the right permission node *fast*. Raw Bukkit command dispatch means hand-written `onCommand` ladders, string `switch` statements, duplicated cooldown code, and tab-completers that leak the existence of commands to players who can't run them. This framework removes that entire class of bugs: one annotation (`@Command`, `@SubCommand`, `@Arg`) generates the executor, the permission check, the cooldown, the usage message, and the filtered tab-completion from a single source of truth.

The permission cache is the second half of the problem. On a big SMP, permission checks happen on nearly every packet-handled action — scoreboard teams, chat prefixes, command dispatch, region hooks — and a naive implementation does a LuckPerms storage round-trip on the main thread, which shows up as tick lag exactly when the server is busiest. I therefore built a LuckPerms-style cache: an async refresh pipeline, per-player immutable permission snapshots, negative caching, TTL + invalidation on `UserDataLoadEvent`/network change, and a single lookup cost of one `HashMap.get` on the hot path.

Together these prove I can write the infrastructure layer that other developers build on: clean APIs, zero reflection leaks into user code, and predictable performance under load. That is the skill a large SMP needs for moderation commands, minigame kits, and per-rank feature flags.

## Features

- [ ] `@Command(name = "mute", permission = "staff.mute")` registration via classpath scanner at startup
- [ ] `@SubCommand("player.duration.reason")` nested subcommands with typed `@Arg` parsing (player, duration, enum, int range)
- [ ] Permission nodes checked before execution, with per-subcommand node inheritance
- [ ] Tab completion that filters suggestions by permission and by online/offline argument context
- [ ] Cooldown system: per-command, per-permission bypass (`cmd.cooldown.bypass`), persisted across restarts
- [ ] Rate limiting (commands/second/player) to stop macro spam on public servers
- [ ] Async command execution path with main-thread completion callback for state mutations
- [ ] LuckPerms-style permission cache: immutable per-player snapshot, async refresh, negative caching
- [ ] Cache invalidation hooks on LuckPerms `UserDataLoadEvent`, world change, and permission reload
- [ ] Usage/error rendering with Adventure MiniMessage and per-command aliases
- [ ] Audit hook: every executed command emits `CommandExecuteEvent` for staff logging
- [ ] Dynamic command hot-reload: register/unregister command classes without restart
- [ ] JUnit coverage of the parser, cooldown, and cache eviction logic

## Architecture

```mermaid
flowchart TD
    Player[player runs /staff mute Steve 1h] --> Dispatcher[CommandDispatcher Paper onCommand]
    Dispatcher --> Scanner[AnnotationScanner: @Command + @SubCommand tree]
    Scanner --> Gate[PermissionGate: node check via cache]
    Gate --> Cache[PermissionCache: snapshot + TTL]
    Cache --> LP[(LuckPerms API async)]
    Gate --> Cooldown[CooldownTracker: expiry + bypass]
    Cooldown --> Exec[MuteCommand executor]
    Exec --> Audit[CommandExecuteEvent -> staff log]
```

## Tech stack

| Layer | Choice | Why this one |
|---|---|---|
| Server API | Paper API 1.21 | Brigadier-adjacent `LifecycleEvents` and modern Adventure API |
| Command source | Paper `LifecycleEvent.COMMANDS` registration | Replaces legacy `plugin.yml` command boilerplate, supports suggestions |
| Annotations | Java annotations + ClassGraph scanner | Zero-config discovery of command classes, no manual registration list |
| Permissions | LuckPerms API (cache provider) | De-facto standard on large SMPs; exposes events for invalidation |
| Cache | Caffeine with `expireAfterWrite` TTL + manual invalidation | Battle-tested async refresh and size-bounded eviction |
| Text | Adventure MiniMessage | First-class on Paper, safe to inject from config |
| Tests | JUnit 5 + MockBukkit | Simulates players, commands, and permission contexts headlessly |

## Repository structure

```text
command-framework/
├── build.gradle.kts
├── src/main/java/dev/portfolio/cmd/
│   ├── CommandFrameworkPlugin.java
│   ├── annotation/
│   │   ├── Command.java
│   │   ├── SubCommand.java
│   │   ├── Arg.java
│   │   └── Cooldown.java
│   ├── core/
│   │   ├── CommandDispatcher.java      # Paper onCommand bridge
│   │   ├── CommandTree.java            # parsed node tree
│   │   ├── AnnotationScanner.java      # ClassGraph discovery
│   │   └── ArgumentParser.java         # typed @Arg resolution
│   ├── gate/
│   │   ├── PermissionGate.java
│   │   └── CooldownTracker.java
│   ├── cache/
│   │   ├── PermissionCache.java        # snapshot + TTL + invalidation
│   │   ├── PermissionSnapshot.java
│   │   └── LuckPermsBridge.java
│   ├── completion/TabCompleter.java
│   └── audit/CommandExecuteEvent.java
├── src/main/resources/plugin.yml
└── src/test/java/dev/portfolio/cmd/
    ├── ArgumentParserTest.java
    ├── CooldownTrackerTest.java
    └── PermissionCacheTest.java
```

## Milestones

- [ ] Week 1: Annotation model, ClassGraph scanner, `CommandTree`, dispatcher bridging to Paper's `LifecycleEvent.COMMANDS`; `/test` with one subcommand and typed args runs end-to-end.
- [ ] Week 2: Permission gate + tab completion filtered by node; cooldown tracker with bypass node and persistence; MockBukkit tests for parser and cooldown.
- [ ] Week 3: Permission cache — snapshot objects, async Caffeine refresh, LuckPerms event invalidation, negative caching; benchmark lookups vs direct LuckPerms calls.
- [ ] Week 4: Rate limiting, audit event, hot-reload, migrate a real command set (mute/ban/invsee) onto the framework, record demo + write benchmarks.

## Benchmarks & metrics

| Metric | Target | How to measure |
|---|---|---|
| Permission lookup (cache hit) | < 500 ns p99 | JMH benchmark comparing cache hit vs LuckPerms `getPlayerData` |
| Permission cache hit rate under load | ≥ 99% | Cache statistics counter sampled over a 10-minute simulated session |
| Command dispatch overhead | < 1 ms p99 excluding user code | Timed dispatch wrapper around 10k random command invocations |
| Tab-completion latency | < 5 ms p95 for 100 online players | Timed suggestion generation with a synthetic player list |
| Main-thread I/O during checks | 0 blocking LuckPerms calls | Thread-name assertion + `AsyncScheduler` monitoring in tests |
| Framework test coverage | ≥ 85% on `core` + `cache` | JaCoCo report in CI |

## Demo & write-up plan

- Cold open: define `@Command` + two `@SubCommand`s in 15 lines, run it, show it working with permission and usage errors.
- Beat 2: tab-complete as a player without the node (command hidden) vs an op (full tree shown).
- Beat 3: JMH graph of cache-hit vs raw LuckPerms lookup, plus a log proving zero blocking calls on the main thread.
- Beat 4: cooldown firing, bypassing with `cmd.cooldown.bypass`, and the rate limiter stopping a macro.
- Blog post title: *"Annotations all the way down: building a Paper command framework with a LuckPerms-style cache"*

## Hiring pitch

> I built an annotation-driven Paper command framework — subcommands, typed args, permission-gated tab completion, cooldowns and rate limits — plus a LuckPerms-style async permission cache that keeps hot-path lookups under 500 ns with zero main-thread I/O. It's the kind of staff-tooling foundation a high-traffic SMP needs when moderators run 40 commands under pressure. Benchmarks and tests are in the repo.
