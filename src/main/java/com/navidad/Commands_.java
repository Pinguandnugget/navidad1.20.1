package com.navidad;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
                .then(literal("duende")
                        .then(literal("poner").executes(c -> place(c, NavidadMod.DUENDE_BUENO.get())))
                        .then(literal("quitar").executes(c -> remove(c, NavidadMod.DUENDE_BUENO.get()))))
                .then(literal("mercader")
                        .then(literal("poner").executes(c -> place(c, NavidadMod.MERCADER.get())))
                        .then(literal("quitar").executes(c -> remove(c, NavidadMod.MERCADER.get())))
                        .then(literal("editar").executes(c -> edit(c, 1))
                                .then(argument("pagina", IntegerArgumentType.integer(1, TradeEditor.PAGES))
                                        .executes(c -> edit(c, IntegerArgumentType.getInteger(c, "pagina"))))))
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

    private static int run(CommandContext<CommandSourceStack> c, String ok, BiConsumer<ServerLevel, EventData> action) {
        ServerLevel level = c.getSource().getServer().overworld();
        EventData data = EventData.get(level.getServer());
        action.accept(level, data);
        data.setDirty();
        c.getSource().sendSuccess(() -> Component.literal(ok), true);
        return 1;
    }
}
