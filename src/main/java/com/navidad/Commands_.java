package com.navidad;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.function.BiConsumer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public class Commands_ {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(literal("navidad").requires(s -> s.hasPermission(2))
                .then(literal("presentacion").executes(c -> cine(c, true))
                        .then(literal("detener").executes(c -> cine(c, false))))
                .then(literal("iniciar").executes(c -> run(c, "Evento iniciado", (l, d) ->
                        EventManager.start(l, BlockPos.containing(c.getSource().getPosition())))))
                .then(literal("detener").executes(c -> run(c, "Evento detenido", (l, d) -> EventManager.stop(l))))
                .then(literal("oleada").executes(c -> run(c, "Oleada", (l, d) -> {
                    if (d.phase == EventData.IDLE) d.center = BlockPos.containing(c.getSource().getPosition());
                    EventManager.wave(l, d);
                })))
                .then(literal("jefe").executes(c -> run(c, "Krampus invocado", (l, d) -> {
                    if (d.phase == EventData.IDLE) d.center = BlockPos.containing(c.getSource().getPosition());
                    EventManager.startBoss(l);
                })))
                .then(literal("presentacion_jefe").executes(c -> bossIntro(c, true))
                        .then(literal("detener").executes(c -> bossIntro(c, false))))
                .then(literal("habilidad")
                        .then(literal("dash").executes(c -> skill(c, Krampus.DASH)))
                        .then(literal("vara").executes(c -> skill(c, Krampus.CHARGE)))
                        .then(literal("morder").executes(c -> skill(c, Krampus.GRAB)))
                        .then(literal("invocar").executes(c -> skill(c, Krampus.SUMMON))))
                .then(literal("show").executes(c -> run(c, "Show iniciado", (l, d) -> {
                    if (d.phase == EventData.IDLE) d.center = BlockPos.containing(c.getSource().getPosition());
                    EventManager.startShow(l);
                })))
                .then(literal("reiniciar_tickets").executes(c -> run(c, "Tickets reiniciados", (l, d) -> {
                    d.givenN = false;
                    d.givenZ = false;
                    l.players().forEach(p -> p.removeTag("nav_con_ticket"));
                })))
                .then(literal("duende")
                        .then(literal("poner").executes(c -> place(c, NavidadMod.DUENDE_BUENO.get())))
                        .then(literal("quitar").executes(c -> remove(c, NavidadMod.DUENDE_BUENO.get()))))
                .then(literal("mercader")
                        .then(literal("poner").executes(c -> place(c, NavidadMod.MERCADER.get())))
                        .then(literal("quitar").executes(c -> remove(c, NavidadMod.MERCADER.get())))
                        .then(literal("editar").executes(c -> edit(c, 1))
                                .then(argument("pagina", IntegerArgumentType.integer(1, TradeEditor.PAGES))
                                        .executes(c -> edit(c, IntegerArgumentType.getInteger(c, "pagina"))))))
                .then(literal("menu").executes(c -> {
                    Net.openMenu(c.getSource().getPlayerOrException());
                    return 1;
                })));
    }

    /** Repite la presentacion del Krampus que haya; si no hay ninguno, lo invoca. */
    private static int bossIntro(CommandContext<CommandSourceStack> c, boolean on) {
        ServerLevel level = c.getSource().getServer().overworld();
        var found = level.getEntities(NavidadMod.KRAMPUS.get(), Krampus::isAlive);
        if (!on) {
            found.forEach(Krampus::stopIntro);
        } else if (found.isEmpty()) {
            run(c, "Krampus invocado", (l, d) -> {
                if (d.phase == EventData.IDLE) d.center = BlockPos.containing(c.getSource().getPosition());
                EventManager.startBoss(l);
            });
        } else {
            found.forEach(Krampus::startIntro);
        }
        return 1;
    }

    /** Obliga a todos los Krampus a usar una habilidad (para probar). */
    private static int skill(CommandContext<CommandSourceStack> c, int action) {
        int done = 0;
        for (Krampus k : c.getSource().getLevel().getEntities(NavidadMod.KRAMPUS.get(), e -> true)) {
            if (k.useAbility(action)) done++;
        }
        int n = done;
        c.getSource().sendSuccess(() -> Component.literal(n > 0 ? "Habilidad usada"
                : "No se pudo: no hay Krampus libre o no hay un jugador en supervivencia a su alcance"), false);
        return n;
    }

    private static int place(CommandContext<CommandSourceStack> c, EntityType<NpcEntity> type) {
        type.spawn(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()), MobSpawnType.COMMAND);
        c.getSource().sendSuccess(() -> Component.literal("Colocado"), true);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> c, EntityType<NpcEntity> type) {
        Vec3 here = c.getSource().getPosition();
        var found = c.getSource().getLevel().getEntities(type, e -> e.position().distanceTo(here) < 5);
        found.forEach(Entity::discard);
        int n = found.size();
        c.getSource().sendSuccess(() -> Component.literal("Quitados: " + n), true);
        return n;
    }

    private static int edit(CommandContext<CommandSourceStack> c, int page)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        TradeEditor.open(c.getSource().getPlayerOrException(), page - 1);
        return 1;
    }

    private static int cine(CommandContext<CommandSourceStack> c, boolean on) {
        for (ServerPlayer p : c.getSource().getServer().getPlayerList().getPlayers()) {
            if (on) CineGuard.protect(p);
            else CineGuard.release(p);
            Net.sendCine(p, on);
        }
        c.getSource().sendSuccess(() -> Component.literal(on ? "Presentación iniciada" : "Presentación detenida"), true);
        return 1;
    }

    private static int run(CommandContext<CommandSourceStack> c, String ok, BiConsumer<ServerLevel, EventData> action) {
        ServerLevel level = c.getSource().getServer().overworld();
        EventData data = EventData.get(level.getServer());
        action.accept(level, data);
        data.setDirty();
        c.getSource().sendSuccess(() -> Component.literal(ok), true);
        return 1;
    }
}
