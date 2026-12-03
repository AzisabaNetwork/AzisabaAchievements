# AzisabaAchievements

## Stats and unlocks

Progress is tracked by **stats**. A stat is a network-wide value per player, registered in advance with a type.
Each achievement can refer to one stat and a threshold; many achievements can share the same stat.
Unlocks are permanent and stored separately from stat values.

| Type      | Meaning                     | Achievement is met when      |
|-----------|-----------------------------|------------------------------|
| `COUNTER` | Additive count              | value >= threshold           |
| `MAX`     | Best record (higher wins)   | value >= threshold           |
| `MIN`     | Best record (lower wins, e.g. time) | a record exists and value <= threshold |
| `FLAG`    | On/off                      | value is set (threshold is ignored) |

Operations: `add` (COUNTER only), `record` (MAX/MIN keep the better value, FLAG turns on), `set` (overwrites
unconditionally), `reset` (removes the record).

An achievement without a stat is only unlocked directly (command or `AchievementManager#unlockAchievement`).
When a stat or an achievement threshold changes, players who now meet the condition are unlocked at their next sync.

### Commands

Velocity:

```text
/vachievements stat create <key> <COUNTER|MAX|MIN|FLAG>
/vachievements stat delete <key>          # refused while an achievement refers to the stat
/vachievements stat list
/vachievements stat info <key>
/vachievements achievement <key> set stat none|<stat> [threshold]
/vachievements player <player> info|unlock <achievement>|revoke <achievement>
```

Spigot:

```text
/achievements create <key> <point> [<stat> [threshold]]
/achievements stat <add|record|set|reset> <player> <stat> [value]
/achievements unlock <player> <achievement>
```

### Custom stat providers

By default, a built-in provider stores stat values in the `player_stats` table (through the proxy). It is
registered with `ServicePriority.Lowest`. To manage stat values elsewhere, register your own `StatProvider`:

```java
Bukkit.getServicesManager().register(
        StatProvider.class, impl, plugin, ServicePriority.Normal);
```

`getStats(uuid)` returns values keyed by stat key (for example `azisaba:kills`), and must omit stats that have no
record. Unlock evaluation always happens in this plugin. Providers may override `updateStat(uuid, stat, operation,
value)` to accept writes from `AchievementManager#updateStat` and the commands above.

After values change, fire `ProgressUpdatedEvent` so unlocks and the GUI refresh without a rejoin:

```java
new ProgressUpdatedEvent(player.getUniqueId()).callEvent();
```

### Upgrading from 1.x

2.0.0 changes the network protocol and the database schema. Update Velocity and every Spigot server together.
On first start, the proxy migrates existing data: each achievement with a count gets a `COUNTER` stat with the same
key and a threshold equal to the old count, `player_achievements` is copied into `player_stats` / `player_unlocks`,
and the old table and column are dropped. `ProgressProvider` was replaced by `StatProvider`.

## Achievement rewards

Achievement rewards are stored in MariaDB and executed by the Spigot server where the player is online.
Set a logical server id on every Spigot server:

```yaml
rewards:
  server-id: server-a
```

Configure rewards from Velocity:

```text
/vachievements achievement <key> reward add @origin <command...>
/vachievements achievement <key> reward add server-a,server-b <command...>
/vachievements achievement <key> reward list
/vachievements reward delivery list <player>
/vachievements reward delivery requeue <delivery-id>
```

Commands run as the console and support `{player}`, `{uuid}`, `{achievement}`, and `{server}`.
Reward delivery is at-most-once: a delivery is claimed in the database before its command runs. Update Velocity
and every Spigot server together when the network protocol id changes.

## License

`api` and `common` directories are licensed under MIT License.

Everything else, like `spigot` and `velocity` directories, are licensed under GNU General Public License v3.0.
