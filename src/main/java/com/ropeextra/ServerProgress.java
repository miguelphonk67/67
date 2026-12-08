package com.ropeextra;

import com.imd4rken.ropemod.game.RopeGame;
import com.imd4rken.ropemod.game.RopeRegion;
import com.imd4rken.ropemod.game.RopeSavedData;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

/** Calcula el avance de cada jugador en su región y se lo manda a los jugadores de esa región. */
public class ServerProgress {
    private static final Set<UUID> LAST = new HashSet<>();

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % 4 != 0) return;

        RopeSavedData data = RopeSavedData.get(server);
        Set<UUID> now = new HashSet<>();

        for (Object o : data.regions.values()) {
            RopeRegion r = (RopeRegion) o;
            List<ServerPlayer> inside = new ArrayList<>();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p.isSpectator()) continue;
                if (RopeGame.isPlaying(p) && r.contains(p.level(), p.getX(), p.getY(), p.getZ())) inside.add(p);
            }
            if (inside.isEmpty()) continue;

            Map<UUID, Float> m = new HashMap<>();
            for (ServerPlayer p : inside) m.put(p.getUUID(), progress(r, p));

            ProgressPacket pk = new ProgressPacket(r.direction().toYRot(), m);
            for (ServerPlayer p : inside) {
                ExtraNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), pk);
                now.add(p.getUUID());
            }
        }

        // los que salieron de la región: paquete vacío para ocultar barra/cámara
        for (UUID id : LAST) {
            if (now.contains(id)) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) {
                ExtraNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                        new ProgressPacket(0f, new HashMap<>()));
            }
        }
        LAST.clear();
        LAST.addAll(now);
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
