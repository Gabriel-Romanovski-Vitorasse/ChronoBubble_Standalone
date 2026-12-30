package com.gabriel.chronobubble;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Pacotes do mod. Os que vão para o cliente são tratados em {@code ClientSetup} (só existe no cliente).
 * Versão do protocolo: suba sempre que um pacote mudar de formato.
 */
public final class Payloads {
    public static final String VERSION = "34";

    private Payloads() {
    }

    /** Cliente -> servidor: a tecla do Mana Method foi apertada ou solta. */
    public record ManaKey(boolean down) implements CustomPacketPayload {
        public static final Type<ManaKey> TYPE = new Type<>(ChronoBubble.id("mana_key"));
        public static final StreamCodec<ByteBuf, ManaKey> CODEC = ByteBufCodecs.BOOL.map(ManaKey::new, ManaKey::down);

        @Override
        public Type<ManaKey> type() {
            return TYPE;
        }
    }

    /**
     * O círculo de runas de {@code owner}. {@code ticks}: escrevendo, há quanto tempo; pronto, quanto ainda dura; no
     * fim (lançado, quebrado ou sumido), a recarga. {@code times}: em que tick cada estágio se completa.
     */
    public record ManaCircle(int owner, int state, int place, int stage, int ticks, java.util.List<Integer> times) implements CustomPacketPayload {
        public static final int WRITING = 0, READY = 1, CAST = 2, BROKEN = 3, OFF = 4;
        public static final Type<ManaCircle> TYPE = new Type<>(ChronoBubble.id("mana_circle"));
        public static final StreamCodec<ByteBuf, ManaCircle> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ManaCircle::owner, ByteBufCodecs.VAR_INT, ManaCircle::state, ByteBufCodecs.VAR_INT, ManaCircle::place,
                ByteBufCodecs.VAR_INT, ManaCircle::stage, ByteBufCodecs.VAR_INT, ManaCircle::ticks,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(3)), ManaCircle::times, ManaCircle::new);

        @Override
        public Type<ManaCircle> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: a entidade ficou congelada por {@code ticks} (0 = acabou). */
    public record Stasis(int entityId, int ticks) implements CustomPacketPayload {
        public static final Type<Stasis> TYPE = new Type<>(ChronoBubble.id("stasis"));
        public static final StreamCodec<ByteBuf, Stasis> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Stasis::entityId, ByteBufCodecs.VAR_INT, Stasis::ticks, Stasis::new);

        @Override
        public Type<Stasis> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: um golpe atingiu a bolha vindo da direção (dx, dy, dz) a partir do centro. */
    public record Ripple(int entityId, float dx, float dy, float dz) implements CustomPacketPayload {
        public static final Type<Ripple> TYPE = new Type<>(ChronoBubble.id("ripple"));
        public static final StreamCodec<ByteBuf, Ripple> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Ripple::entityId, ByteBufCodecs.FLOAT, Ripple::dx, ByteBufCodecs.FLOAT, Ripple::dy,
                ByteBufCodecs.FLOAT, Ripple::dz, Ripple::new);

        @Override
        public Type<Ripple> type() {
            return TYPE;
        }
    }

    /** Magias e modificadores do pacote {@link Cast}. */
    public static final int STASIS = 0, STEAL = 1, HOP = 2, ZONE = 3, GRIGORA = 4;
    public static final int NORMAL = 0, SHIFT = 1, ALT = 2;

    /** Cliente -> servidor: a tecla de uma magia foi apertada, sozinha, com Shift ou com Alt. */
    public record Cast(int spell, int mode) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(ChronoBubble.id("cast"));
        public static final StreamCodec<ByteBuf, Cast> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cast::spell, ByteBufCodecs.VAR_INT, Cast::mode, Cast::new);

        @Override
        public Type<Cast> type() {
            return TYPE;
        }
    }

    /** Cliente -> servidor: soltar o sustentado de uma magia ({@code -1} = todos; ao desligar a combat bar). */
    public record Release(int spell) implements CustomPacketPayload {
        public static final Type<Release> TYPE = new Type<>(ChronoBubble.id("release"));
        public static final StreamCodec<ByteBuf, Release> CODEC = ByteBufCodecs.VAR_INT.map(Release::new, Release::spell);

        @Override
        public Type<Release> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: um sustentado do jogador come\u00e7ou ou acabou (acende o slot na combat bar). */
    public record Sustaining(int spell, boolean on) implements CustomPacketPayload {
        public static final Type<Sustaining> TYPE = new Type<>(ChronoBubble.id("sustaining"));
        public static final StreamCodec<ByteBuf, Sustaining> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sustaining::spell, ByteBufCodecs.BOOL, Sustaining::on, Sustaining::new);

        @Override
        public Type<Sustaining> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: a zona do tempo deste jogador ligou ou desligou. */
    public record Zone(int entityId, boolean on) implements CustomPacketPayload {
        public static final Type<Zone> TYPE = new Type<>(ChronoBubble.id("zone"));
        public static final StreamCodec<ByteBuf, Zone> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Zone::entityId, ByteBufCodecs.BOOL, Zone::on, Zone::new);

        @Override
        public Type<Zone> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: a espada {@code sword} da Antimagia saindo do Grimório Negro aberto na frente do jogador. */
    public record SwordDraw(int entityId, int sword) implements CustomPacketPayload {
        public static final Type<SwordDraw> TYPE = new Type<>(ChronoBubble.id("sword_draw"));
        public static final StreamCodec<ByteBuf, SwordDraw> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SwordDraw::entityId, ByteBufCodecs.VAR_INT, SwordDraw::sword, SwordDraw::new);

        @Override
        public Type<SwordDraw> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: círculo mágico de relógio no chão (modo dos ponteiros: 0 parados, 1 frente, 2 trás). */
    public record Clock(double x, double y, double z, float radius, int ticks, int mode, int follow) implements CustomPacketPayload {
        public static final Type<Clock> TYPE = new Type<>(ChronoBubble.id("clock"));
        public static final StreamCodec<ByteBuf, Clock> CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Clock::x, ByteBufCodecs.DOUBLE, Clock::y, ByteBufCodecs.DOUBLE, Clock::z,
                ByteBufCodecs.FLOAT, Clock::radius, ByteBufCodecs.VAR_INT, Clock::ticks, ByteBufCodecs.VAR_INT, Clock::mode,
                ByteBufCodecs.VAR_INT, Clock::follow, Clock::new);

        @Override
        public Type<Clock> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: a cúpula dourada da Chrono Anastasis (centro, raio e duração em ticks). */
    public record Anastasis(double x, double y, double z, float radius, int ticks) implements CustomPacketPayload {
        public static final Type<Anastasis> TYPE = new Type<>(ChronoBubble.id("anastasis"));
        public static final StreamCodec<ByteBuf, Anastasis> CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Anastasis::x, ByteBufCodecs.DOUBLE, Anastasis::y, ByteBufCodecs.DOUBLE, Anastasis::z,
                ByteBufCodecs.FLOAT, Anastasis::radius, ByteBufCodecs.VAR_INT, Anastasis::ticks, Anastasis::new);

        @Override
        public Type<Anastasis> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: bolha-fantasma do Time Hop, que se parte no lugar de onde o jogador saiu. */
    public record Ghost(double x, double y, double z, float radius) implements CustomPacketPayload {
        public static final Type<Ghost> TYPE = new Type<>(ChronoBubble.id("ghost"));
        public static final StreamCodec<ByteBuf, Ghost> CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Ghost::x, ByteBufCodecs.DOUBLE, Ghost::y, ByteBufCodecs.DOUBLE, Ghost::z,
                ByteBufCodecs.FLOAT, Ghost::radius, Ghost::new);

        @Override
        public Type<Ghost> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: Manto de Raios ({@code kind} 0) ou Campo Est\u00e1tico (1) de uma entidade ligou ou desligou. */
    /** De que bloco \u00e9 feito um Golem de Mat\u00e9ria (o cliente pinta o golem com a textura dele). */
    public record MatterBlock(int entityId, String block) implements CustomPacketPayload {
        public static final Type<MatterBlock> TYPE = new Type<>(ChronoBubble.id("matter_block"));
        public static final StreamCodec<ByteBuf, MatterBlock> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, MatterBlock::entityId, ByteBufCodecs.STRING_UTF8, MatterBlock::block, MatterBlock::new);

        @Override
        public Type<MatterBlock> type() {
            return TYPE;
        }
    }

    /** {@code stage}: o estágio do Mana Method com que ligou (o Campo Estático é desenhado do tamanho dele). */
    public record Aura(int entityId, int kind, boolean on, int stage) implements CustomPacketPayload {
        public Aura(int entityId, int kind, boolean on) {
            this(entityId, kind, on, 0);
        }

        public static final Type<Aura> TYPE = new Type<>(ChronoBubble.id("aura"));
        public static final StreamCodec<ByteBuf, Aura> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Aura::entityId, ByteBufCodecs.VAR_INT, Aura::kind, ByteBufCodecs.BOOL, Aura::on, ByteBufCodecs.VAR_INT, Aura::stage, Aura::new);

        @Override
        public Type<Aura> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: um jogador se disfar\u00e7ou de {@code mobType} (ex.: "minecraft:spider"); vazio = tirou o disfarce. */
    public record Disguise(int entityId, String mobType) implements CustomPacketPayload {
        public static final Type<Disguise> TYPE = new Type<>(ChronoBubble.id("disguise"));
        public static final StreamCodec<ByteBuf, Disguise> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Disguise::entityId, ByteBufCodecs.STRING_UTF8, Disguise::mobType, Disguise::new);

        @Override
        public Type<Disguise> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: um jogador virou sapo por {@code ticks} (0 = voltou ao normal). */
    public record FrogForm(int entityId, int ticks) implements CustomPacketPayload {
        public static final Type<FrogForm> TYPE = new Type<>(ChronoBubble.id("frog_form"));
        public static final StreamCodec<ByteBuf, FrogForm> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, FrogForm::entityId, ByteBufCodecs.VAR_INT, FrogForm::ticks, FrogForm::new);

        @Override
        public Type<FrogForm> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: um raio desenhado de {@code from} at\u00e9 {@code to} (Descarga, cadeia, rastro do dash). */
    /** Cliente -> servidor: a tecla de uma magia foi solta (magias de "segurar e soltar", como a lan\u00e7a de luz). */
    /** Shift no ar na Forma de Luz: come\u00e7a a planar como de elytra (cliente -> servidor). */
    public record LightGlide(boolean on) implements CustomPacketPayload {
        public static final Type<LightGlide> TYPE = new Type<>(ChronoBubble.id("light_glide"));
        public static final StreamCodec<ByteBuf, LightGlide> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, LightGlide::on, LightGlide::new);

        @Override
        public Type<LightGlide> type() {
            return TYPE;
        }
    }

    /** Menu dos pontos marcados → servidor: marcar aqui, escolher ou apagar ({@link SpatialMarks}). */
    public record SpatialMarkAction(int action, int index) implements CustomPacketPayload {
        public static final Type<SpatialMarkAction> TYPE = new Type<>(ChronoBubble.id("spatial_mark_action"));
        public static final StreamCodec<ByteBuf, SpatialMarkAction> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SpatialMarkAction::action, ByteBufCodecs.VAR_INT, SpatialMarkAction::index, SpatialMarkAction::new);

        @Override
        public Type<SpatialMarkAction> type() {
            return TYPE;
        }
    }

    public record KeyUp(int spell) implements CustomPacketPayload {
        public static final Type<KeyUp> TYPE = new Type<>(ChronoBubble.id("key_up"));
        public static final StreamCodec<ByteBuf, KeyUp> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, KeyUp::spell, KeyUp::new);

        @Override
        public Type<KeyUp> type() {
            return TYPE;
        }
    }

    /** Efeito grande da magia da luz (Sino de Luz, aviso e impacto do Pilar). Sino com {@code ticks} 0 = quebrar. */
    /** Efeito da magia da Estrela no cliente: estrela nova, estrela apagada, feixe, Estrela Cadente ou limpar tudo. */
    /** A cada 2 s: as estrelas que existem de verdade na dimens\u00e3o (o cliente apaga as que sobrarem) e os n\u00fameros do HUD. */
    public record StarSync(java.util.List<Integer> ids, int placed, int max, int orbit) implements CustomPacketPayload {
        public static final Type<StarSync> TYPE = new Type<>(ChronoBubble.id("star_sync"));
        public static final StreamCodec<ByteBuf, StarSync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), StarSync::ids, ByteBufCodecs.VAR_INT, StarSync::placed,
                ByteBufCodecs.VAR_INT, StarSync::max, ByteBufCodecs.INT, StarSync::orbit, StarSync::new);

        @Override
        public Type<StarSync> type() {
            return TYPE;
        }
    }

    public record StarFx(int kind, int id, int owner, net.minecraft.world.phys.Vec3 a, net.minecraft.world.phys.Vec3 b, int color, int ticks)
            implements CustomPacketPayload {
        public static final Type<StarFx> TYPE = new Type<>(ChronoBubble.id("star_fx"));
        public static final StreamCodec<ByteBuf, StarFx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, StarFx::kind, ByteBufCodecs.VAR_INT, StarFx::id, ByteBufCodecs.VAR_INT, StarFx::owner,
                net.minecraft.world.phys.Vec3.STREAM_CODEC, StarFx::a, net.minecraft.world.phys.Vec3.STREAM_CODEC, StarFx::b,
                ByteBufCodecs.INT, StarFx::color, ByteBufCodecs.VAR_INT, StarFx::ticks, StarFx::new);

        @Override
        public Type<StarFx> type() {
            return TYPE;
        }
    }

    /** Fragmentos de Espaço de um mago (para o HUD e a órbita). */
    public record SpatialFragments(int entity, int count, int max) implements CustomPacketPayload {
        public static final Type<SpatialFragments> TYPE = new Type<>(ChronoBubble.id("spatial_fragments"));
        public static final StreamCodec<ByteBuf, SpatialFragments> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SpatialFragments::entity, ByteBufCodecs.VAR_INT, SpatialFragments::count,
                ByteBufCodecs.VAR_INT, SpatialFragments::max, SpatialFragments::new);

        @Override
        public Type<SpatialFragments> type() {
            return TYPE;
        }
    }

    /**
     * Efeito da Magia Espacial: {@link #CUT} (corte de a até b), {@link #STEP} (passo de a até b) ou {@link #SEAM}
     * (um bloco apagado voltando em a). {@code owner} é o id da entidade de quem lançou (-1 se nenhuma).
     */
    public record SpatialFx(int kind, int owner, net.minecraft.world.phys.Vec3 a, net.minecraft.world.phys.Vec3 b, int ticks)
            implements CustomPacketPayload {
        public static final int CUT = 0, STEP = 1, SEAM = 2, TENSION = 3, MARK = 4, BITE = 5, PRISON = 8, PRISON_BREAK = 9, BARRIER = 10, BARRIER_OFF = 11, DISSIPATE = 12, PORTAL = 13, PORTAL_CLOSE = 14, CLASH = 15,
                CRACK_BURST = 16, BARRIER_HIT = 17, PRISON_CRUSH = 18;
        public static final Type<SpatialFx> TYPE = new Type<>(ChronoBubble.id("spatial_fx"));
        public static final StreamCodec<ByteBuf, SpatialFx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SpatialFx::kind, ByteBufCodecs.INT, SpatialFx::owner,
                net.minecraft.world.phys.Vec3.STREAM_CODEC, SpatialFx::a, net.minecraft.world.phys.Vec3.STREAM_CODEC, SpatialFx::b,
                ByteBufCodecs.VAR_INT, SpatialFx::ticks, SpatialFx::new);

        @Override
        public Type<SpatialFx> type() {
            return TYPE;
        }
    }

    /** Uma caixa do Sacrifício do Cubo: a tensão ou o estalo; o cliente desenha a caixa, sem lista de blocos. */
    public record SpatialBox(int kind, int owner, net.minecraft.world.phys.Vec3 origin, net.minecraft.world.phys.Vec3 dir, float width, float height,
                             float length, int ticks) implements CustomPacketPayload {
        public static final int TENSION = 0, SNAP = 1;
        public static final Type<SpatialBox> TYPE = new Type<>(ChronoBubble.id("spatial_box"));
        public static final StreamCodec<ByteBuf, SpatialBox> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SpatialBox::kind, ByteBufCodecs.INT, SpatialBox::owner,
                net.minecraft.world.phys.Vec3.STREAM_CODEC, SpatialBox::origin, net.minecraft.world.phys.Vec3.STREAM_CODEC, SpatialBox::dir,
                ByteBufCodecs.FLOAT, SpatialBox::width, ByteBufCodecs.FLOAT, SpatialBox::height, ByteBufCodecs.FLOAT, SpatialBox::length,
                ByteBufCodecs.VAR_INT, SpatialBox::ticks, SpatialBox::new);

        @Override
        public Type<SpatialBox> type() {
            return TYPE;
        }
    }

    /**
     * A tela do Arquivista: a fala, a dica, se ele está numa biblioteca e o estado da masmorra ({@code path}: 3 bits das
     * pedras nos pedestais, 3 das que estão com o jogador, o Cavaleiro e o cofre), as páginas lidas e a que acabou de ser
     * lida (ou -1). {@code open} abre a tela; sem ele, só atualiza a que estiver aberta.
     */
    public record ArchivistState(int entity, boolean open, String line, String tip, boolean home, int path, int pages, int page) implements CustomPacketPayload {
        public static final Type<ArchivistState> TYPE = new Type<>(ChronoBubble.id("archivist_state"));
        public static final StreamCodec<ByteBuf, ArchivistState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ArchivistState::entity, ByteBufCodecs.BOOL, ArchivistState::open, ByteBufCodecs.STRING_UTF8, ArchivistState::line,
                ByteBufCodecs.STRING_UTF8, ArchivistState::tip, ByteBufCodecs.BOOL, ArchivistState::home, ByteBufCodecs.VAR_INT, ArchivistState::path,
                ByteBufCodecs.VAR_INT, ArchivistState::pages, ByteBufCodecs.VAR_INT, ArchivistState::page, ArchivistState::new);

        @Override
        public Type<ArchivistState> type() {
            return TYPE;
        }
    }

    /** Tela do Arquivista → servidor: uma troca ou leitura ({@link com.gabriel.chronobubble.dungeon.Archive}). */
    public record ArchivistAction(int entity, int action) implements CustomPacketPayload {
        public static final Type<ArchivistAction> TYPE = new Type<>(ChronoBubble.id("archivist_action"));
        public static final StreamCodec<ByteBuf, ArchivistAction> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ArchivistAction::entity, ByteBufCodecs.VAR_INT, ArchivistAction::action, ArchivistAction::new);

        @Override
        public Type<ArchivistAction> type() {
            return TYPE;
        }
    }

    /**
     * Avisos do Cavaleiro do Vazio e do desabamento da arena dele: onde ({@code at}, no chão), direção (na lâmina, quanto anda por tick), raio ou
     * alcance, meia largura (no leque, meio ângulo em graus; na fenda, o raio da explosão) e ticks até acertar.
     */
    public record KnightFx(int kind, net.minecraft.world.phys.Vec3 at, net.minecraft.world.phys.Vec3 dir, float radius, float width, int ticks)
            implements CustomPacketPayload {
        public static final int FAN = 0, LINE = 1, CIRCLE = 2, WAVE = 3, BLADE = 4, RIFT = 5, CUT = 6, RAIN = 7, CRACK = 8, CLEAR = 9, ROCK = 10,
                PETAL = 11, GUARD = 12, SWORD = 13;
        /** Somado ao tipo: o aviso é dos golpes de O Sem-Nome (vermelho). */
        public static final int RED = 32;
        public static final Type<KnightFx> TYPE = new Type<>(ChronoBubble.id("knight_fx"));
        public static final StreamCodec<ByteBuf, KnightFx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, KnightFx::kind, net.minecraft.world.phys.Vec3.STREAM_CODEC, KnightFx::at,
                net.minecraft.world.phys.Vec3.STREAM_CODEC, KnightFx::dir, ByteBufCodecs.FLOAT, KnightFx::radius,
                ByteBufCodecs.FLOAT, KnightFx::width, ByteBufCodecs.VAR_INT, KnightFx::ticks, KnightFx::new);

        @Override
        public Type<KnightFx> type() {
            return TYPE;
        }
    }

    /**
     * O Terço do Céu: {@code id} da entidade, o dono (id de entidade, para o orbe do Apagar o Mundo), centro, raio e
     * ticks que faltam (no {@code DELETE}, o raio do apagão e os ticks do orbe voando; no {@code STRIKE}, o centro é o lugar do soco e os
     * ticks são os do aviso, 0 = desfeito).
     */
    public record SpatialThird(int kind, int id, int owner, net.minecraft.world.phys.Vec3 center, float radius, int ticks)
            implements CustomPacketPayload {
        public static final int SUMMON = 0, MOVE = 1, STATE = 2, END = 3, DELETE = 4, ERASED = 5, STRIKE = 6;
        public static final Type<SpatialThird> TYPE = new Type<>(ChronoBubble.id("spatial_third"));
        public static final StreamCodec<ByteBuf, SpatialThird> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SpatialThird::kind, ByteBufCodecs.VAR_INT, SpatialThird::id, ByteBufCodecs.INT, SpatialThird::owner,
                net.minecraft.world.phys.Vec3.STREAM_CODEC, SpatialThird::center, ByteBufCodecs.FLOAT, SpatialThird::radius,
                ByteBufCodecs.VAR_INT, SpatialThird::ticks, SpatialThird::new);

        @Override
        public Type<SpatialThird> type() {
            return TYPE;
        }
    }

    /** As posições dos orbes de uma revoada (x, y, z por orbe; NaN = desfeito); lista vazia = a revoada acabou. */
    public record SpatialOrbs(int swarm, int owner, java.util.List<Float> xyz) implements CustomPacketPayload {
        public static final Type<SpatialOrbs> TYPE = new Type<>(ChronoBubble.id("spatial_orbs"));
        public static final StreamCodec<ByteBuf, SpatialOrbs> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SpatialOrbs::swarm, ByteBufCodecs.INT, SpatialOrbs::owner,
                ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list(384)), SpatialOrbs::xyz, SpatialOrbs::new);

        @Override
        public Type<SpatialOrbs> type() {
            return TYPE;
        }
    }

    /** Blocos apagados que voltaram neste tick (um pacote por lote, não um por bloco); posições do {@code BlockPos.asLong}. */
    public record SpatialSeams(java.util.List<Long> positions) implements CustomPacketPayload {
        public static final Type<SpatialSeams> TYPE = new Type<>(ChronoBubble.id("spatial_seams"));
        public static final StreamCodec<ByteBuf, SpatialSeams> CODEC = StreamCodec.composite(
                ByteBufCodecs.LONG.apply(ByteBufCodecs.list(512)), SpatialSeams::positions, SpatialSeams::new);

        @Override
        public Type<SpatialSeams> type() {
            return TYPE;
        }
    }

    public record LightFx(int kind, int id, net.minecraft.world.phys.Vec3 at, float radius, int ticks) implements CustomPacketPayload {
        public static final Type<LightFx> TYPE = new Type<>(ChronoBubble.id("light_fx"));
        public static final StreamCodec<ByteBuf, LightFx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, LightFx::kind, ByteBufCodecs.VAR_INT, LightFx::id, net.minecraft.world.phys.Vec3.STREAM_CODEC, LightFx::at,
                ByteBufCodecs.FLOAT, LightFx::radius, ByteBufCodecs.VAR_INT, LightFx::ticks, LightFx::new);

        @Override
        public Type<LightFx> type() {
            return TYPE;
        }
    }

    /**
     * Os efeitos do Relâmpago. O que cada campo leva, por {@code kind}:
     * WARN e STRIKE (o ponto no chão em {@code a} e {@code b}; no raio, {@code a} é o círculo do céu; {@code size} = raio do dano), BURN e HIT
     * (lugar e tamanho), STORM (de {@code a} a {@code b}), KERAUNOS (pés na saída e na chegada), NADARAS ({@code size} = idade, {@code b.x} = quantos
     * círculos), SHOT ({@code ticks} = qual círculo, {@code b} = o alvo), SALIM ({@code size} = há quanto tempo carrega, {@code b} = carga máxima em
     * ticks e raio da explosão), ORB (lugar, velocidade, raio; {@code ticks} 1 = Salim), ORB_BURST ({@code size} = raio da explosão), ORB_GONE,
     * STATIC ({@code size} 1 = a marca é de quem recebe). Em NADARAS, SALIM e STATIC, {@code ticks} 0 apaga.
     */
    public record LightningFx(int kind, int id, net.minecraft.world.phys.Vec3 a, net.minecraft.world.phys.Vec3 b, float size, int ticks) implements CustomPacketPayload {
        public static final int WARN = 0, STRIKE = 1, BURN = 2, STORM = 3, KERAUNOS = 4, NADARAS = 5, SHOT = 6, SALIM = 7, ORB = 8, ORB_BURST = 9,
                ORB_GONE = 10, STATIC = 11, HIT = 12;
        public static final Type<LightningFx> TYPE = new Type<>(ChronoBubble.id("lightning_fx"));
        public static final StreamCodec<ByteBuf, LightningFx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, LightningFx::kind, ByteBufCodecs.VAR_INT, LightningFx::id, net.minecraft.world.phys.Vec3.STREAM_CODEC, LightningFx::a,
                net.minecraft.world.phys.Vec3.STREAM_CODEC, LightningFx::b, ByteBufCodecs.FLOAT, LightningFx::size, ByteBufCodecs.VAR_INT, LightningFx::ticks,
                LightningFx::new);

        @Override
        public Type<LightningFx> type() {
            return TYPE;
        }
    }

    public record Bolt(net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to, int seed, float width) implements CustomPacketPayload {
        public static final Type<Bolt> TYPE = new Type<>(ChronoBubble.id("bolt"));
        public static final StreamCodec<ByteBuf, Bolt> CODEC = StreamCodec.composite(
                net.minecraft.world.phys.Vec3.STREAM_CODEC, Bolt::from, net.minecraft.world.phys.Vec3.STREAM_CODEC, Bolt::to,
                ByteBufCodecs.VAR_INT, Bolt::seed, ByteBufCodecs.FLOAT, Bolt::width, Bolt::new);

        @Override
        public Type<Bolt> type() {
            return TYPE;
        }
    }

    /** Servidor -> cliente: uma magia entrou em recarga por {@code ticks} (para a combat bar). */
    public record Cooldown(int spell, int ticks) implements CustomPacketPayload {
        public static final Type<Cooldown> TYPE = new Type<>(ChronoBubble.id("cooldown"));
        public static final StreamCodec<ByteBuf, Cooldown> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cooldown::spell, ByteBufCodecs.VAR_INT, Cooldown::ticks, Cooldown::new);

        @Override
        public Type<Cooldown> type() {
            return TYPE;
        }
    }

    /** Avisa o pr\u00f3prio jogador de que uma magia entrou em recarga. */
    static void cooldown(ServerPlayer p, int spell, int ticks) {
        if (ticks > 0) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new Cooldown(spell, ticks));
    }

    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar(VERSION);
        r.playToClient(Stasis.TYPE, Stasis.CODEC);
        r.playToClient(Ripple.TYPE, Ripple.CODEC);
        r.playToServer(Cast.TYPE, Cast.CODEC, Payloads::onCast);
        r.playToServer(SpatialMarkAction.TYPE, SpatialMarkAction.CODEC, (a, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) SpatialMarks.action(p, a.action(), a.index());
        }));
        r.playToServer(ManaKey.TYPE, ManaKey.CODEC, (k, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) ManaCircles.key(p, k.down());
        }));
        r.playToClient(ManaCircle.TYPE, ManaCircle.CODEC);
        r.playToServer(KeyUp.TYPE, KeyUp.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && MagicSchools.of(sp) instanceof MagicSchool school) school.onRelease(sp, p.spell());
        }));
        r.playToServer(LightGlide.TYPE, LightGlide.CODEC, (g, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && g.on() && !MagicCut.blocks(sp)) LightGliding.startGlide(sp);
        }));
        r.playToServer(Release.TYPE, Release.CODEC, (h, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) Sustain.stop(p, h.spell());
        }));
        r.playToClient(Sustaining.TYPE, Sustaining.CODEC);
        r.playToClient(Zone.TYPE, Zone.CODEC);
        r.playToClient(Ghost.TYPE, Ghost.CODEC);
        r.playToClient(Anastasis.TYPE, Anastasis.CODEC);
        r.playToClient(Clock.TYPE, Clock.CODEC);
        r.playToClient(SwordDraw.TYPE, SwordDraw.CODEC);
        r.playToClient(Bolt.TYPE, Bolt.CODEC);
        r.playToClient(LightningFx.TYPE, LightningFx.CODEC);
        r.playToClient(LightFx.TYPE, LightFx.CODEC);
        r.playToClient(Aura.TYPE, Aura.CODEC);
        r.playToClient(MatterBlock.TYPE, MatterBlock.CODEC);
        r.playToClient(StarFx.TYPE, StarFx.CODEC);
        r.playToClient(StarSync.TYPE, StarSync.CODEC);
        r.playToClient(SpatialFragments.TYPE, SpatialFragments.CODEC);
        r.playToClient(SpatialFx.TYPE, SpatialFx.CODEC);
        r.playToClient(SpatialSeams.TYPE, SpatialSeams.CODEC);
        r.playToClient(SpatialOrbs.TYPE, SpatialOrbs.CODEC);
        r.playToClient(SpatialThird.TYPE, SpatialThird.CODEC);
        r.playToClient(SpatialBox.TYPE, SpatialBox.CODEC);
        r.playToClient(KnightFx.TYPE, KnightFx.CODEC);
        r.playToClient(ArchivistState.TYPE, ArchivistState.CODEC);
        r.playToServer(ArchivistAction.TYPE, ArchivistAction.CODEC, (a, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) com.gabriel.chronobubble.dungeon.Archive.action(p, a.entity(), a.action());
        }));
        r.playToClient(FrogForm.TYPE, FrogForm.CODEC);
        r.playToClient(Disguise.TYPE, Disguise.CODEC);
        r.playToClient(Cooldown.TYPE, Cooldown.CODEC);
    }

    private static void onCast(Cast cast, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            if (p.hasEffect(ChronoBubble.FROG_FORM)) {
                p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("msg.chrono_bubble.frog_no_magic")
                        .withStyle(net.minecraft.ChatFormatting.GREEN));
                return;
            }
            if (MagicCut.blocks(p)) return;
            MagicSchool school = MagicSchools.of(p);
            if (school == null) {
                p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("msg.chrono_bubble.not_awakened")
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
                return;
            }
            school.onCast(p, cast.spell(), cast.mode());
        });
    }
}
