package com.ropeextra;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Servidor -> cliente. Mapa vacío = el jugador ya no está en una región. */
public class ProgressPacket {
    public final float yaw;                    // hacia dónde corre la región
    public final Map<UUID, Float> data;        // uuid -> avance 0..1

    public ProgressPacket(float yaw, Map<UUID, Float> data) {
        this.yaw = yaw;
        this.data = data;
    }

    public static void encode(ProgressPacket p, FriendlyByteBuf b) {
        b.writeFloat(p.yaw);
        b.writeVarInt(p.data.size());
        p.data.forEach((id, f) -> {
            b.writeUUID(id);
            b.writeFloat(f);
        });
    }

    public static ProgressPacket decode(FriendlyByteBuf b) {
        float yaw = b.readFloat();
        int n = b.readVarInt();
        Map<UUID, Float> m = new HashMap<>();
        for (int i = 0; i < n; i++) m.put(b.readUUID(), b.readFloat());
        return new ProgressPacket(yaw, m);
    }

    public static void handle(ProgressPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientExtra.onProgress(p.yaw, p.data)));
        ctx.get().setPacketHandled(true);
    }
}
