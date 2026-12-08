package com.ropeextra;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> cliente: activa/desactiva la cámara de cuerda (y bloquea F5 mientras está activa). */
public class CameraPacket {
    public final boolean on;
    public final float yaw, pitch, roll, fov;

    public CameraPacket(boolean on, float yaw, float pitch, float roll, float fov) {
        this.on = on; this.yaw = yaw; this.pitch = pitch; this.roll = roll; this.fov = fov;
    }

    public static void encode(CameraPacket p, FriendlyByteBuf b) {
        b.writeBoolean(p.on);
        b.writeFloat(p.yaw); b.writeFloat(p.pitch); b.writeFloat(p.roll); b.writeFloat(p.fov);
    }

    public static CameraPacket decode(FriendlyByteBuf b) {
        return new CameraPacket(b.readBoolean(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat());
    }

    public static void handle(CameraPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientExtra.onCamera(p.on, p.yaw, p.pitch, p.roll, p.fov)));
        ctx.get().setPacketHandled(true);
    }
}
