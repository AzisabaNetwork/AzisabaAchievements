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
/vachievements stat period <key> set <start|-> <end|->
/vachievements stat period <key> clear
/vachievements achievement <key> set stat none|<stat> [threshold]
/vachievements player <player> info|unlock <achievement>|revoke <achievement>
```

Spigot:

```text
/achievements create <key> <point> [<stat> [threshold]]
/achievements stat <add|record|set|reset> <player> <stat> [value]
/achievements unlock <player> <achievement>
```

### Limited-time stats (events)

A stat can have a period. Achievements that refer to it are limited-time achievements.

```text
/vachievements stat create event:xmas2026/kills counter
/vachievements stat period event:xmas2026/kills set 2026-12-24T18:00 2026-12-26
/vachievements achievement azisaba:event/xmas2026_kills_100 set stat event:xmas2026/kills 100
```

- The start is inclusive and the end is exclusive. `-` leaves a side open. Times without an offset are read in
  `timezone` of the Velocity config (default `Asia/Tokyo`); `2026-12-24` means midnight, and offsets such as
  `2026-12-24T18:00+09:00` are accepted.
- Outside the period, updating the stat fails and achievements are not unlocked from it. Unlocks made during the
  period are kept, and so are the stored values.
- GUI: before the start, the achievements are hidden (unless unlocked directly). During the period, the lore shows the
  end and the remaining time. After the end, locked ones are shown as ended. Achievements outside the period do not
  count towards the total points unless unlocked. The Spigot config `timezone` sets the zone used for display.
- One stat has one period. For a recurring event, create a new stat for each run (e.g. `event:xmas2027/kills`).
- A stat whose period has just started is evaluated at each player's next sync (stat update, join, or opening the
  menu).

### Custom stat providers

By default, a built-in provider stores stat values in the `player_stats` table (through the proxy). It is
registered with `ServicePriority.Lowest`. To manage stat values elsewhere, register your own `StatProvider`:

```java
Bukkit.getServicesManager().register(
        StatProvider.class, impl, plugin, ServicePriority.Normal);
```

Each stat is served by the provider with the highest priority whose `provides(stat)` returns true (the default is
true for every stat). Override it so that the provider serves only some stats, for example the stats of an event, and
leave the others to the database:

```java
@Override
public boolean provides(@NotNull StatData stat) {
    return stat.getKey().namespace().equals("event");
}
```

`getStats(uuid)` returns values keyed by stat key (for example `azisaba:kills`), and must omit stats that have no
record. Values of stats the provider does not serve are ignored. Unlock evaluation, including the period check, always
happens in this plugin. Providers may override `updateStat(uuid, stat, operation, value)` to accept writes from
`AchievementManager#updateStat` and the commands above; it is not called outside the stat's period.

After values change, fire `ProgressUpdatedEvent` so unlocks and the GUI refresh without a rejoin:

```java
new ProgressUpdatedEvent(player.getUniqueId()).callEvent();
```

### Upgrading from 2.0.x

2.1.0 changes the network protocol (stats carry their period). Update Velocity and every Spigot server together.
On first start, the proxy adds `starts_at` / `ends_at` to `stats`. The `SEASONAL` achievement flag and the `seasonal`
button type of `gui.yml` were removed (the flag is cleared from the database, and a `seasonal` button is skipped with a
warning); use a stat period instead.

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
