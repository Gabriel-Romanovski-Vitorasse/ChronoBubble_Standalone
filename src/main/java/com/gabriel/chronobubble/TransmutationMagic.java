package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Cooldowns;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Magia da transmutação. Slot 1: <b>Feitiço do Sapo</b> — o alvo na mira vira sapo por um tempo.
 * <ul>
 *   <li>Mobs: o mob é salvo inteiro e trocado por um sapo de verdade, que guarda os dados dele ({@link FrogHex}). Quando
 *   o tempo acaba, o mob volta igual (vida, nome, equipamento). Se o sapo morrer, o mob morreu junto. Chefes são imunes.</li>
 *   <li>Jogadores: ganham a Forma de Sapo ({@link FrogFormEffect}): encolhem, ficam lentos, pulam alto e são desenhados
 *   como sapo; não atacam, não quebram blocos, não usam itens nem lançam magias. Leite tira. Respeita o PvP.</li>
 * </ul>
 * Slot 2: {@code Disfarce}; 3: {@code Tamanho}; 4: {@link AlchemyMagic}; 5: {@link MatterGolem}.
 */
public final class TransmutationMagic {
    public static final int FROG_HEX = 0, DISGUISE = 1, SIZE = 2, ALCHEMY = 3, GOLEM = 4;
    /** Jogador -> magia -> tick em que a recarga acaba. */
    private static final Cooldowns COOLDOWNS = new Cooldowns();
    private static final net.minecraft.resources.Identifier DISGUISE_SCALE = ChronoBubble.id("disguise_scale");

    private TransmutationMagic() {
    }

    static void register(IEventBus bus) {
        bus.addListener(TransmutationMagic::onEntityTick);
        bus.addListener(TransmutationMagic::onEffectAdded);
        bus.addListener(TransmutationMagic::onEffectExpired);
        bus.addListener(TransmutationMagic::onEffectRemoved);
        bus.addListener(TransmutationMagic::onStartTracking);
        bus.addListener(TransmutationMagic::onChangeTarget);
        AlchemyMagic.register(bus);
        MatterGolem.register(bus);
        // sapo não ataca, não quebra, não usa itens
        bus.addListener((AttackEntityEvent e) -> {
            if (isFrog(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener((PlayerInteractEvent.LeftClickBlock e) -> {
            if (isFrog(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (isFrog(e.getEntity()) && !e.getItemStack().is(net.minecraft.world.item.Items.MILK_BUCKET)) e.setCanceled(true);
        });
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (isFrog(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (isFrog(e.getEntity())) e.setCanceled(true);
        });
    }

    static boolean isFrog(Player p) {
        return p.hasEffect(ChronoBubble.FROG_FORM);
    }

    static void onCast(ServerPlayer p, int spell, int mode) {
        switch (spell) {
            case FROG_HEX -> frogHex(p);
            case DISGUISE -> disguise(p, mode);
            case SIZE -> size(p, mode);
            case ALCHEMY -> AlchemyMagic.cast(p, mode);
            case GOLEM -> MatterGolem.cast(p, mode);
            default -> Messages.bar(p, ChatFormatting.GRAY, "transmutation_soon");
        }
    }

    /** Gasta a mana e come\u00e7a a recarga; false se n\u00e3o tiver mana. */
    /** A recarga desta magia acabou? (se não, avisa quanto falta) */
    static boolean ready(ServerPlayer p, int spell) {
        return COOLDOWNS.ready(p, spell);
    }

    static boolean pay(ServerPlayer p, int spell, double mana, int cooldown) {
        if (TimeMagic.leggings(p)) mana *= 1.0D - CoreConfig.LEGS_TIME_DISCOUNT.get();   // Vestes: magias mais baratas
        if (!TimeMagic.canAffordCharge(p, (float) mana, 0)) {
            Messages.bar(p, ChatFormatting.RED, "no_mana");
            return false;
        }
        TimeMagic.spendCharge(p, (float) mana, 0);
        COOLDOWNS.start(p, spell, cooldown);
        Payloads.cooldown(p, spell, cooldown);
        return true;
    }

    private static void frogHex(ServerPlayer p) {
        if (!ready(p, FROG_HEX)) return;
        LivingEntity target = TimeRot.targetInSight(p, TransmutationConfig.HEX_RANGE.get());
        if (target == null) {
            Messages.bar(p, ChatFormatting.GRAY, "no_target");
            return;
        }
        String problem = immune(p, target);
        if (problem != null) {
            Messages.bar(p, ChatFormatting.GRAY, problem);
            return;
        }
        if (!pay(p, FROG_HEX, TransmutationConfig.HEX_MANA.get(), TransmutationConfig.HEX_COOLDOWN.get())) return;
        beam(p, target);
        hex(p, target);
        Messages.bar(p, ChatFormatting.GREEN, "frog_hit", target.getDisplayName());
    }

    // ---------- Disfarce ----------

    /** Tecla: copia o mob na mira. Shift: habilidade especial do disfarce. Alt: desfaz. */
    private static void disguise(ServerPlayer p, int mode) {
        String current = p.getData(ChronoBubble.DISGUISE_TYPE);
        boolean disguised = !current.isEmpty() && p.hasEffect(ChronoBubble.DISGUISE);
        if (mode == Payloads.ALT) {
            if (disguised) p.removeEffect(ChronoBubble.DISGUISE);
            else Messages.bar(p, ChatFormatting.GRAY, "disguise_none");
            return;
        }
        if (mode == Payloads.SHIFT) {
            if (disguised) ability(p, current);
            else Messages.bar(p, ChatFormatting.GRAY, "disguise_none");
            return;
        }
        if (!ready(p, DISGUISE)) return;
        LivingEntity target = TimeRot.targetInSight(p, TransmutationConfig.HEX_RANGE.get());
        if (!(target instanceof Mob mob) || mob instanceof WitherBoss || mob instanceof EnderDragon || mob instanceof Warden) {
            Messages.bar(p, ChatFormatting.GRAY, target == null ? "no_target" : "disguise_cannot");
            return;
        }
        if (!pay(p, DISGUISE, TransmutationConfig.DISGUISE_MANA.get(), TransmutationConfig.DISGUISE_COOLDOWN.get())) return;
        if (disguised) p.removeEffect(ChronoBubble.DISGUISE);
        String type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        int ticks = TransmutationConfig.DISGUISE_SECONDS.get() * 20 * (TimeMagic.star(p) ? 2 : 1);   // Estrela: dura o dobro
        p.setData(ChronoBubble.DISGUISE_TYPE, type);
        p.addEffect(new MobEffectInstance(ChronoBubble.DISGUISE, ticks, 0, false, false, true));
        // o corpo fica do tamanho do mob copiado (dentro de um limite)
        var scale = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (scale != null) {
            scale.removeModifier(DISGUISE_SCALE);
            double factor = Math.max(0.3D, Math.min(2.5D, mob.getBbHeight() / 1.8D));
            scale.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(DISGUISE_SCALE, factor - 1.0D,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        for (var effect : DisguiseAbilities.passives(type)) p.addEffect(new MobEffectInstance(effect, ticks, 0, false, false, false));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Disguise(p.getId(), type));
        poof(p);
        beam(p, mob);
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "disguise_on", mob.getType().getDescription());
    }

    /** Habilidade especial (Shift): enderman teleporta, creeper explode (sem quebrar blocos) e o disfarce acaba. */
    private static void ability(ServerPlayer p, String type) {
        ServerLevel level = (ServerLevel) p.level();
        switch (type) {
            case "minecraft:enderman" -> {
                Vec3 look = p.getViewVector(1.0F);
                Vec3 start = p.position().add(0, 0.1D, 0);
                for (double d = 16.0D; d >= 2.0D; d -= 0.5D) {
                    Vec3 at = start.add(look.scale(d));
                    if (level.noCollision(p, p.getBoundingBox().move(at.subtract(p.position())))
                            && level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), at,
                            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType()
                            == net.minecraft.world.phys.HitResult.Type.MISS) {
                        level.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1.0D, p.getZ(), 30, 0.3D, 0.6D, 0.3D, 0.2D);
                        p.teleportTo(at.x, at.y, at.z);
                        p.fallDistance = 0.0F;
                        level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
                        return;
                    }
                }
                Messages.bar(p, ChatFormatting.GRAY, "dash_blocked");
            }
            case "minecraft:creeper" -> {
                p.removeEffect(ChronoBubble.DISGUISE);
                level.explode(p, p.getX(), p.getY(), p.getZ(), 3.0F, net.minecraft.world.level.Level.ExplosionInteraction.NONE);
            }
            default -> Messages.bar(p, ChatFormatting.GRAY, "disguise_no_ability");
        }
    }

    /** O disfarce acabou (tempo, Alt, leite, morte): volta o tamanho, tira os poderes e avisa todo mundo. */
    private static void endDisguise(LivingEntity e) {
        if (!(e instanceof ServerPlayer p)) return;
        String type = p.getData(ChronoBubble.DISGUISE_TYPE);
        p.setData(ChronoBubble.DISGUISE_TYPE, "");
        var scale = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (scale != null) scale.removeModifier(DISGUISE_SCALE);
        for (var effect : DisguiseAbilities.passives(type)) p.removeEffect(effect);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Payloads.Disguise(p.getId(), ""));
        poof(p);
    }

    /** Monstros n\u00e3o atacam quem est\u00e1 disfar\u00e7ado de monstro. */
    private static void onChangeTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.monster.Enemy)) return;
        if (!(event.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !p.hasEffect(ChronoBubble.DISGUISE)) return;
        if (DisguiseAbilities.isMonster(p.getData(ChronoBubble.DISGUISE_TYPE))) event.setNewAboutToBeSetTarget(null);
    }

    // ---------- Tamanho ----------

    /** Tecla: voc\u00ea vira gigante. Shift: voc\u00ea fica min\u00fasculo. Alt: encolhe o alvo na mira. */
    private static void size(ServerPlayer p, int mode) {
        if (!ready(p, SIZE)) return;
        ServerLevel level = (ServerLevel) p.level();
        if (mode == Payloads.ALT) {
            LivingEntity target = TimeRot.targetInSight(p, TransmutationConfig.HEX_RANGE.get());
            if (target == null) {
                Messages.bar(p, ChatFormatting.GRAY, "no_target");
                return;
            }
            if (target instanceof WitherBoss || target instanceof EnderDragon || target instanceof Warden
                    || target instanceof Player victim && (!TransmutationConfig.HEX_PLAYERS.get() || !p.canHarmPlayer(victim) || robeGuard(victim))) {
                Messages.bar(p, ChatFormatting.GRAY, "frog_immune");
                return;
            }
            if (!pay(p, SIZE, TransmutationConfig.SHRINK_MANA.get(), TransmutationConfig.SIZE_COOLDOWN.get())) return;
            beam(p, target);
            target.removeEffect(ChronoBubble.GIANT);
            target.addEffect(new MobEffectInstance(ChronoBubble.SHRUNK, TransmutationConfig.SHRINK_SECONDS.get() * 20), p);
            poof(target);
            Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "size_shrunk", target.getDisplayName());
            return;
        }
        if (!pay(p, SIZE, TransmutationConfig.SIZE_MANA.get(), TransmutationConfig.SIZE_COOLDOWN.get())) return;
        boolean giant = mode != Payloads.SHIFT;
        p.removeEffect(giant ? ChronoBubble.TINY : ChronoBubble.GIANT);
        p.removeEffect(ChronoBubble.SHRUNK);
        p.addEffect(new MobEffectInstance(giant ? ChronoBubble.GIANT : ChronoBubble.TINY, TransmutationConfig.SIZE_SECONDS.get() * 20 * (TimeMagic.star(p) ? 2 : 1)));
        poof(p);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), giant ? SoundEvents.RAVAGER_ROAR : SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM,
                SoundSource.PLAYERS, giant ? 0.6F : 1.0F, giant ? 0.7F : 1.6F);
        Messages.bar(p, ChatFormatting.LIGHT_PURPLE, giant ? "size_giant" : "size_tiny");
    }

    /** Transforma em sapo (jogador: Forma de Sapo; mob: troca por um sapo). Usado pelo feiti\u00e7o e pelo comando. */
    static boolean hex(@org.jspecify.annotations.Nullable Entity caster, LivingEntity target) {
        if (target instanceof Frog || target.hasEffect(ChronoBubble.FROG_FORM)) return false;
        if (target instanceof ServerPlayer victim) {
            victim.addEffect(new MobEffectInstance(ChronoBubble.FROG_FORM, TransmutationConfig.HEX_PLAYER_SECONDS.get() * 20, 0, false, false, true), caster);
            poof(victim);
            Messages.bar(victim, ChatFormatting.GREEN, "frog_you");
            return true;
        }
        if (target instanceof Mob mob && !(mob instanceof WitherBoss || mob instanceof EnderDragon || mob instanceof Warden)) {
            transform(mob);
            return true;
        }
        return false;
    }

    /** Por que este alvo não pode virar sapo (chave da mensagem), ou null se pode. */
    private static String immune(ServerPlayer caster, LivingEntity t) {
        if (t instanceof Frog || t.hasEffect(ChronoBubble.FROG_FORM)) return "frog_already";
        if (t instanceof WitherBoss || t instanceof EnderDragon || t instanceof Warden
                || com.gabriel.chronobubble.dungeon.GuardianRuneBlockEntity.isGuardian(t)) return "frog_immune";
        if (t instanceof Player victim) {
            if (!TransmutationConfig.HEX_PLAYERS.get() || !caster.canHarmPlayer(victim) || robeGuard(victim)) return "frog_immune";
            return null;
        }
        return t instanceof Mob ? null : "frog_immune";
    }

    /** Mago da transmuta\u00e7\u00e3o com o Manto do Rei Mago: imune a virar sapo e a ser encolhido. */
    static boolean robeGuard(Player p) {
        return Magic.TRANSMUTATION.equals(TimeMagic.magic(p)) && TimeMagic.robe(p);
    }

    /** O feixe do feitiço: bolhas e brilho de bruxa da mão até o alvo, e o som de feitiço. */
    static void beam(ServerPlayer p, LivingEntity target) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 from = p.getEyePosition().add(p.getViewVector(1.0F).scale(0.6D)).add(0, -0.25D, 0);
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.5D, 0);
        int steps = (int) Math.max(4, from.distanceTo(to) * 3);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps);
            level.sendParticles(i % 2 == 0 ? ParticleTypes.WITCH : ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, 1, 0.03D, 0.03D, 0.03D, 0.0D);
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.8F, 1.6F);
    }

    /** A nuvem de fumaça e o "croac" de quando alguém vira (ou deixa de ser) sapo. */
    static void poof(Entity e) {
        ServerLevel level = (ServerLevel) e.level();
        level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + e.getBbHeight() * 0.5D, e.getZ(), 25, 0.35D, 0.4D, 0.35D, 0.02D);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + 0.5D, e.getZ(), 12, 0.4D, 0.4D, 0.4D, 0.0D);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.FROG_AMBIENT, SoundSource.NEUTRAL, 1.2F, 1.0F);
    }

    // ---------- mobs: trocar por um sapo e depois de volta ----------

    /** Salva o mob inteiro, coloca um sapo no lugar dele (guardando o mob) e tira o mob do mundo. */
    private static void transform(Mob mob) {
        if (com.gabriel.chronobubble.dungeon.GuardianRuneBlockEntity.isGuardian(mob)) return;   // trocaria a entidade que a runa vigia
        ServerLevel level = (ServerLevel) mob.level();
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        if (!mob.saveAsPassenger(out)) return;
        CompoundTag saved = out.buildResult();
        Frog frog = EntityTypes.FROG.create(level, EntitySpawnReason.CONVERSION);
        if (frog == null) return;
        frog.snapTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), mob.getXRot());
        frog.setPersistenceRequired();
        frog.setNoGravity(mob.isNoGravity());                               // um mob que flutuava n\u00e3o vira um sapo que cai
        frog.fallDistance = 0.0F;
        if (mob.hasCustomName()) frog.setCustomName(mob.getCustomName());
        frog.setData(ChronoBubble.FROG_HEX, new FrogHex(saved, level.getGameTime() + TransmutationConfig.HEX_MOB_SECONDS.get() * 20L));
        mob.stopRiding();
        mob.ejectPassengers();
        poof(mob);
        mob.discard();
        level.addFreshEntity(frog);
    }

    /** O sapo de um feitiço chegou no fim do tempo: o mob original volta no lugar dele. */
    private static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Frog frog) || frog.level().isClientSide() || !frog.hasData(ChronoBubble.FROG_HEX)) return;
        FrogHex hex = frog.getData(ChronoBubble.FROG_HEX);
        ServerLevel level = (ServerLevel) frog.level();
        if (level.getGameTime() < hex.until() || hex.original().isEmpty()) return;
        Entity back = EntityType.loadEntityRecursive(hex.original(), level, new EntitySpawnRequest(EntitySpawnReason.CONVERSION, true), e -> {
            e.snapTo(frog.getX(), frog.getY(), frog.getZ(), frog.getYRot(), frog.getXRot());
            return e;
        });
        frog.removeData(ChronoBubble.FROG_HEX);
        poof(frog);
        frog.discard();
        if (back != null) level.addFreshEntity(back);
    }

    // ---------- jogadores: avisar todo mundo quem está em forma de sapo ----------

    private static void send(LivingEntity e, int ticks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(e, new Payloads.FrogForm(e.getId(), ticks));
    }

    private static void onEffectAdded(MobEffectEvent.Added event) {
        if (!event.getEntity().level().isClientSide() && event.getEffectInstance().getEffect().is(ChronoBubble.FROG_FORM)) {
            send(event.getEntity(), event.getEffectInstance().getDuration());
        }
    }

    private static void onEffectExpired(MobEffectEvent.Expired event) {
        var inst = event.getEffectInstance();
        if (inst != null && !event.getEntity().level().isClientSide() && inst.getEffect().is(ChronoBubble.DISGUISE)) endDisguise(event.getEntity());
        if (inst != null && !event.getEntity().level().isClientSide() && inst.getEffect().is(ChronoBubble.FROG_FORM)) {
            send(event.getEntity(), 0);
            poof(event.getEntity());
        }
    }

    private static void onEffectRemoved(MobEffectEvent.Remove event) {
        if (!event.getEntity().level().isClientSide() && event.getEffect().is(ChronoBubble.DISGUISE)) endDisguise(event.getEntity());
        if (!event.getEntity().level().isClientSide() && event.getEffect().is(ChronoBubble.FROG_FORM)) {
            send(event.getEntity(), 0);
            poof(event.getEntity());
        }
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof LivingEntity t) {
            MobEffectInstance inst = t.getEffect(ChronoBubble.FROG_FORM);
            if (inst != null) PacketDistributor.sendToPlayer(viewer, new Payloads.FrogForm(t.getId(), inst.getDuration()));
            if (t instanceof ServerPlayer tp && t.hasEffect(ChronoBubble.DISGUISE) && !tp.getData(ChronoBubble.DISGUISE_TYPE).isEmpty()) {
                PacketDistributor.sendToPlayer(viewer, new Payloads.Disguise(t.getId(), tp.getData(ChronoBubble.DISGUISE_TYPE)));
            }
        }
    }

    static void forget(UUID player) {
        COOLDOWNS.forget(player);
    }
}
