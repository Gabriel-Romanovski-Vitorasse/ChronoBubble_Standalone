package com.gabriel.chronobubble.contract;

import com.gabriel.chronobubble.ChronoBubble;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.function.Supplier;

/** O demônio e os dados do contrato, registrados junto com os do mod. */
public final class ContractContent {
    /** Só existe dentro do grimório, posto pelo {@link GrimoireDuel}: não é salvo nem sai por comando. */
    public static final DeferredHolder<EntityType<?>, EntityType<GrimoireDemon>> GRIMOIRE_DEMON = ChronoBubble.ENTITIES.registerEntityType("grimoire_demon",
            GrimoireDemon::new, MobCategory.MISC, b -> b.sized(0.9F, 2.6F).eyeHeight(2.3F).fireImmune().noSave().noSummon().noLootTable().clientTrackingRange(8).updateInterval(1));
    public static final Supplier<AttachmentType<ContractState>> STATE = ChronoBubble.ATTACHMENTS.register("contract",
            () -> AttachmentType.builder(() -> ContractState.NONE).serialize(ContractState.CODEC).copyOnDeath().build());

    private ContractContent() {
    }

    /** Chamado no construtor do mod, antes dos registros (carrega esta classe). */
    public static void register(IEventBus gameBus) {
        GrimoireDuel.register(gameBus);
    }
}
