package com.drivekraft.config;

public enum PlayMode {
    /** The world is read and written directly on the USB drive while you play. */
    PLAY_FROM_USB("play_from_usb"),
    /** The world is copied to this computer while you play and saved back to the USB drive. */
    SAVE_TO_USB("save_to_usb");

    private final String key;

    PlayMode(String key) {
        this.key = key;
    }

    /** Translation key of the button label; add ".desc" for the explanation. */
    public String translationKey() {
        return "drivekraft.mode." + key;
    }

    public PlayMode next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
