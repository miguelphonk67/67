package com.ropeextra;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = RopeExtra.MODID, value = Dist.CLIENT)
public class ClientExtra {

    // ======================= CÁMARA =======================
    private static boolean camOn = false;
    private static float camYaw = 0f, camPitch = 25f, camRoll = 6f, camFov = 90f;
    private static CameraType prevCamera = CameraType.FIRST_PERSON;

    public static void onCamera(boolean on, float yaw, float pitch, float roll, float fov) {
        camYaw = yaw; camPitch = pitch; camRoll = roll; camFov = fov;
        Minecraft mc = Minecraft.getInstance();
        if (on && !camOn) {
            prevCamera = mc.options.getCameraType();
            camOn = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else if (!on && camOn) {
            camOn = false;
            mc.options.setCameraType(prevCamera);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (!camOn) return;
        Minecraft mc = Minecraft.getInstance();
        if (e.phase == TickEvent.Phase.START) {
            // Bloquea la acción de cambiar cámara (F5), esté en la tecla que esté:
            // se "gastan" los clics de esa acción antes de que Minecraft los procese.
            while (mc.options.keyTogglePerspective.consumeClick()) { }
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK)
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else {
            LocalPlayer p = mc.player;
            if (p == null) return;
            p.setYRot(camYaw);   p.yRotO = camYaw;
            p.setXRot(camPitch); p.xRotO = camPitch;
            p.yHeadRot = camYaw; p.yHeadRotO = camYaw; p.yBodyRot = camYaw;
        }
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        if (!camOn) return;
        e.setYaw(camYaw);
        e.setPitch(camPitch);
        e.setRoll(camRoll);          // el "ladeo" de la cámara
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (!camOn) return;
        e.setFOV(camFov);            // más panorámico
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        camOn = false;
        bridgeActive = false;
        PROGRESS.clear();
    }

    // ======================= PUENTE =======================
    // Textura: assets/ropeextra/textures/hud/bridge.png (240x24). Se puede cambiar con un resource pack
    // o editando el png; las cabezas se dibujan aparte, encima, así que no se ven afectadas.
    private static final ResourceLocation BRIDGE_TEX = new ResourceLocation("ropeextra:textures/hud/bridge.png");
    private static final int TEX_W = 240, TEX_H = 24;
    private static final int DECK_X0 = 14, DECK_X1 = 226;   // dónde empieza y termina el recorrido dentro de la textura
    private static final int FACE = 10, FACE_Y = 5;         // tamaño de cabeza y altura dentro de la textura
    private static final int BRIDGE_Y = 2;                  // separación desde arriba de la pantalla

    private static boolean bridgeActive = false;
    private static final Map<UUID, Float> PROGRESS = new ConcurrentHashMap<>();

    public static void onBridge(boolean active, Map<UUID, Float> m) {
        bridgeActive = active;
        PROGRESS.clear();
        if (active) PROGRESS.putAll(m);
    }

    @SubscribeEvent
    public static void bridge(RenderGuiOverlayEvent.Post e) {
        if (!bridgeActive) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null || mc.options.hideGui) return;

        GuiGraphics g = e.getGuiGraphics();
        int x0 = (g.guiWidth() - TEX_W) / 2;
        int y0 = BRIDGE_Y;

        g.blit(BRIDGE_TEX, x0, y0, 0f, 0f, TEX_W, TEX_H, TEX_W, TEX_H);   // el puente (textura)

        UUID me = mc.player.getUUID();
        for (Map.Entry<UUID, Float> en : PROGRESS.entrySet()) {
            if (!en.getKey().equals(me)) drawFace(g, mc, en.getKey(), en.getValue(), x0, y0, false);
        }
        Float mine = PROGRESS.get(me);
        if (mine != null) drawFace(g, mc, me, mine, x0, y0, true);          // tú, al final (encima)
    }

    private static void drawFace(GuiGraphics g, Minecraft mc, UUID id, float prog, int x0, int y0, boolean me) {
        PlayerInfo info = mc.getConnection().getPlayerInfo(id);
        if (info == null) return;
        prog = Math.max(0f, Math.min(1f, prog));
        int fx = x0 + DECK_X0 + Math.round(prog * (DECK_X1 - DECK_X0)) - FACE / 2;
        int fy = y0 + FACE_Y;
        if (me) g.fill(fx - 1, fy - 1, fx + FACE + 1, fy + FACE + 1, 0xFFFFFFFF);
        PlayerFaceRenderer.draw(g, info.getSkinLocation(), fx, fy, FACE);
    }
}
