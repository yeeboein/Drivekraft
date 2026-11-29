package com.drivekraft.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Turns world icon PNGs into textures and frees them when the screen closes. */
public class WorldIcons {
    public static final Identifier UNKNOWN = Ids.vanilla("textures/misc/unknown_server.png");
    private final Map<String, Identifier> cache = new HashMap<>();
    private int counter;

    @Nullable
    public Identifier get(String key, Supplier<byte[]> loader) {
        if (cache.containsKey(key)) return cache.get(key);
        Identifier id = null;
        byte[] png = loader.get();
        if (png != null) {
            try {
                NativeImage image = NativeImage.read(new java.io.ByteArrayInputStream(png));
                if (image.getWidth() == 64 && image.getHeight() == 64) {
                    id = Ids.of("drivekraft", "world_icon/" + (counter++));
                    Identifier name = id;
                    //#if MC >= 1.21.5
                    MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(name::toString, image));
                    //#else
                    MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(image));
                    //#endif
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
            if (id != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
        }
        cache.clear();
    }
}
