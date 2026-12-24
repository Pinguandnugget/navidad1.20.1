package com.navidad;

import com.navidad.client.ElfoCine;
import com.navidad.client.KrampusHud;
import com.navidad.client.NoticeHud;
import com.navidad.client.SkyShow;
import com.navidad.client.TotemClient;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.navidad.client.AdminScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public class Net {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(NavidadMod.ID, "main"), () -> "10", "10"::equals, "10"::equals);

    /** tick < 0 apaga el show. */
    public record Show(BlockPos center, int tick) {
        void encode(FriendlyByteBuf b) {
            b.writeBlockPos(center);
            b.writeInt(tick);
        }

        static Show decode(FriendlyByteBuf b) {
            return new Show(b.readBlockPos(), b.readInt());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SkyShow.receive(center, tick)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Empieza (true) o corta (false) la presentacion del elfo. */
    public record Cine(boolean on) {
        void encode(FriendlyByteBuf b) {
            b.writeBoolean(on);
        }

        static Cine decode(FriendlyByteBuf b) {
            return new Cine(b.readBoolean());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                if (on) ElfoCine.start();
                else ElfoCine.stop();
            }));
            ctx.get().setPacketHandled(true);
        }
    }

    /** El cliente pide abrir el menu (tecla). */
    public record Ask() {
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p == null) return;
                if (p.hasPermissions(2)) openMenu(p);
                else p.sendSystemMessage(Component.literal("Solo los administradores pueden abrir este menú"));
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor a cliente: abre el menu con la configuracion actual. */
    public record Menu(CompoundTag config) {
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> AdminScreen.open(config)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Cliente a servidor: boton Aceptar. */
    public record Save(CompoundTag config) {
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null && p.hasPermissions(2) && config != null) EventManager.applyConfig(p, config);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public static void openMenu(ServerPlayer p) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Menu(EventData.get(p.server).configTag()));
    }

    public static void ask() {
        CHANNEL.sendToServer(new Ask());
    }

    public static void save(CompoundTag config) {
        CHANNEL.sendToServer(new Save(config));
    }

    /** Un jugador popeo un totem navideño. */
    public record Pop(int entityId, ItemStack totem) {
        void encode(FriendlyByteBuf b) {
            b.writeInt(entityId);
            b.writeItem(totem);
        }

        static Pop decode(FriendlyByteBuf b) {
            return new Pop(b.readInt(), b.readItem());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TotemClient.pop(entityId, totem)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Totems de proteccion que le quedan al jugador. */
    public record Shields(int count, String owner, boolean fresh) {
        void encode(FriendlyByteBuf b) {
            b.writeInt(count);
            b.writeUtf(owner);
            b.writeBoolean(fresh);
        }

        static Shields decode(FriendlyByteBuf b) {
            return new Shields(b.readInt(), b.readUtf(), b.readBoolean());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TotemClient.shields(count, owner, fresh)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Si debe sonar la musica de Krampus. El servidor lo repite cada segundo mientras viva. */
    public record Music(boolean on) {
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> KrampusHud.music(on)));
            ctx.get().setPacketHandled(true);
        }
    }

    public static void sendMusic(ServerLevel level, boolean on) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension), new Music(on));
    }

    /** Cliente (menu) a servidor: enviar un aviso a todos. */
    public record SendNotice(int type, String title, String text) {
        void encode(FriendlyByteBuf b) {
            b.writeVarInt(type);
            b.writeUtf(title, NoticeType.MAX_TITLE);
            b.writeUtf(text, NoticeType.MAX_TEXT);
        }

        static SendNotice decode(FriendlyByteBuf b) {
            return new SendNotice(b.readVarInt(), b.readUtf(NoticeType.MAX_TITLE), b.readUtf(NoticeType.MAX_TEXT));
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p == null || !p.hasPermissions(2) || title.isBlank() && text.isBlank()) return;
                CHANNEL.send(PacketDistributor.ALL.noArg(), new Notice(type, title, text));
                p.sendSystemMessage(Component.literal("Aviso enviado a todos").withStyle(ChatFormatting.GREEN));
            });
            ctx.get().setPacketHandled(true);
        }
    }

    /** Servidor a cliente: llega el regalo con el aviso. */
    public record Notice(int type, String title, String text) {
        void encode(FriendlyByteBuf b) {
            b.writeVarInt(type);
            b.writeUtf(title, NoticeType.MAX_TITLE);
            b.writeUtf(text, NoticeType.MAX_TEXT);
        }

        static Notice decode(FriendlyByteBuf b) {
            return new Notice(b.readVarInt(), b.readUtf(NoticeType.MAX_TITLE), b.readUtf(NoticeType.MAX_TEXT));
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> NoticeHud.add(NoticeType.byId(type), title, text)));
            ctx.get().setPacketHandled(true);
        }
    }

    public static void sendNotice(NoticeType type, String title, String text) {
        CHANNEL.sendToServer(new SendNotice(type.ordinal(), title, text));
    }

    public static void register() {
        CHANNEL.registerMessage(8, SendNotice.class, SendNotice::encode, SendNotice::decode, SendNotice::handle);
        CHANNEL.registerMessage(9, Notice.class, Notice::encode, Notice::decode, Notice::handle);
        CHANNEL.registerMessage(7, Music.class, (m, b) -> b.writeBoolean(m.on()), b -> new Music(b.readBoolean()), Music::handle);
        CHANNEL.registerMessage(5, Pop.class, Pop::encode, Pop::decode, Pop::handle);
        CHANNEL.registerMessage(6, Shields.class, Shields::encode, Shields::decode, Shields::handle);
        CHANNEL.registerMessage(1, Ask.class, (m, b) -> {}, b -> new Ask(), Ask::handle);
        CHANNEL.registerMessage(2, Menu.class, (m, b) -> b.writeNbt(m.config()), b -> new Menu(b.readNbt()), Menu::handle);
        CHANNEL.registerMessage(3, Save.class, (m, b) -> b.writeNbt(m.config()), b -> new Save(b.readNbt()), Save::handle);
        CHANNEL.registerMessage(0, Show.class, Show::encode, Show::decode, Show::handle);
        CHANNEL.registerMessage(4, Cine.class, Cine::encode, Cine::decode, Cine::handle);
    }

    public static void sendCine(ServerPlayer player, boolean on) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Cine(on));
    }

    public static void sendTotemPop(ServerPlayer player, ItemStack totem) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new Pop(player.getId(), totem));
    }

    public static void sendShields(ServerPlayer player, int count, String owner, boolean fresh) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Shields(count, owner, fresh));
    }

    public static void sendShow(ServerLevel level, BlockPos center, int tick) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension), new Show(center, tick));
    }
}
