package com.gabriel.chronobubble;

import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Transmutação, slot 5: <b>Golem de Matéria</b>. O bloco na mira vira um aliado por {@code golem_seconds}:
 * <ul>
 *   <li>bloco de ferro → golem de ferro; bloco de neve → golem de neve;</li>
 *   <li>abóbora → espantalho: os monstros perto dele largam os jogadores e vão até ele;</li>
 *   <li>qualquer outro bloco sólido → um golem pequeno daquele material (vida e força conforme a dureza do bloco),
 *   pintado com a textura do bloco.</li>
 * </ul>
 * O aliado segue o dono, ataca quem o dono atacar e quem atacar o dono, e nunca ataca jogadores. Quando o tempo acaba
 * (ou ele morre), volta a ser o bloco onde está, sem drops. Shift chama os seus golems; Alt desfaz todos agora.
 */
public final class MatterGolem {
    /** Até onde a mira alcança (blocos). */
    private static final double RANGE = 20.0D;
    /** Espantalho: raio (blocos) em que os monstros vão atrás dele. */
    private static final double TAUNT_RADIUS = 16.0D;
    /** Golem pequeno: tamanho (1 = golem de ferro normal). */
    private static final double SMALL_SCALE = 0.55D;

    // dados guardados no próprio aliado (sobrevivem a salvar e carregar o mundo)
    private static final String UNTIL = "chrono_golem_until", BLOCK = "chrono_golem_block", ORIGIN = "chrono_golem_origin",
            OWNER = "chrono_golem_owner";

    /** Espantalhos ativos (para os monstros saberem para onde ir). */
    private static final Set<ArmorStand> SCARECROWS = new HashSet<>();

    private MatterGolem() {
    }

    static void register(IEventBus bus) {
        bus.addListener(MatterGolem::onEntityTick);
        bus.addListener(MatterGolem::onDeath);
        bus.addListener(MatterGolem::onDrops);
        bus.addListener(MatterGolem::onChangeTarget);
        bus.addListener(MatterGolem::onDamage);
    }

    static boolean isGolem(Entity e) {
        return e.getPersistentData().contains(UNTIL);
    }

    /** O dono do golem (UUID em texto; vazio se não tem). */
    static String ownerOf(Entity e) {
        return e.getPersistentData().getStringOr(OWNER, "");
    }

    private static boolean ownedBy(Entity e, Player p) {
        return isGolem(e) && p.getStringUUID().equals(e.getPersistentData().getStringOr(OWNER, ""));
    }

    static void cast(ServerPlayer p, int mode) {
        ServerLevel level = (ServerLevel) p.level();
        if (mode == Payloads.SHIFT || mode == Payloads.ALT) {
            List<Entity> mine = level.getEntities((Entity) null, p.getBoundingBox().inflate(96.0D), e -> ownedBy(e, p) && e.isAlive());
            if (mine.isEmpty()) {
                Messages.bar(p, ChatFormatting.GRAY, "golem_none");
                return;
            }
            for (Entity e : mine) {
                if (mode == Payloads.ALT) end(level, e);
                else call(p, e);
            }
            Messages.bar(p, ChatFormatting.LIGHT_PURPLE, mode == Payloads.ALT ? "golem_dismissed" : "golem_called", mine.size());
            return;
        }
        if (!TransmutationMagic.ready(p, TransmutationMagic.GOLEM)) return;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(RANGE)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) {
            Messages.bar(p, ChatFormatting.GRAY, "golem_no_block");
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        if (state.isAir() || state.liquid() || hardness < 0.0F || level.getBlockEntity(pos) != null
                || !state.isCollisionShapeFullBlock(level, pos) || !p.mayInteract(level, pos)
                || NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, p)).isCanceled()) {
            Messages.bar(p, ChatFormatting.GRAY, "golem_cannot");
            return;
        }
        if (!TransmutationMagic.pay(p, TransmutationMagic.GOLEM, TransmutationConfig.GOLEM_MANA.get(), TransmutationConfig.GOLEM_COOLDOWN.get())) return;
        if (animate(level, pos, p)) Messages.bar(p, ChatFormatting.LIGHT_PURPLE, "golem_made", state.getBlock().getName());
        if (TimeMagic.fullSet(p)) {                                           // conjunto do Rei Mago: um bloco igual ao lado tamb\u00e9m
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                BlockPos other = pos.relative(dir);
                if (level.getBlockState(other).is(state.getBlock()) && p.mayInteract(level, other)
                        && !NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, other, level.getBlockState(other), p)).isCanceled()
                        && animate(level, other, p)) {
                    break;
                }
            }
        }
    }

    /** Dá vida ao bloco em {@code pos} (usado pela magia e pelo comando de teste). */
    static boolean animate(ServerLevel level, BlockPos pos, @org.jspecify.annotations.Nullable ServerPlayer owner) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.liquid()) return false;
        Entity ally = create(level, state, state.getDestroySpeed(level, pos));
        if (ally == null) return false;
        CompoundTag data = ally.getPersistentData();
        long seconds = Math.round(TransmutationConfig.GOLEM_SECONDS.get() * (owner != null && TimeMagic.boots(owner) ? 1.5D : 1.0D));   // Botas: +50%
        data.putLong(UNTIL, level.getGameTime() + seconds * 20L);
        data.put(BLOCK, NbtUtils.writeBlockState(state));
        data.putLong(ORIGIN, pos.asLong());
        data.putString(OWNER, owner == null ? "" : owner.getStringUUID());
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        ally.snapTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, owner == null ? 0.0F : owner.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(ally);
        sendBlock(ally, null);                                                // quem est\u00e1 perto j\u00e1 v\u00ea o golem pintado
        burst(level, ally, state);
        return true;
    }

    /** Avisa de que bloco o golem \u00e9 feito: a quem j\u00e1 o v\u00ea (viewer null) ou a quem passou a v\u00ea-lo. */
    static void sendBlock(Entity e, net.minecraft.server.level.ServerPlayer viewer) {
        if (!(e instanceof IronGolem)) return;
        String block = e.getData(ChronoBubble.MATTER_BLOCK);
        if (block.isEmpty()) return;
        var payload = new Payloads.MatterBlock(e.getId(), block);
        ChronoBubble.LOGGER.debug("[golem] servidor avisa: golem {} feito de {} ({})", e.getId(), block, viewer == null ? "quem est\u00e1 perto" : viewer.getPlainTextName());
        if (viewer != null) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(viewer, payload);
        else net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(e, payload);
    }

    /** O aliado certo para cada bloco. */
    private static Entity create(ServerLevel level, BlockState state, float hardness) {
        if (state.is(Blocks.IRON_BLOCK)) {
            IronGolem golem = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (golem != null) {
                golem.setPlayerCreated(true);
                golem.setPersistenceRequired();
            }
            return golem;
        }
        if (state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)) {
            SnowGolem golem = EntityTypes.SNOW_GOLEM.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (golem != null) golem.setPersistenceRequired();
            return golem;
        }
        if (state.is(Blocks.PUMPKIN) || state.is(Blocks.CARVED_PUMPKIN) || state.is(Blocks.JACK_O_LANTERN)) return scarecrow(level, state);
        IronGolem golem = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (golem == null) return null;
        golem.setPlayerCreated(true);
        golem.setPersistenceRequired();
        // vida e força conforme a dureza do material (terra ~ 14 de vida; pedra ~ 22; obsidiana 80)
        double health = Math.max(10.0D, Math.min(80.0D, 10.0D + hardness * 8.0D));
        double damage = Math.max(3.0D, Math.min(15.0D, 3.0D + hardness * 2.0D));
        setBase(golem, Attributes.SCALE, SMALL_SCALE);
        setBase(golem, Attributes.MAX_HEALTH, health);
        setBase(golem, Attributes.ATTACK_DAMAGE, damage);
        setBase(golem, Attributes.MOVEMENT_SPEED, 0.3D);
        golem.setHealth((float) health);
        golem.setCustomName(Component.translatable("entity.chrono_bubble.matter_golem", state.getBlock().getName()));
        // o cliente pinta o golem com a textura do bloco
        golem.setData(ChronoBubble.MATTER_BLOCK, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        return golem;
    }

    private static void setBase(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double value) {
        var inst = e.getAttribute(attr);
        if (inst != null) inst.setBaseValue(value);
    }

    /** O espantalho: um suporte de armadura com cabeça de abóbora, que ninguém consegue quebrar nem saquear. */
    private static ArmorStand scarecrow(ServerLevel level, BlockState state) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:armor_stand");
        tag.putInt("DisabledSlots", 0x3F3F3F);                              // não dá para tirar nem pôr itens
        tag.putBoolean("ShowArms", true);
        tag.putBoolean("Invulnerable", true);
        Entity e = EntityType.loadEntityRecursive(tag, level, new EntitySpawnRequest(EntitySpawnReason.MOB_SUMMONED, true), x -> x);
        if (!(e instanceof ArmorStand stand)) return null;
        stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(state.is(Blocks.JACK_O_LANTERN) ? Items.JACK_O_LANTERN : Items.CARVED_PUMPKIN));
        stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WHEAT));
        stand.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.WHEAT));
        stand.setCustomName(Component.translatable("entity.chrono_bubble.scarecrow"));
        return stand;
    }

    // ---------- comportamento ----------

    private static void onEntityTick(EntityTickEvent.Post event) {
        Entity e = event.getEntity();
        if (!(e.level() instanceof ServerLevel level) || !isGolem(e)) return;
        if (level.getGameTime() >= e.getPersistentData().getLongOr(UNTIL, 0L)) {
            end(level, e);
            return;
        }
        if (e instanceof ArmorStand stand) {
            SCARECROWS.add(stand);
            if (e.tickCount % 10 == 0) taunt(level, stand);
            if (e.tickCount % 4 == 0) {
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, e.getX(), e.getY() + 2.1D, e.getZ(), 1, 0.3D, 0.1D, 0.3D, 0.0D);
            }
            return;
        }
        if (e instanceof Mob mob && e.tickCount % 20 == 0) {
            Player owner = owner(level, e);
            if (owner == null || mob.getTarget() != null) return;
            double d = mob.distanceToSqr(owner);
            if (d > 32 * 32) mob.teleportTo(owner.getX(), owner.getY(), owner.getZ());
            else if (d > 10 * 10) mob.getNavigation().moveTo(owner, 1.1D);
        }
    }

    private static Player owner(ServerLevel level, Entity golem) {
        String id = golem.getPersistentData().getStringOr(OWNER, "");
        if (id.isEmpty()) return null;
        try {
            return level.getPlayerByUUID(UUID.fromString(id));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Shift: o golem vem até o dono (teleporta se estiver longe). */
    private static void call(ServerPlayer p, Entity e) {
        if (e instanceof Mob mob) {
            mob.setTarget(null);
            if (mob.distanceToSqr(p) > 16 * 16) mob.teleportTo(p.getX(), p.getY(), p.getZ());
            else mob.getNavigation().moveTo(p, 1.2D);
        } else {
            e.teleportTo(p.getX(), p.getY(), p.getZ());
        }
        ((ServerLevel) e.level()).sendParticles(ParticleTypes.WITCH, e.getX(), e.getY() + 1.0D, e.getZ(), 10, 0.4D, 0.6D, 0.4D, 0.0D);
    }

    /** Monstros perto do espantalho largam os jogadores e vão até ele. */
    private static void taunt(ServerLevel level, ArmorStand stand) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, stand.getBoundingBox().inflate(TAUNT_RADIUS), m -> m instanceof Enemy)) {
            if (mob.getTarget() instanceof Player) mob.setTarget(null);
            if (mob.distanceToSqr(stand) > 2.5D * 2.5D) mob.getNavigation().moveTo(stand, 1.0D);
        }
    }

    private static boolean nearScarecrow(Entity e) {
        SCARECROWS.removeIf(s -> s.isRemoved() || !isGolem(s));
        for (ArmorStand s : SCARECROWS) {
            if (s.level() == e.level() && s.distanceToSqr(e) <= TAUNT_RADIUS * TAUNT_RADIUS) return true;
        }
        return false;
    }

    private static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity who = event.getEntity();
        if (who.level().isClientSide() || !(event.getNewAboutToBeSetTarget() instanceof Player)) return;
        // os golems nunca atacam jogadores; perto do espantalho, os monstros também não
        if (isGolem(who) || who instanceof Enemy && !SCARECROWS.isEmpty() && nearScarecrow(who)) event.setNewAboutToBeSetTarget(null);
    }

    /** Os golems atacam quem o dono atacar (mobs) e quem atacar o dono. */
    private static void onDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        Entity attacker = event.getSource().getEntity();
        ServerPlayer owner;
        LivingEntity enemy;
        if (attacker instanceof ServerPlayer p && !(victim instanceof Player) && !isGolem(victim)) {
            owner = p;
            enemy = victim;
        } else if (victim instanceof ServerPlayer p && attacker instanceof Mob m && !isGolem(m)) {
            owner = p;
            enemy = m;
        } else {
            return;
        }
        for (Mob golem : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(32.0D), g -> ownedBy(g, owner))) {
            golem.setTarget(enemy);
        }
    }

    // ---------- fim: volta a ser bloco ----------

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level && isGolem(event.getEntity())) {
            restore(level, event.getEntity());
            event.getEntity().ejectPassengers();
        }
    }

    /** Os aliados não deixam drops (senão daria para farmar ferro). */
    private static void onDrops(LivingDropsEvent event) {
        if (isGolem(event.getEntity())) event.setCanceled(true);
    }

    private static void end(ServerLevel level, Entity e) {
        restore(level, e);
        for (Entity passenger : e.getPassengers()) passenger.discard();
        e.discard();
    }

    /** Põe o bloco de volta: onde o aliado está; se não der, onde ele nasceu; se não der, como item. */
    private static void restore(ServerLevel level, Entity e) {
        CompoundTag data = e.getPersistentData();
        if (!data.contains(BLOCK)) return;
        BlockState state = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), data.getCompoundOrEmpty(BLOCK));
        data.remove(BLOCK);
        for (Entity passenger : e.getPassengers()) passenger.discard();
        BlockPos here = e.blockPosition();
        BlockPos origin = BlockPos.of(data.getLongOr(ORIGIN, here.asLong()));
        BlockPos at = free(level, here) ? here : free(level, origin) ? origin : null;
        if (at != null) {
            level.setBlock(at, state, Block.UPDATE_ALL);
        } else if (!state.getBlock().asItem().equals(Items.AIR)) {
            level.addFreshEntity(new ItemEntity(level, e.getX(), e.getY() + 0.5D, e.getZ(), new ItemStack(state.getBlock())));
        }
        burst(level, e, state);
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return level.isInWorldBounds(pos) && (s.isAir() || s.liquid() || s.canBeReplaced());
    }

    private static void burst(ServerLevel level, Entity e, BlockState state) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), e.getX(), e.getY() + 0.8D, e.getZ(), 40, 0.4D, 0.6D, 0.4D, 0.1D);
        level.sendParticles(ParticleTypes.WITCH, e.getX(), e.getY() + 1.0D, e.getZ(), 12, 0.4D, 0.6D, 0.4D, 0.0D);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.NEUTRAL, 1.0F, 1.2F);
    }

    /** Antimagia: o golem (ou espantalho) de matéria se desfaz no próximo tick, como se o tempo dele tivesse acabado. */
    static boolean negate(Entity e) {
        if (!isGolem(e)) return false;
        e.getPersistentData().putLong(UNTIL, 0L);
        return true;
    }
}
