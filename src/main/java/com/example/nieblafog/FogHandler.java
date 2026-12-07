package com.example.nieblafog;

import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NieblaFog.MODID, value = Dist.CLIENT)
public class FogHandler {

    // No tocar agua, lava, nieve polvo, ceguera, oscuridad ni Nether/End
    private static boolean active(Camera camera) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !FogConfig.ENABLED.get()) return false;
        if (!level.dimensionType().hasSkyLight()) return false;
        if (camera.getFluidInCamera() != FogType.NONE) return false;
        if (camera.getEntity() instanceof LivingEntity e
                && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS))) return false;
        return !FogConfig.ONLY_RAIN.get() || level.isRaining();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFog(ViewportEvent.RenderFog event) {
        if (!active(event.getCamera())) return;
        float start = FogConfig.START.get().floatValue();
        float end = FogConfig.END.get().floatValue();
        if (event.getMode() == FogRenderer.FogMode.FOG_SKY) end = Math.min(end, 80.0F);
        event.setNearPlaneDistance(Math.min(start, end - 1.0F));
        event.setFarPlaneDistance(end);
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true); // necesario para que Forge aplique los valores
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (!active(event.getCamera())) return;
        ClientLevel level = Minecraft.getInstance().level;
        // Oscurece la niebla de noche
        float light = Math.min(1.0F, level.getSkyDarken((float) event.getPartialTick()) / 0.7F);
        event.setRed(FogConfig.RED.get() / 255.0F * light);
        event.setGreen(FogConfig.GREEN.get() / 255.0F * light);
        event.setBlue(FogConfig.BLUE.get() / 255.0F * light);
    }
}
