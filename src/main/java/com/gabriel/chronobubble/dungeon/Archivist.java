package com.gabriel.chronobubble.dungeon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * O Arquivista. Não anda, não luta e nada o fere, move ou transforma. O da Biblioteca da Ordem não é salvo: a visita de
 * um jogador o põe de volta no lugar ({@link Archive#visit}). O do ovo de spawn é salvo como um mob comum.
 */
public final class Archivist extends Mob {
    private boolean resident, doomed;
    /** O lugar dele: se algo o tirar daqui, ele volta. */
    private Vec3 home;
    /** Quando ele aceita procurar outra masmorra de novo (a busca é cara para o servidor). */
    long nextSearch;

    public Archivist(EntityType<? extends Archivist> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D).add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    void settle(Vec3 at) {
        resident = true;
        home = at;
        snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        setYBodyRot(0.0F);
        setYHeadRot(0.0F);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 10.0F, 1.0F));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if (home == null) home = position();
        setDeltaMovement(Vec3.ZERO);
        if (isPassenger()) stopRiding();
        if (position().distanceToSqr(home) > 0.01D) teleportTo(home.x, home.y, home.z);
    }

    /** O residente não sai da dimensão da biblioteca: a cópia ficaria morando do outro lado. */
    @Override
    public Entity teleport(TeleportTransition to) {
        return resident && to.newLevel() != level() ? null : super.teleport(to);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        home = null;
    }

    @Override
    public boolean shouldBeSaved() {
        return !resident && super.shouldBeSaved();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) Archive.talk(p, this);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    /** Só {@code /kill} e o vazio do mundo tiram a vida dele, venha o golpe por onde vier. */
    @Override
    public void setHealth(float health) {
        if (level().isClientSide() || health >= getHealth() || doomed) super.setHealth(health);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        doomed = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        try {
            return super.hurtServer(level, source, damage);
        } finally {
            doomed = false;
        }
    }

    @Override
    public boolean skipAttackInteraction(Entity source) {
        return true;
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public void checkDespawn() {
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }
}
