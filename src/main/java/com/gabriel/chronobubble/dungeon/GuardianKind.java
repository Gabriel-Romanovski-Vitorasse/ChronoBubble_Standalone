package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.ChronoBubble;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;

/** Os três guardiões das Pedras de Selo. O nome é o mesmo nos blocos, nos itens e nos textos. */
public enum GuardianKind implements StringRepresentable {
    SENTINEL("sentinel", BossEvent.BossBarColor.BLUE),
    WRAITH("wraith", BossEvent.BossBarColor.PURPLE),
    MAGE("mage", BossEvent.BossBarColor.RED);

    public static final com.mojang.serialization.Codec<GuardianKind> CODEC = StringRepresentable.fromEnum(GuardianKind::values);

    private final String name;
    final BossEvent.BossBarColor color;

    GuardianKind(String name, BossEvent.BossBarColor color) {
        this.name = name;
        this.color = color;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    EntityType<? extends Mob> entity() {
        return switch (this) {
            case SENTINEL -> ChronoBubble.RUNIC_SENTINEL.get();
            case WRAITH -> ChronoBubble.MANA_WRAITH.get();
            case MAGE -> ChronoBubble.RENEGADE_MAGE.get();
        };
    }

    public Item stone() {
        return DungeonContent.SEAL_STONES.get(this).get();
    }
}
