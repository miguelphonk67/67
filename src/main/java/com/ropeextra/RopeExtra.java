package com.ropeextra;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

@Mod(RopeExtra.MODID)
public class RopeExtra {
    public static final String MODID = "ropeextra";

    public RopeExtra() {
        ExtraNetwork.register();
        MinecraftForge.EVENT_BUS.register(ServerLogic.class);
        MinecraftForge.EVENT_BUS.register(ExtraCommands.class);
    }
}
