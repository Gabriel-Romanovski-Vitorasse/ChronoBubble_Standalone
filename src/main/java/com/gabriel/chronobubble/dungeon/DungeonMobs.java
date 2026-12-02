package com.gabriel.chronobubble.dungeon;

import com.gabriel.chronobubble.TimeData;
import com.gabriel.chronobubble.TimeMagic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Os mobs da Masmorra Arcana. Cada um aproveita o corpo e o comportamento de um mob do jogo (o modelo também; a textura
 * é nossa, de tools/textures/make_dungeon_mobs.py) e ganha os seus atributos e uma habilidade:
 * <ul>
 *   <li><b>Sentinela Rúnica</b> (zumbi): pedra viva, lenta e muito resistente; magia faz metade do dano nela;</li>
 *   <li><b>Espectro de Mana</b> (vex): atravessa paredes e cada golpe bebe a mana de quem tem magia;</li>
 *   <li><b>Mago Renegado</b> (evocador): presas mágicas do chão e espíritos invocados;</li>
 *   <li><b>Lâmina Errante</b> (esqueleto): rápida, luta de espada;</li>
 *   <li><b>Cavaleiro Rúnico</b> (esqueleto wither): armadura pesada e espada de ferro.</li>
 * </ul>
 */
public final class DungeonMobs {
    private DungeonMobs() {
    }

    public static class RunicSentinel extends Zombie {
        public RunicSentinel(EntityType<? extends Zombie> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder attributes() {
            return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 40.0D).add(Attributes.ARMOR, 10.0D)
                    .add(Attributes.ATTACK_DAMAGE, 6.0D).add(Attributes.MOVEMENT_SPEED, 0.19D)
                    .add(Attributes.KNOCKBACK_RESISTANCE, 0.8D).add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0D);
        }

        @Override
        public void setBaby(boolean baby) {
            super.setBaby(false);                                         // pedra não nasce pequena
        }

        @Override
        protected boolean convertsInWater() {
            return false;
        }

        @Override
        protected boolean isSunSensitive() {
            return false;
        }

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
            if (source.is(DamageTypeTags.WITCH_RESISTANT_TO)) amount *= 0.5F;    // runas: magia faz metade do dano
            return super.hurtServer(level, source, amount);
        }
    }

    public static class ManaWraith extends Vex {
        public ManaWraith(EntityType<? extends Vex> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder attributes() {
            return Vex.createAttributes().add(Attributes.MAX_HEALTH, 16.0D).add(Attributes.ATTACK_DAMAGE, 4.0D);
        }

        @Override
        public boolean doHurtTarget(ServerLevel level, Entity target) {
            boolean hit = super.doHurtTarget(level, target);
            if (hit && target instanceof ServerPlayer p && TimeMagic.hasMagic(p) && !TimeMagic.antimagic(p)) {
                TimeData d = TimeMagic.get(p);                            // bebe a mana
                TimeMagic.set(p, new TimeData(d.mana() - 25.0F, d.time(), d.magic(), d.charge()));
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH, p.getX(), p.getY() + 1.2D, p.getZ(), 6, 0.3D, 0.4D, 0.3D, 0.0D);
            }
            return hit;
        }
    }

    public static class RenegadeMage extends Evoker {
        public RenegadeMage(EntityType<? extends Evoker> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder attributes() {
            return Evoker.createAttributes().add(Attributes.MAX_HEALTH, 30.0D);
        }
    }

    public static class WanderingBlade extends Skeleton {
        public WanderingBlade(EntityType<? extends Skeleton> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder attributes() {
            return AbstractSkeleton.createAttributes().add(Attributes.MAX_HEALTH, 20.0D).add(Attributes.ATTACK_DAMAGE, 3.0D)
                    .add(Attributes.MOVEMENT_SPEED, 0.32D);
        }

        @Override
        protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));    // espada: o esqueleto luta de perto
        }
    }

    public static class RunicKnight extends WitherSkeleton {
        public RunicKnight(EntityType<? extends WitherSkeleton> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 50.0D).add(Attributes.ARMOR, 12.0D)
                    .add(Attributes.ATTACK_DAMAGE, 6.0D).add(Attributes.MOVEMENT_SPEED, 0.25D).add(Attributes.KNOCKBACK_RESISTANCE, 0.5D);
        }

        @Override
        protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        }
    }
}
