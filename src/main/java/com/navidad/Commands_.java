package com.navidad;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
                .then(literal("show").executes(c -> run(c, "Show iniciado", (l, d) -> {
                    if (d.phase == EventData.IDLE) d.center = BlockPos.containing(c.getSource().getPosition());
                    EventManager.startShow(l);
                })))
                .then(literal("reiniciar_tickets").executes(c -> run(c, "Tickets reiniciados", (l, d) -> {
                    d.givenN = false;
                    d.givenZ = false;
                    l.players().forEach(p -> p.removeTag("nav_con_ticket"));
                })))
                .then(literal("config")
                        .then(literal("duracion").then(argument("min", IntegerArgumentType.integer(20, 600)).executes(c ->
                                run(c, "Duración guardada", (l, d) -> d.durationMin = IntegerArgumentType.getInteger(c, "min")))))
                        .then(literal("intervalo").then(argument("min", IntegerArgumentType.integer(1, 60)).executes(c ->
                                run(c, "Intervalo guardado", (l, d) -> d.intervalMin = IntegerArgumentType.getInteger(c, "min")))))
                        .then(literal("regalos").then(argument("n", IntegerArgumentType.integer(1, 40)).executes(c ->
                                run(c, "Cantidad guardada", (l, d) -> d.giftsPerWave = IntegerArgumentType.getInteger(c, "n")))))
                        .then(literal("radio").then(argument("r", IntegerArgumentType.integer(5, 48)).executes(c ->
                                run(c, "Radio guardado", (l, d) -> d.radius = IntegerArgumentType.getInteger(c, "r")))))
                        .then(literal("jefes_en_regalos").then(argument("si", BoolArgumentType.bool()).executes(c ->
                                run(c, "Guardado", (l, d) -> d.bossMobs = BoolArgumentType.getBool(c, "si")))))));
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
