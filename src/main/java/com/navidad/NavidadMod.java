package com.navidad;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

@Mod(NavidadMod.ID)
public class NavidadMod {
    public static final String ID = "navidad";
    /** El indice 6 es el regalo dorado. */
    public static final String[] GIFT_NAMES = {"regalo_grande", "regalo_mediano", "regalo_verde",
            "regalo_pequeno", "regalo_alargado", "regalo_redondo", "regalo_dorado"};
    public static final int GOLDEN = 6;

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);

    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ID);
    public static final RegistryObject<MobEffect> MALDICION = EFFECTS.register("maldicion", CurseEffect::new);

    public static final RegistryObject<Item> ESTRELLA = item("estrella_navidad");
    public static final RegistryObject<Item> COPO = item("copo_nieve");
    public static final RegistryObject<Item> TICKET_N = item("ticket_n");
    public static final RegistryObject<Item> TICKET_Z = item("ticket_z");

    /** Bloques usados solo como modelo visual de la entidad regalo. */
    public static final List<RegistryObject<Block>> GIFT_BLOCKS = new ArrayList<>();
    static {
        for (String name : GIFT_NAMES) {
            GIFT_BLOCKS.add(BLOCKS.register(name, () -> new Block(BlockBehaviour.Properties.of().noOcclusion())));
        }
    }

    public static final RegistryObject<EntityType<GiftEntity>> GIFT = ENTITIES.register("regalo",
            () -> EntityType.Builder.<GiftEntity>of(GiftEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).clientTrackingRange(10).build("regalo"));
    public static final RegistryObject<EntityType<Krampus>> KRAMPUS = ENTITIES.register("krampus",
            () -> EntityType.Builder.<Krampus>of(Krampus::new, MobCategory.MONSTER)
                    .sized(1.5F, 3.5F).clientTrackingRange(12).fireImmune().build("krampus"));

    public static final RegistryObject<EntityType<DuendeMalo>> DUENDE_MALO = ENTITIES.register("duende_malo",
            () -> EntityType.Builder.<DuendeMalo>of(DuendeMalo::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.1F).clientTrackingRange(8).build("duende_malo"));
    public static final RegistryObject<EntityType<NpcEntity>> DUENDE_BUENO = npc("duende_bueno", 1.1F);
    public static final RegistryObject<EntityType<NpcEntity>> MERCADER = npc("mercader", 1.1F);

    private static RegistryObject<EntityType<NpcEntity>> npc(String name, float height) {
        return ENTITIES.register(name, () -> EntityType.Builder.<NpcEntity>of(NpcEntity::new, MobCategory.MISC)
                .sized(0.6F, height).clientTrackingRange(8).build(name));
    }

    private static RegistryObject<Item> item(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    }

    public NavidadMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        EFFECTS.register(bus);
        Totems.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(KRAMPUS.get(), Krampus.createAttributes().build());
            e.put(DUENDE_MALO.get(), DuendeMalo.attributes().build());
            e.put(DUENDE_BUENO.get(), PathfinderMob.createMobAttributes().build());
            e.put(MERCADER.get(), PathfinderMob.createMobAttributes().build());
        });
        Net.register();
        MinecraftForge.EVENT_BUS.register(EventManager.class);
        MinecraftForge.EVENT_BUS.register(Commands_.class);
        MinecraftForge.EVENT_BUS.register(CineGuard.class);
        MinecraftForge.EVENT_BUS.register(KrampusGuard.class);
        MinecraftForge.EVENT_BUS.register(Totems.class);
        MinecraftForge.EVENT_BUS.register(GiftHouses.class);
    }
}
