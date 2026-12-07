package com.example.nieblafog;

import net.minecraftforge.common.ForgeConfigSpec;

public class FogConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue ENABLED, ONLY_RAIN;
    public static final ForgeConfigSpec.DoubleValue START, END;
    public static final ForgeConfigSpec.IntValue RED, GREEN, BLUE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        ENABLED = b.comment("Activa la niebla").define("enabled", true);
        ONLY_RAIN = b.comment("Solo cuando llueve").define("onlyWhenRaining", false);
        START = b.comment("Inicio en bloques. Negativo = ya hay algo de bruma de cerca")
                .defineInRange("start", -30.0, -500.0, 500.0);
        END = b.comment("Distancia donde la niebla es total. Menor = mas densa")
                .defineInRange("end", 130.0, 1.0, 1000.0);
        RED = b.defineInRange("red", 111, 0, 255);
        GREEN = b.defineInRange("green", 132, 0, 255);
        BLUE = b.defineInRange("blue", 158, 0, 255);
        SPEC = b.build();
    }
}
