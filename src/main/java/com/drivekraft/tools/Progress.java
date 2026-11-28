package com.drivekraft.tools;

import net.minecraft.text.Text;

/** Receives progress from long running file work so the UI can show it. */
public interface Progress {
    Progress NONE = (status, fraction) -> {};

    /** @param fraction 0..1, or a negative number when unknown */
    void update(Text status, float fraction);

    default java.util.function.LongConsumer bytes(Text status, long total) {
        return done -> update(status, total <= 0 ? -1 : Math.min(1f, done / (float) total));
    }
}
