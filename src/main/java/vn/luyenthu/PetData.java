package vn.luyenthu;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Uuids;
import java.util.UUID;

/** mode: 0 theo chủ, 1 tọa thiền, 2 tự do. */
public record PetData(UUID owner, int mode, int realm, int layer, int exp) {
    public static final Codec<PetData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Uuids.INT_STREAM_CODEC.fieldOf("owner").forGetter(PetData::owner),
            Codec.INT.fieldOf("mode").forGetter(PetData::mode),
            Codec.INT.fieldOf("realm").forGetter(PetData::realm),
            Codec.INT.fieldOf("layer").forGetter(PetData::layer),
            Codec.INT.fieldOf("exp").forGetter(PetData::exp)
    ).apply(i, PetData::new));

    public PetData withMode(int m) { return new PetData(owner, m, realm, layer, exp); }

    public int expNeeded() { return 20 + realm * 40 + layer * 10; }

    public boolean atPeak() { return layer == 9 && exp >= expNeeded(); }
}
