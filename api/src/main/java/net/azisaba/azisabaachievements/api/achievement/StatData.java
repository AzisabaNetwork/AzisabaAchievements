package net.azisaba.azisabaachievements.api.achievement;

import net.azisaba.azisabaachievements.api.Key;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import xyz.acrylicstyle.util.serialization.codec.Codec;

import java.util.Objects;

/**
 * Definition of a stat. A stat holds one value per player, and any number of achievements can refer to it.
 */
public final class StatData {
    public static final Codec<StatData> CODEC =
            Codec.<StatData>builder()
                    .group(
                            Codec.LONG.fieldOf("id").getter(StatData::getId),
                            Key.CODEC.fieldOf("key").getter(StatData::getKey),
                            StatType.CODEC.fieldOf("type").getter(StatData::getType)
                    )
                    .build(StatData::new)
                    .named("StatData");
    public static final Codec<StatData> NETWORK_CODEC =
            Codec.<StatData>builder()
                    .group(
                            Key.CODEC.fieldOf("key").getter(StatData::getKey),
                            StatType.CODEC.fieldOf("type").getter(StatData::getType)
                    )
                    .build((key, type) -> new StatData(-1, key, type))
                    .named("StatData[Network]");

    private final long id;
    private final Key key;
    private final StatType type;

    @Contract(pure = true)
    public StatData(long id, @NotNull Key key, @NotNull StatType type) {
        this.id = id;
        this.key = Objects.requireNonNull(key, "key");
        this.type = Objects.requireNonNull(type, "type");
    }

    /**
     * Returns the internal id. -1 if the data was received over the network.
     * @return the id
     */
    @Contract(pure = true)
    public long getId() {
        return id;
    }

    @Contract(pure = true)
    public @NotNull Key getKey() {
        return key;
    }

    @Contract(pure = true)
    public @NotNull StatType getType() {
        return type;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof StatData)) return false;
        StatData that = (StatData) o;
        return id == that.id && key.equals(that.key) && type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, key, type);
    }

    @Override
    public @NotNull String toString() {
        return "StatData{id=" + id + ", key=" + key + ", type=" + type + '}';
    }
}
