package com.ropeextra;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Servidor -> TODOS los clientes: estado del puente (active=false lo oculta). */
public class BridgePacket {
    public final boolean active;
    public final Map<UUID, Float> data;   // uuid -> avance 0..1

    public BridgePacket(boolean active, Map<UUID, Float> data) {
        this.active = active; this.data = data;
    }

    public static void encode(BridgePacket p, FriendlyByteBuf b) {
        b.writeBoolean(p.active);
        b.writeVarInt(p.data.size());
        p.data.forEach((id, f) -> { b.writeUUID(id); b.writeFloat(f); });
    }

    public static BridgePacket decode(FriendlyByteBuf b) {
        boolean a = b.readBoolean();
        int n = b.readVarInt();
        Map<UUID, Float> m = new HashMap<>();
        for (int i = 0; i < n; i++) m.put(b.readUUID(), b.readFloat());
        return new BridgePacket(a, m);
    }

    public static void handle(BridgePacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientExtra.onBridge(p.active, p.data)));
        ctx.get().setPacketHandled(true);
    }
}
