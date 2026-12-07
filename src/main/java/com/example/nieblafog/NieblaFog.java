package com.example.nieblafog;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(NieblaFog.MODID)
public class NieblaFog {
    public static final String MODID = "nieblafog";

    public NieblaFog() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, FogConfig.SPEC);
    }
}
