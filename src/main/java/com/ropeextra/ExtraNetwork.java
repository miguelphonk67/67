package com.ropeextra;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class ExtraNetwork {
    private static final String VERSION = "2";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("ropeextra:main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        CHANNEL.messageBuilder(CameraPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CameraPacket::encode).decoder(CameraPacket::decode)
                .consumerMainThread(CameraPacket::handle).add();
        CHANNEL.messageBuilder(BridgePacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BridgePacket::encode).decoder(BridgePacket::decode)
                .consumerMainThread(BridgePacket::handle).add();
    }
}
