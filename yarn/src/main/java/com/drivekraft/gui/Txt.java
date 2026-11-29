package com.drivekraft.gui;

import net.minecraft.text.MutableText;
//#if MC < 1.19
import net.minecraft.text.LiteralText;
import net.minecraft.text.TranslatableText;
//#endif

/** Text factories (Text.translatable / Text.literal since 1.19, TranslatableText / LiteralText before). */
public final class Txt {
    private Txt() {}

    public static MutableText tr(String key, Object... args) {
        //#if MC >= 1.19
        return net.minecraft.text.Text.translatable(key, args);
        //#else
        return new TranslatableText(key, args);
        //#endif
    }

    public static MutableText lit(String text) {
        //#if MC >= 1.19
        return net.minecraft.text.Text.literal(text);
        //#else
        return new LiteralText(text);
        //#endif
    }

    public static MutableText empty() {
        return lit("");
    }
}
