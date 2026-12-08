package com.ropeextra;

import com.imd4rken.ropemod.game.RopeSavedData;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * /ropeextra camera auto on|off
 * /ropeextra camera set pitch|roll|fov <valor>
 * /ropeextra camera on <jugadores>        /ropeextra camera off <jugadores>
 * /ropeextra bridge start <region>        /ropeextra bridge stop
 * /ropeextra queue <region> <max>         (0 = sin cola)
 */
public class ExtraCommands {

    private static final SuggestionProvider<CommandSourceStack> REGIONS = (c, b) -> {
        RopeSavedData d = RopeSavedData.get(c.getSource().getServer());
        for (Object k : d.regions.keySet()) b.suggest((String) k);
        return b.buildFuture();
    };

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("ropeextra")
            .requires(s -> s.hasPermission(2));

        // ---- cámara ----
        root.then(Commands.literal("camera")
            .then(Commands.literal("auto")
                .then(Commands.literal("on").executes(c -> setAuto(c.getSource(), true)))
                .then(Commands.literal("off").executes(c -> setAuto(c.getSource(), false))))
            .then(Commands.literal("set")
                .then(Commands.literal("pitch").then(Commands.argument("v", FloatArgumentType.floatArg(-90, 90))
                    .executes(c -> setCfg(c.getSource(), "pitch", FloatArgumentType.getFloat(c, "v")))))
                .then(Commands.literal("roll").then(Commands.argument("v", FloatArgumentType.floatArg(-45, 45))
                    .executes(c -> setCfg(c.getSource(), "roll", FloatArgumentType.getFloat(c, "v")))))
                .then(Commands.literal("fov").then(Commands.argument("v", FloatArgumentType.floatArg(30, 130))
                    .executes(c -> setCfg(c.getSource(), "fov", FloatArgumentType.getFloat(c, "v"))))))
            .then(Commands.literal("on").then(Commands.argument("targets", EntityArgument.players())
                .executes(c -> manualCam(c.getSource(), EntityArgument.getPlayers(c, "targets"), true))))
            .then(Commands.literal("off").then(Commands.argument("targets", EntityArgument.players())
                .executes(c -> manualCam(c.getSource(), EntityArgument.getPlayers(c, "targets"), false)))));

        // ---- puente ----
        root.then(Commands.literal("bridge")
            .then(Commands.literal("start").then(Commands.argument("region", StringArgumentType.word())
                .suggests(REGIONS).executes(c -> {
                    String name = StringArgumentType.getString(c, "region");
                    RopeSavedData d = RopeSavedData.get(c.getSource().getServer());
                    if (!d.regions.containsKey(name)) {
                        c.getSource().sendFailure(Component.literal("Esa región no existe."));
                        return 0;
                    }
                    ServerLogic.bridgeRegion = name;
                    msg(c.getSource(), "Puente activado para todos (región '" + name + "').");
                    return 1;
                })))
            .then(Commands.literal("stop").executes(c -> {
                ServerLogic.bridgeRegion = null;
                msg(c.getSource(), "Puente desactivado.");
                return 1;
            })));

        // ---- cola ----
        root.then(Commands.literal("queue")
            .then(Commands.argument("region", StringArgumentType.word()).suggests(REGIONS)
                .then(Commands.argument("max", IntegerArgumentType.integer(0, 100)).executes(c -> {
                    String name = StringArgumentType.getString(c, "region");
                    int max = IntegerArgumentType.getInteger(c, "max");
                    RopeSavedData d = RopeSavedData.get(c.getSource().getServer());
                    if (!d.regions.containsKey(name)) {
                        c.getSource().sendFailure(Component.literal("Esa región no existe."));
                        return 0;
                    }
                    ExtraData cfg = ExtraData.get(c.getSource().getServer());
                    if (max == 0) cfg.queueMax.remove(name); else cfg.queueMax.put(name, max);
                    cfg.setDirty();
                    msg(c.getSource(), max == 0
                        ? "Cola desactivada en '" + name + "'."
                        : "Cola en '" + name + "': máximo " + max + " jugador(es) a la vez.");
                    return 1;
                }))));

        e.getDispatcher().register(root);
    }

    private static int setAuto(CommandSourceStack s, boolean on) {
        ExtraData cfg = ExtraData.get(s.getServer());
        cfg.cameraAuto = on;
        cfg.setDirty();
        msg(s, "Cámara automática: " + (on ? "ON" : "OFF") + ".");
        return 1;
    }

    private static int setCfg(CommandSourceStack s, String what, float v) {
        ExtraData cfg = ExtraData.get(s.getServer());
        switch (what) {
            case "pitch" -> cfg.pitch = v;
            case "roll" -> cfg.roll = v;
            default -> cfg.fov = v;
        }
        cfg.setDirty();
        msg(s, "Cámara " + what + " = " + v);
        return 1;
    }

    private static int manualCam(CommandSourceStack s, java.util.Collection<ServerPlayer> targets, boolean on) {
        ExtraData cfg = ExtraData.get(s.getServer());
        for (ServerPlayer p : targets) {
            float yaw = Math.round(p.getYRot() / 90f) * 90f;   // al múltiplo de 90° más cercano
            ServerLogic.sendCam(p, on, yaw, cfg);
        }
        msg(s, "Cámara " + (on ? "activada" : "desactivada") + " para " + targets.size() + " jugador(es).");
        return targets.size();
    }

    private static void msg(CommandSourceStack s, String t) {
        s.sendSuccess(() -> Component.literal(t), true);
    }
}
