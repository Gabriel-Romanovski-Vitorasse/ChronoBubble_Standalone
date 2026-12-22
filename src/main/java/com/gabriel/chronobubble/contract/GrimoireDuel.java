package com.gabriel.chronobubble.contract;

import com.gabriel.chronobubble.AntimagicConfig;
import com.gabriel.chronobubble.AntimagicMagic;
import com.gabriel.chronobubble.ChronoBubble;
import com.gabriel.chronobubble.Payloads;
import com.gabriel.chronobubble.common.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A luta do contrato, uma por jogador: chama, leva para dentro do grimório e devolve de lá, termine como terminar. O
 * lugar de volta fica salvo no jogador ({@link ContractState}); quem for achado dentro do grimório sem luta (saiu do
 * jogo, o servidor caiu) volta no primeiro tick.
 */
public final class GrimoireDuel {
    public static final ResourceKey<Level> INSIDE = ResourceKey.create(Registries.DIMENSION, ChronoBubble.id("inside_grimoire"));
    private static final int CALL_TICKS = 100, CALM_TICKS = 200;
    /** Mais longe que isto do centro (ou abaixo disto) é cair da ilha. */
    private static final double OUT = 24.0D, UNDER = 8.0D, ABOVE = 30.0D;
    /** Um item, flecha ou tridente que passe disto volta para o centro. */
    private static final double LOOSE = 32.0D;
    private static final float FALL_DAMAGE = 6.0F;
    private static final int PETAL_EVERY = 280, PETAL_WARN = 40, PETAL_GONE = 160;

    enum Outcome { SEALED, REFUSED, LOST }

    private static final Map<UUID, GrimoireDuel> DUELS = new HashMap<>();
    /** Quem ele chamou, e em que tick do servidor. */
    private static final Map<UUID, Integer> CALLED = new HashMap<>();
    /** Quem voltou a uma ilha depois de o servidor cair, e há quantos ticks espera os itens dela carregarem. */
    private static final Map<UUID, Integer> WAITING = new HashMap<>();
    private static final int LOAD_TICKS = 200;

    private final UUID id;
    private final ServerLevel inside;
    private final GrimoireIsland island;
    private GrimoireDemon demon;
    private Outcome outcome;
    /** A pétala que vai sumir ou sumiu (-1: nenhuma) e o relógio dela. */
    private int petal = -1, petalTicks = PETAL_EVERY - 120;

    private GrimoireDuel(UUID id, int slot, ServerLevel inside) {
        this.id = id;
        this.inside = inside;
        this.island = new GrimoireIsland(inside, slot);
    }

    static void register(IEventBus bus) {
        bus.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        bus.addListener((ServerStoppingEvent e) -> {                            // antes de o mundo salvar: nem todo jogador recebe o evento de saída
            for (ServerPlayer p : new ArrayList<>(e.getServer().getPlayerList().getPlayers())) loggedOut(p);
        });
        bus.addListener((ServerStoppedEvent e) -> {
            DUELS.clear();
            CALLED.clear();
            WAITING.clear();
        });
        bus.addListener(EventPriority.HIGHEST, false, LivingDeathEvent.class, GrimoireDuel::onDeath);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) loggedOut(p);
        });
        // nada se põe nem se quebra lá dentro
        bus.addListener((BreakBlockEvent e) -> {
            if (e.getLevel() instanceof ServerLevel l && l.dimension() == INSIDE) e.setCanceled(true);
        });
        bus.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (e.getLevel() instanceof ServerLevel l && l.dimension() == INSIDE) e.setCanceled(true);
        });
        bus.addListener((ExplosionEvent.Detonate e) -> {
            if (e.getLevel().dimension() == INSIDE) e.getAffectedBlocks().clear();
        });
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (e.getLevel().dimension() == INSIDE) e.setUseItem(TriState.FALSE);
        });
        bus.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (e.getLevel().dimension() == INSIDE && (e.getItemStack().getItem() instanceof BucketItem || e.getItemStack().getItem() instanceof BoatItem)) e.setCanceled(true);
        });
    }

    // ---------------------------------------------------------------- o chamado

    /** Shift + 5 sem o contrato: na primeira vez ele chama; de novo em até 5 s, o jogador aceita. */
    public static void press(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        ServerLevel inside = server.getLevel(INSIDE);
        if (inside == null || p.level() == inside || !p.isAlive() || p.isSpectator() || DUELS.containsKey(p.getUUID())) {
            Messages.bar(p, ChatFormatting.GRAY, "antimagic_union_locked");
            return;
        }
        int wait = ContractRules.minutesLeft(now(server), p.getData(ContractContent.STATE).retry());
        if (wait > 0) {
            Messages.bar(p, ChatFormatting.GRAY, "contract_wait", wait);
            return;
        }
        if (AntimagicMagic.fought(p, CALM_TICKS)) {
            Messages.bar(p, ChatFormatting.GRAY, "contract_fighting");
            return;
        }
        if (!AntimagicMagic.full(p) && !p.isCreative()) {
            Messages.bar(p, ChatFormatting.GRAY, "contract_energy", AntimagicConfig.ANTI_MAX_ENERGY.get());
            return;
        }
        if (!p.onGround() || p.isPassenger() || p.isInLava()) {                  // ele volta exatamente para cá
            Messages.bar(p, ChatFormatting.GRAY, "contract_ground");
            return;
        }
        Integer called = CALLED.remove(p.getUUID());
        if (called == null || server.getTickCount() - called > CALL_TICKS) {
            CALLED.put(p.getUUID(), server.getTickCount());
            say(p, "contract_call");
            Messages.bar(p, ChatFormatting.DARK_RED, "contract_accept");
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_NEARBY_CLOSEST, SoundSource.PLAYERS, 1.0F, 0.6F);
            return;
        }
        start(p, inside);
    }

    private static void start(ServerPlayer p, ServerLevel inside) {
        GrimoireDuel duel = new GrimoireDuel(p.getUUID(), GrimoireSlots.of(inside).take(p.getUUID()), inside);
        duel.hold();
        duel.island.build();
        ContractState.Place back = new ContractState.Place(p.level().dimension(), p.position(), p.getYRot(), p.getXRot(), p.getHealth(), false);
        p.setData(ContractContent.STATE, new ContractState(Optional.of(back), 0L));
        DUELS.put(p.getUUID(), duel);
        p.closeContainer();
        p.stopRiding();
        p.setDeltaMovement(Vec3.ZERO);
        Vec3 c = duel.island.center;
        if (!p.teleportTo(inside, c.x, c.y, c.z + 6.0D, Set.of(), 180.0F, 0.0F, true) || p.level() != inside) {
            DUELS.remove(p.getUUID());
            GrimoireSlots.of(inside).free(p.getUUID());
            p.setData(ContractContent.STATE, ContractState.NONE);
            return;
        }
        p.resetFallDistance();
        duel.demon = ContractContent.GRIMOIRE_DEMON.get().create(inside, EntitySpawnReason.EVENT);
        if (duel.demon == null) return;                                         // o tick percebe e devolve
        duel.demon.begin(duel, c);
        inside.addFreshEntity(duel.demon);
    }

    // ---------------------------------------------------------------- chamados pelo demônio

    ServerPlayer player() {
        return inside.getServer().getPlayerList().getPlayer(id);
    }

    void end(Outcome how) {
        if (outcome == null) outcome = how;
    }

    boolean over() {
        return outcome != null;
    }

    void fx(int kind, Vec3 at, Vec3 dir, float radius, float width, int ticks) {
        ServerPlayer p = player();
        if (p != null) PacketDistributor.sendToPlayer(p, new Payloads.KnightFx(kind, at, dir, radius, width, ticks));
    }

    /** O chão volta inteiro (ele se ajoelhou). */
    void calm() {
        restore(player());
    }

    // ---------------------------------------------------------------- a cada tick

    private static void tick(MinecraftServer server) {
        for (GrimoireDuel d : new ArrayList<>(DUELS.values())) d.tick();
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) if (!DUELS.containsKey(p.getUUID())) stray(p);
    }

    private void tick() {
        ServerPlayer p = player();
        if (p == null) {
            close();
            return;
        }
        if (p.level() != inside) {                                              // saiu por comando ou outra mod: conta como desistir
            collect(p, p.getData(ContractContent.STATE).back().orElse(null));
            close();
            settle(p);
            return;
        }
        if (outcome == null && (demon == null || demon.isRemoved() || !AntimagicMagic.has(p))) outcome = Outcome.REFUSED;
        if (outcome != null) {
            finish(p);
            return;
        }
        Vec3 off = p.position().subtract(island.center);
        if (!p.isSpectator() && (off.y < -UNDER || off.y > ABOVE || off.horizontalDistance() > OUT)) {
            toCenter(p);
            demon.hurt(p, FALL_DAMAGE);
        }
        for (Entity e : loose()) {
            Vec3 far = e.position().subtract(island.center);
            if (far.y > -UNDER && far.horizontalDistance() < LOOSE) continue;
            e.setDeltaMovement(Vec3.ZERO);
            e.setPos(island.center.add(0, 0.5D, 0));
        }
        if (demon.part() == 2 && demon.fighting()) petals(p);
    }

    /** A pétala volta. Quem está caindo no buraco sai antes, para não ficar preso na pedra. */
    private void restore(ServerPlayer p) {
        if (petal < 0) return;
        if (p != null && p.level() == inside && p.getY() < island.center.y - 0.01D) toCenter(p);
        island.petal(petal, true);
        petal = -1;
    }

    private void toCenter(ServerPlayer p) {
        Vec3 c = island.center;
        p.stopRiding();
        p.setDeltaMovement(Vec3.ZERO);
        p.teleportTo(inside, c.x, c.y, c.z, Set.of(), p.getYRot(), p.getXRot(), true);
        p.resetFallDistance();
    }

    /** Uma pétala por vez, de 14 em 14 s: acende por 2 s, some por 8 s e volta. Nunca o centro. */
    private void petals(ServerPlayer p) {
        petalTicks++;
        if (petal < 0) {
            if (petalTicks < PETAL_EVERY) return;
            int under = ContractRules.petal(p.getX() - island.center.x, p.getZ() - island.center.z);
            petal = under >= 0 ? under : p.getRandom().nextInt(ContractRules.PETALS);
            petalTicks = 0;
            fx(Payloads.KnightFx.PETAL | Payloads.KnightFx.RED, island.center, Vec3.ZERO, 0.0F, petal, PETAL_WARN);
            inside.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.HOSTILE, 1.0F, 0.5F);
        } else if (petalTicks == PETAL_WARN) {
            island.petal(petal, false);
        } else if (petalTicks >= PETAL_WARN + PETAL_GONE) {
            restore(p);
        }
    }

    // ---------------------------------------------------------------- o fim

    private void finish(ServerPlayer p) {
        p.closeContainer();
        collect(p, p.getData(ContractContent.STATE).back().orElse(null));
        close();
        giveBack(p, outcome == Outcome.LOST);
        if (outcome == Outcome.LOST) {
            say(p, "contract_lost");
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 1.0F, 0.5F);
            Messages.bar(p, ChatFormatting.GRAY, "contract_retry", ContractConfig.RETRY_MINUTES.get());
        } else {
            Messages.bar(p, outcome == Outcome.SEALED ? ChatFormatting.DARK_RED : ChatFormatting.GRAY, outcome == Outcome.SEALED ? "contract_sealed" : "contract_refused");
        }
    }

    private void close() {
        DUELS.remove(id);
        fx(Payloads.KnightFx.CLEAR, island.center, Vec3.ZERO, 0.0F, 1.0F, 0);
        if (demon != null && !demon.isRemoved()) demon.discard();
    }

    /** Quem está lá dentro sem luta volta; quem saiu de outro jeito só perde o lugar guardado. */
    private static void stray(ServerPlayer p) {
        boolean inside = p.level().dimension() == INSIDE;
        if (!inside && !p.hasData(ContractContent.STATE)) return;
        boolean came = p.getData(ContractContent.STATE).back().isPresent();
        if (inside && (came || !p.isCreative() && !p.isSpectator())) {
            if (came && !leftovers(p)) return;
            giveBack(p, came);
        } else if (came) settle(p);
    }

    /** O servidor caiu no meio da luta: o que ficou solto na ilha dele volta com ele. Falso: ainda carregando. */
    private static boolean leftovers(ServerPlayer p) {
        ServerLevel inside = p.level();
        Integer slot = GrimoireSlots.of(inside).get(p.getUUID());
        if (slot == null) return true;
        GrimoireDuel d = new GrimoireDuel(p.getUUID(), slot, inside);
        if (!d.loaded()) {
            if (p.getY() < d.island.center.y - UNDER) d.toCenter(p);
            int waited = WAITING.merge(p.getUUID(), 1, Integer::sum);
            if (waited == 1) d.hold();
            if (waited < LOAD_TICKS) return false;
            WAITING.remove(p.getUUID());
            return true;                                                        // não carregou: a ilha segue dele, e os itens voltam no fim da próxima luta
        }
        WAITING.remove(p.getUUID());
        d.collect(p, p.getData(ContractContent.STATE).back().orElse(null));
        return true;
    }

    /** Segura a ilha carregada por 15 s, até a presença do jogador bastar (senão o demônio some num servidor lento). */
    private void hold() {
        inside.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(BlockPos.containing(island.center)), 4);
    }

    /** Os itens e flechas de toda a ilha já foram lidos do disco? */
    private boolean loaded() {
        int r = (int) LOOSE, x = (int) Math.floor(island.center.x), z = (int) Math.floor(island.center.z);
        for (int cx = x - r >> 4; cx <= x + r >> 4; cx++)
            for (int cz = z - r >> 4; cz <= z + r >> 4; cz++) if (!inside.areEntitiesLoaded(ChunkPos.pack(cx, cz))) return false;
        return true;
    }

    /** Saiu do jogo no meio: conta como derrota. O lugar de volta continua salvo; o tick devolve quando ele entrar de novo. */
    private static void loggedOut(ServerPlayer p) {
        CALLED.remove(p.getUUID());
        WAITING.remove(p.getUUID());
        GrimoireDuel d = DUELS.get(p.getUUID());
        if (d == null) return;
        ContractState s = p.getData(ContractContent.STATE);
        p.doCloseContainer();                                                   // o que estava na mão do inventário cai agora, e não depois de salvar
        d.collect(p, s.back().orElse(null));
        d.close();
        boolean won = d.outcome == Outcome.SEALED || Boolean.TRUE.equals(p.getData(ChronoBubble.DEVIL_CONTRACT));
        p.setData(ContractContent.STATE, new ContractState(s.back().map(ContractState.Place::settle), won ? 0L : retry(p)));
    }

    /** Devolve ao lugar de onde veio. {@code lost}: com metade da vida e sem poder tentar de novo por um tempo. */
    private static void giveBack(ServerPlayer p, boolean lost) {
        ContractState s = p.getData(ContractContent.STATE);
        ContractState.Place back = s.back().orElse(null);
        MinecraftServer server = p.level().getServer();
        p.closeContainer();
        p.stopRiding();
        p.setDeltaMovement(Vec3.ZERO);
        ServerLevel to = back == null ? null : server.getLevel(back.level());
        if (to != null) p.teleportTo(to, back.at().x, back.at().y, back.at().z, Set.of(), back.yaw(), back.pitch(), true);
        else p.teleport(p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
        if (p.level().dimension() == INSIDE) return;                            // alguém cancelou a viagem: tenta de novo no próximo tick
        p.resetFallDistance();
        p.clearFire();
        if (back != null) {
            boolean sealed = Boolean.TRUE.equals(p.getData(ChronoBubble.DEVIL_CONTRACT));
            if (lost && !sealed) p.setHealth(Math.max(1.0F, p.getMaxHealth() * 0.5F));
            else p.setHealth(Math.max(p.getHealth(), Math.min(back.health(), p.getMaxHealth())));
            p.setData(ContractContent.STATE, new ContractState(Optional.empty(), lost && !sealed ? back.settled() ? s.retry() : retry(p) : 0L));
        }
    }

    /** Está fora por conta própria: o lugar guardado não vale mais, e a recarga conta. */
    private static void settle(ServerPlayer p) {
        ContractState s = p.getData(ContractContent.STATE);
        p.setData(ContractContent.STATE, new ContractState(Optional.empty(), s.back().filter(ContractState.Place::settled).isPresent() ? s.retry() : retry(p)));
    }

    /** O que ele deixou solto na ilha volta com ele: para a mochila ou, se não couber, para o chão do lugar de volta. A ilha fica livre. */
    private void collect(ServerPlayer p, ContractState.Place back) {
        ServerLevel to = back == null ? null : inside.getServer().getLevel(back.level());
        for (Entity e : loose()) {
            ItemStack stack = (e instanceof AbstractArrow a ? a.getPickupItemStackOrigin() : ((ItemEntity) e).getItem()).copy();
            e.discard();
            if (p.getInventory().add(stack) || stack.isEmpty() || to == null) continue;
            to.getChunkAt(BlockPos.containing(back.at()));
            to.addFreshEntity(new ItemEntity(to, back.at().x, back.at().y + 0.3D, back.at().z, stack));
        }
        GrimoireSlots.of(inside).free(id);
    }

    private List<Entity> loose() {
        AABB box = AABB.ofSize(island.center, 160.0D, 200.0D, 160.0D);
        return inside.getEntitiesOfClass(Entity.class, box, e -> e.isAlive() && (e instanceof ItemEntity || e instanceof AbstractArrow a && a.pickup == AbstractArrow.Pickup.ALLOWED));
    }

    /** Lá dentro ninguém morre: perder é voltar. */
    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().dimension() != INSIDE) return;
        e.setCanceled(true);
        p.setHealth(1.0F);
        GrimoireDuel d = DUELS.get(p.getUUID());
        if (d != null) d.end(Boolean.TRUE.equals(p.getData(ChronoBubble.DEVIL_CONTRACT)) ? Outcome.SEALED : Outcome.LOST);
    }

    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    private static long retry(ServerPlayer p) {
        return now(p.level().getServer()) + ContractConfig.RETRY_MINUTES.get() * 1200L;
    }

    /** Uma fala dele ({@code boss.chrono_bubble.<key>}), só para o jogador. */
    static void say(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable("boss.chrono_bubble.line", Component.translatable("entity.chrono_bubble.grimoire_demon"),
                Component.translatable("boss.chrono_bubble." + key).withStyle(ChatFormatting.ITALIC)).withStyle(ChatFormatting.DARK_RED));
    }
}
