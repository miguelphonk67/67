package com.ropeextra;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Comandos (solo cliente):
 *   /ropeextra camera on [north|south|east|west]
 *   /ropeextra camera off
 *   /ropeextra camera auto on|off     (cámara automática al entrar/salir de una región)
 *   /ropeextra bridge on|off          (barra tipo puente con las skins)
 */
@Mod.EventBusSubscriber(modid = RopeExtra.MODID, value = Dist.CLIENT)
public class ClientExtra {

    public static final Map<UUID, Float> PROGRESS = new ConcurrentHashMap<>();

    private static boolean bridgeOn = true;
    private static boolean camOn = false;
    private static boolean camAuto = false;
    private static boolean autoOwned = false;   // la cámara la encendió el modo auto
    private static float camYaw = 0f;
    private static CameraType prevCamera = CameraType.FIRST_PERSON;
    private static final float CAM_PITCH = 22f;

    // ---------- datos del servidor ----------
    public static void onProgress(float yaw, Map<UUID, Float> m) {
        PROGRESS.clear();
        PROGRESS.putAll(m);
        if (!camAuto) return;
        if (!m.isEmpty()) {
            if (!camOn) setCam(true, yaw); else camYaw = yaw;
            autoOwned = true;
        } else if (autoOwned) {
            setCam(false, 0f);
            autoOwned = false;
        }
    }

    // ---------- comandos ----------
    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("ropeextra")
            .then(Commands.literal("camera")
                .then(Commands.literal("off").executes(c -> {
                    autoOwned = false;
                    setCam(false, 0f);
                    msg(c.getSource(), "Cámara normal.");
                    return 1;
                }))
                .then(Commands.literal("on")
                    .executes(c -> {
                        LocalPlayer p = Minecraft.getInstance().player;
                        float yaw = p != null ? Math.round(p.getYRot() / 90f) * 90f : 0f;
                        autoOwned = false;
                        setCam(true, yaw);
                        msg(c.getSource(), "Cámara de cuerda activada.");
                        return 1;
                    })
                    .then(Commands.argument("dir", StringArgumentType.word())
                        .suggests((c, b) -> {
                            for (String s : new String[]{"north", "south", "east", "west"}) b.suggest(s);
                            return b.buildFuture();
                        })
                        .executes(c -> {
                            Direction d = Direction.byName(StringArgumentType.getString(c, "dir"));
                            if (d == null || !d.getAxis().isHorizontal()) {
                                msg(c.getSource(), "Dirección inválida (north, south, east, west).");
                                return 0;
                            }
                            autoOwned = false;
                            setCam(true, d.toYRot());
                            msg(c.getSource(), "Cámara de cuerda activada.");
                            return 1;
                        })))
                .then(Commands.literal("auto")
                    .then(Commands.literal("on").executes(c -> {
                        camAuto = true;
                        msg(c.getSource(), "Cámara automática: ON.");
                        return 1;
                    }))
                    .then(Commands.literal("off").executes(c -> {
                        camAuto = false;
                        if (autoOwned) { setCam(false, 0f); autoOwned = false; }
                        msg(c.getSource(), "Cámara automática: OFF.");
                        return 1;
                    }))))
            .then(Commands.literal("bridge")
                .then(Commands.literal("on").executes(c -> {
                    bridgeOn = true;
                    msg(c.getSource(), "Barra puente: ON.");
                    return 1;
                }))
                .then(Commands.literal("off").executes(c -> {
                    bridgeOn = false;
                    msg(c.getSource(), "Barra puente: OFF.");
                    return 1;
                }))));
    }

    private static void msg(net.minecraft.commands.CommandSourceStack s, String t) {
        s.sendSuccess(() -> Component.literal(t), false);
    }

    // ---------- cámara ----------
    private static void setCam(boolean on, float yaw) {
        Minecraft mc = Minecraft.getInstance();
        if (on && !camOn) prevCamera = mc.options.getCameraType();
        camOn = on;
        camYaw = yaw;
        mc.options.setCameraType(on ? CameraType.THIRD_PERSON_BACK : prevCamera);
    }

    @SubscribeEvent
    public static void camTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !camOn) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        p.setYRot(camYaw);  p.yRotO = camYaw;
        p.setXRot(CAM_PITCH); p.xRotO = CAM_PITCH;
        p.yHeadRot = camYaw; p.yHeadRotO = camYaw; p.yBodyRot = camYaw;
    }

    // ---------- barra puente ----------
    private static final int BAR_W = 220, BAR_H = 4, FACE = 10;

    @SubscribeEvent
    public static void bridge(RenderGuiOverlayEvent.Post e) {
        if (!bridgeOn || PROGRESS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null || mc.options.hideGui) return;

        GuiGraphics g = e.getGuiGraphics();
        int x0 = (g.guiWidth() - BAR_W) / 2;
        int y = 22;

        g.fill(x0, y, x0 + BAR_W, y + BAR_H, 0xFF6B4A2B);                     // tablas
        g.fill(x0, y + BAR_H, x0 + BAR_W, y + BAR_H + 1, 0x80000000);          // sombra
        g.fill(x0 - 2, y - 4, x0, y + BAR_H + 5, 0xFF3A3A3A);                  // poste inicio
        g.fill(x0 + BAR_W, y - 4, x0 + BAR_W + 2, y + BAR_H + 5, 0xFF3A3A3A);  // poste meta

        UUID me = mc.player.getUUID();
        for (Map.Entry<UUID, Float> en : PROGRESS.entrySet()) {
            if (en.getKey().equals(me)) continue;       // yo lo dibujo al final, encima
            drawFace(g, mc, en.getKey(), en.getValue(), x0, y, false);
        }
        Float mine = PROGRESS.get(me);
        if (mine != null) drawFace(g, mc, me, mine, x0, y, true);
    }

    private static void drawFace(GuiGraphics g, Minecraft mc, UUID id, float prog, int x0, int y, boolean me) {
        PlayerInfo info = mc.getConnection().getPlayerInfo(id);
        if (info == null) return;
        prog = Math.max(0f, Math.min(1f, prog));
        int fx = x0 + Math.round(prog * BAR_W) - FACE / 2;
        int fy = y - FACE - 1 - (me ? 3 : 0);
        if (me) g.fill(fx - 1, fy - 1, fx + FACE + 1, fy + FACE + 1, 0xFFFFFFFF);
        PlayerFaceRenderer.draw(g, info.getSkinLocation(), fx, fy, FACE);
    }
}
