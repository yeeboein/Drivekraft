package com.drivekraft.gui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Turns world icon PNGs into textures and frees them when the screen closes. */
public class WorldIcons {
    public static final Identifier UNKNOWN = Identifier.withDefaultNamespace("textures/misc/unknown_server.png");
    private final Map<String, Identifier> cache = new HashMap<>();
    private int counter;

    public @Nullable Identifier get(String key, Supplier<byte[]> loader) {
        if (cache.containsKey(key)) return cache.get(key);
        Identifier id = null;
        byte[] png = loader.get();
        if (png != null) {
            try {
                NativeImage image = NativeImage.read(png);
                if (image.getWidth() == 64 && image.getHeight() == 64) {
                    id = Identifier.fromNamespaceAndPath("drivekraft", "world_icon/" + (counter++));
                    Identifier name = id;
                    Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(name::toString, image));
                } else {
                    image.close();
                }
            } catch (Exception ignored) {
            }
        }
        cache.put(key, id);
        return id;
    }

    public void clear() {
        for (Identifier id : cache.values()) {
            if (id != null) Minecraft.getInstance().getTextureManager().release(id);
        }
        cache.clear();
    }
}
