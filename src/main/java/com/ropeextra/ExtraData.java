package com.ropeextra;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** Configuración guardada en el mundo. */
public class ExtraData extends SavedData {
    public boolean cameraAuto = true;   // cámara automática al estar jugando en una región
    public float pitch = 25f;           // inclinación hacia abajo
    public float roll = 6f;             // rotación (ladeo) de la cámara
    public float fov = 90f;             // campo de visión (más alto = más panorámico)
    public final Map<String, Integer> queueMax = new HashMap<>(); // región -> máx. jugadores a la vez (0 = sin cola)

    public static ExtraData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(ExtraData::load, ExtraData::new, "ropeextra");
    }

    public static ExtraData load(CompoundTag t) {
        ExtraData d = new ExtraData();
        if (t.contains("cameraAuto")) d.cameraAuto = t.getBoolean("cameraAuto");
        if (t.contains("pitch")) d.pitch = t.getFloat("pitch");
        if (t.contains("roll")) d.roll = t.getFloat("roll");
        if (t.contains("fov")) d.fov = t.getFloat("fov");
        CompoundTag q = t.getCompound("queues");
        for (String k : q.getAllKeys()) d.queueMax.put(k, q.getInt(k));
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putBoolean("cameraAuto", cameraAuto);
        t.putFloat("pitch", pitch);
        t.putFloat("roll", roll);
        t.putFloat("fov", fov);
        CompoundTag q = new CompoundTag();
        queueMax.forEach(q::putInt);
        t.put("queues", q);
        return t;
    }
}
