package com.drivekraft.tools;

/** Receives progress from long running file work so the UI can show it. */
public interface Progress {
    Progress NONE = (statusKey, fraction) -> {};

    /**
     * @param statusKey translation key of the status line
     * @param fraction  0..1, or a negative number when unknown
     */
    void update(String statusKey, float fraction);

    default java.util.function.LongConsumer bytes(String statusKey, long total) {
        return done -> update(statusKey, total <= 0 ? -1 : Math.min(1f, done / (float) total));
    }
}
