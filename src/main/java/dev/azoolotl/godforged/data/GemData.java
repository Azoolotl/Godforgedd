package dev.azoolotl.godforged.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Uuids;

import java.util.*;

/**
 * Persistent per-player state: owned gems, trusted allies, absolute cooldown end times
 * (world game time) and the Vitalis resurrection recharge. Stored as a Fabric data attachment.
 */
public final class GemData {
    public final Set<String> owned = new LinkedHashSet<>();
    public final Map<String, Long> cooldowns = new HashMap<>();
    public final Set<UUID> trusted = new LinkedHashSet<>();
    public long resurrectReadyAt = 0L;

    public GemData() {}

    private GemData(List<String> owned, Map<String, Long> cooldowns, List<UUID> trusted, long res) {
        this.owned.addAll(owned);
        this.cooldowns.putAll(cooldowns);
        this.trusted.addAll(trusted);
        this.resurrectReadyAt = res;
    }

    public static final Codec<GemData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().optionalFieldOf("owned", List.of()).forGetter(d -> new ArrayList<>(d.owned)),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("cooldowns", Map.of()).forGetter(d -> d.cooldowns),
            Uuids.CODEC.listOf().optionalFieldOf("trusted", List.of()).forGetter(d -> new ArrayList<>(d.trusted)),
            Codec.LONG.optionalFieldOf("resurrect_ready_at", 0L).forGetter(d -> d.resurrectReadyAt)
    ).apply(i, GemData::new));

    public long cooldownEnd(String key) {
        return cooldowns.getOrDefault(key, 0L);
    }
}
