package com.ropeextra;

import com.imd4rken.ropemod.game.RopeGame;
import com.imd4rken.ropemod.game.RopeRegion;
import com.imd4rken.ropemod.game.RopeSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

/** Lógica del servidor: cola de la región, cámara automática y puente. */
public class ServerLogic {

    /** Región cuyo puente está activo para todos (null = apagado). Lo cambian los comandos. */
    public static volatile String bridgeRegion = null;
    private static boolean bridgeWasActive = false;

    private static final Set<UUID> CAM_AUTO = new HashSet<>();
    private static final Map<String, LinkedHashSet<UUID>> ADMITTED = new HashMap<>();
    private static final Map<String, LinkedHashSet<UUID>> QUEUE = new HashMap<>();
    private static final Map<String, UUID> NOTIFIED = new HashMap<>();
    private static final Map<String, Integer> NOTIFIED_AT = new HashMap<>();
    private static final Map<UUID, Vec3> SAFE = new HashMap<>();
    private static final Map<UUID, Integer> MSG_CD = new HashMap<>();

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        bridgeRegion = null; bridgeWasActive = false;
        CAM_AUTO.clear(); ADMITTED.clear(); QUEUE.clear(); NOTIFIED.clear();
        NOTIFIED_AT.clear(); SAFE.clear(); MSG_CD.clear();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = e.getServer();
        ExtraData cfg = ExtraData.get(server);
        RopeSavedData data = RopeSavedData.get(server);
        List<ServerPlayer> players = server.getPlayerList().getPlayers();

        // 1) quién juega en qué región (aplicando la cola)
        Map<UUID, RopeRegion> where = new HashMap<>();
        Set<UUID> inAnyRegion = new HashSet<>();
        for (Object o : data.regions.values()) {
            RopeRegion r = (RopeRegion) o;
            List<ServerPlayer> inside = new ArrayList<>();
            for (ServerPlayer p : players) {
                if (p.isSpectator()) continue;
                if (r.contains(p.level(), p.getX(), p.getY(), p.getZ())) inAnyRegion.add(p.getUUID());
                if (RopeGame.isPlaying(p) && r.contains(p.level(), p.getX(), p.getY(), p.getZ())) inside.add(p);
            }
            int max = cfg.queueMax.getOrDefault(r.name(), 0);
            if (max > 0) inside = applyQueue(server, r, inside, max);
            else { ADMITTED.remove(r.name()); QUEUE.remove(r.name()); NOTIFIED.remove(r.name()); }
            for (ServerPlayer p : inside) where.put(p.getUUID(), r);
        }

        // última posición segura (fuera de cualquier región), a donde se devuelve al que no puede pasar
        for (ServerPlayer p : players) {
            if (!inAnyRegion.contains(p.getUUID()) && p.onGround()) SAFE.put(p.getUUID(), p.position());
        }

        // 2) cámara automática
        CAM_AUTO.removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        if (cfg.cameraAuto) {
            for (ServerPlayer p : players) {
                RopeRegion r = where.get(p.getUUID());
                if (r != null) {
                    boolean first = CAM_AUTO.add(p.getUUID());
                    if (first || server.getTickCount() % 40 == 0) sendCam(p, true, r.direction().toYRot(), cfg);
                } else if (CAM_AUTO.remove(p.getUUID())) {
                    sendCam(p, false, 0f, cfg);
                }
            }
        } else if (!CAM_AUTO.isEmpty()) {
            for (UUID id : new ArrayList<>(CAM_AUTO)) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) sendCam(p, false, 0f, cfg);
            }
            CAM_AUTO.clear();
        }

        // 3) puente para todos
        String br = bridgeRegion;
        if (br != null) {
            RopeRegion r = (RopeRegion) data.regions.get(br);
            if (r == null) {
                bridgeRegion = null;
            } else if (server.getTickCount() % 4 == 0) {
                Map<UUID, Float> m = new HashMap<>();
                for (ServerPlayer p : players) {
                    if (where.get(p.getUUID()) == r) m.put(p.getUUID(), progress(r, p));
                }
                ExtraNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new BridgePacket(true, m));
                bridgeWasActive = true;
            }
        }
        if (bridgeRegion == null && bridgeWasActive) {
            ExtraNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new BridgePacket(false, new HashMap<>()));
            bridgeWasActive = false;
        }
    }

    // ---------------- cola ----------------
    private static List<ServerPlayer> applyQueue(MinecraftServer server, RopeRegion r,
                                                 List<ServerPlayer> inside, int max) {
        String name = r.name();
        LinkedHashSet<UUID> adm = ADMITTED.computeIfAbsent(name, k -> new LinkedHashSet<>());
        LinkedHashSet<UUID> q = QUEUE.computeIfAbsent(name, k -> new LinkedHashSet<>());

        Set<UUID> insideIds = new HashSet<>();
        for (ServerPlayer p : inside) insideIds.add(p.getUUID());
        adm.retainAll(insideIds);
        q.removeIf(id -> server.getPlayerList().getPlayer(id) == null);

        List<ServerPlayer> ok = new ArrayList<>();
        for (ServerPlayer p : inside) {
            UUID id = p.getUUID();
            if (adm.contains(id)) { ok.add(p); continue; }
            boolean myTurn = q.isEmpty() || q.iterator().next().equals(id);
            if (adm.size() < max && myTurn) {
                adm.add(id); q.remove(id); ok.add(p);
            } else {
                bounce(server, p, r);
                q.add(id);
            }
        }

        // avisar al primero de la cola cuando hay lugar (si no entra en 30 s, pierde el turno)
        if (adm.size() < max && !q.isEmpty()) {
            UUID first = q.iterator().next();
            if (!first.equals(NOTIFIED.get(name))) {
                NOTIFIED.put(name, first);
                NOTIFIED_AT.put(name, server.getTickCount());
                ServerPlayer fp = server.getPlayerList().getPlayer(first);
                if (fp != null) {
                    Component c = Component.literal("¡Es tu turno! Ya puedes pasar.").withStyle(ChatFormatting.GREEN);
                    fp.sendSystemMessage(c);
                    fp.displayClientMessage(c, true);
                }
            } else if (server.getTickCount() - NOTIFIED_AT.getOrDefault(name, 0) > 600) {
                q.remove(first);
                NOTIFIED.remove(name);
            }
        } else if (q.isEmpty()) {
            NOTIFIED.remove(name);
        }
        return ok;
    }

    private static void bounce(MinecraftServer server, ServerPlayer p, RopeRegion r) {
        RopeGame.leave(p);
        Vec3 s = SAFE.get(p.getUUID());
        if (s != null && p.level().dimension().equals(r.dimension())) {
            p.teleportTo(s.x, s.y, s.z);
        } else {
            Direction d = r.direction();
            p.teleportTo(p.getX() - d.getStepX() * 3, p.getY(), p.getZ() - d.getStepZ() * 3);
        }
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;

        int now = server.getTickCount();
        if (now - MSG_CD.getOrDefault(p.getUUID(), -100) >= 20) {
            MSG_CD.put(p.getUUID(), now);
            Component c = Component.literal("No puedes pasar, espera a tu turno.").withStyle(ChatFormatting.RED);
            p.sendSystemMessage(c);
            p.displayClientMessage(c, true);
        }
    }

    // ---------------- utilidades ----------------
    public static void sendCam(ServerPlayer p, boolean on, float yaw, ExtraData cfg) {
        ExtraNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                new CameraPacket(on, yaw, cfg.pitch, cfg.roll, cfg.fov));
    }

    private static float progress(RopeRegion r, ServerPlayer p) {
        Direction d = r.direction();
        boolean z = d.getAxis() == Direction.Axis.Z;
        double a = z ? p.getZ() : p.getX();
        double lo = z ? Math.min(r.min().getZ(), r.max().getZ()) : Math.min(r.min().getX(), r.max().getX());
        double hi = (z ? Math.max(r.min().getZ(), r.max().getZ()) : Math.max(r.min().getX(), r.max().getX())) + 1;
        double len = Math.max(1, hi - lo);
        boolean positive = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double t = positive ? (a - lo) / len : (hi - a) / len;
        return (float) Math.max(0, Math.min(1, t));
    }
}
