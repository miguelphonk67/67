package com.ropeextra;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class ExtraNetwork {
    private static final String VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RopeExtra.MODID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        CHANNEL.messageBuilder(ProgressPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ProgressPacket::encode)
                .decoder(ProgressPacket::decode)
                .consumerMainThread(ProgressPacket::handle)
                .add();
    }
}
