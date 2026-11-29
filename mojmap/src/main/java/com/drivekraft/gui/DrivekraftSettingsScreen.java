package com.drivekraft.gui;

import com.drivekraft.mc.Compat;
import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.config.PlayMode;
import com.drivekraft.opener.FileAssociation;
import com.drivekraft.remote.RemoteClient;
import com.drivekraft.remote.SyncQueue;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class DrivekraftSettingsScreen extends Screen {
    private final Screen parent;
    private final DrivekraftConfig cfg = DrivekraftConfig.get();
    private EditBox extraDrives;
    private EditBox serverUrl;
    private EditBox serverToken;
    private Component serverStatus = Component.empty();
    private Button testButton;

    public DrivekraftSettingsScreen(Screen parent) {
        super(Component.translatable("drivekraft.settings.title"));
        this.parent = parent;
    }

    private static Component mb(int v, String zeroKey) {
        if (v == 0) return Component.translatable(zeroKey);
        return Component.literal(v >= 1024 ? (v / 1024) + " GB" : v + " MB");
    }

    @Override
    protected void init() {
        int l = width / 2 - 154;
        int r = width / 2 + 4;
        int y = 22;

        addRenderableWidget(CycleButton.<PlayMode>builder(m -> Component.translatable(m.translationKey()), cfg.defaultMode)
                .withValues(java.util.List.of(PlayMode.values()))
                .withTooltip(m -> Tooltip.create(Component.translatable(m.translationKey() + ".desc")))
                .create(l, y, 150, 20, Component.translatable("drivekraft.settings.default_mode"), (b, v) -> cfg.defaultMode = v));
        addRenderableWidget(CycleButton.<Integer>builder(v -> v == 0 ? Component.translatable("drivekraft.settings.on_exit") : Component.literal(v + " min"), nearest(cfg.autoSyncMinutes, 0, 1, 2, 5, 10, 15, 30))
                .withValues(List.of(0, 1, 2, 5, 10, 15, 30))
                .withTooltip(v -> Tooltip.create(Component.translatable("drivekraft.settings.autosync.tip")))
                .create(r, y, 150, 20, Component.translatable("drivekraft.settings.autosync"), (b, v) -> cfg.autoSyncMinutes = v));
        y += 22;
        addRenderableWidget(CycleButton.<Integer>builder(v -> mb(v, "drivekraft.settings.none"), nearest(cfg.reserveFreeMb, 0, 128, 256, 512, 1024, 2048, 4096))
                .withValues(List.of(0, 128, 256, 512, 1024, 2048, 4096))
                .withTooltip(v -> Tooltip.create(Component.translatable("drivekraft.settings.reserve.tip")))
                .create(l, y, 150, 20, Component.translatable("drivekraft.settings.reserve"), (b, v) -> cfg.reserveFreeMb = v));
        addRenderableWidget(CycleButton.<Integer>builder(v -> mb(v, "drivekraft.settings.no_limit"), nearest(cfg.maxDrivekraftMb, 0, 1024, 2048, 4096, 8192, 16384, 32768, 65536))
                .withValues(List.of(0, 1024, 2048, 4096, 8192, 16384, 32768, 65536))
                .withTooltip(v -> Tooltip.create(Component.translatable("drivekraft.settings.limit.tip")))
                .create(r, y, 150, 20, Component.translatable("drivekraft.settings.limit"), (b, v) -> cfg.maxDrivekraftMb = v));
        y += 22;
        addRenderableWidget(CycleButton.<Integer>builder(v -> Component.literal(String.valueOf(v)), nearest(cfg.backupsToKeep, 1, 3, 5, 10, 20))
                .withValues(List.of(1, 3, 5, 10, 20))
                .create(l, y, 150, 20, Component.translatable("drivekraft.settings.backups"), (b, v) -> cfg.backupsToKeep = v));
        addRenderableWidget(CycleButton.onOffBuilder(cfg.backupOnOpen)
                .withTooltip(v -> Tooltip.create(Component.translatable("drivekraft.settings.backup_on_open.tip")))
                .create(r, y, 150, 20, Component.translatable("drivekraft.settings.backup_on_open"), (b, v) -> cfg.backupOnOpen = v));
        y += 22;
        addRenderableWidget(CycleButton.onOffBuilder(cfg.ejectReminder)
                .create(l, y, 100, 20, Component.translatable("drivekraft.settings.eject"), (b, v) -> cfg.ejectReminder = v));
        addRenderableWidget(CycleButton.onOffBuilder(cfg.showAllDrives)
                .withTooltip(v -> Tooltip.create(Component.translatable("drivekraft.settings.all_drives.tip")))
                .create(l + 104, y, 100, 20, Component.translatable("drivekraft.settings.all_drives"), (b, v) -> cfg.showAllDrives = v));
        addRenderableWidget(CycleButton.onOffBuilder(cfg.autoArchive)
                .withTooltip(v -> Tooltip.create(Component.translatable("drivekraft.settings.auto_file.tip")))
                .create(l + 208, y, 100, 20, Component.translatable("drivekraft.settings.auto_file"), (b, v) -> cfg.autoArchive = v));

        y += 26;
        extraDrives = field(l, y, 308, String.join(";", cfg.extraDrives), "drivekraft.settings.extra_drives.hint");
        extraDrives.setTooltip(Tooltip.create(Component.translatable("drivekraft.settings.extra_drives.tip")));
        y += 22;
        serverUrl = field(l, y, 308, cfg.serverUrl, "drivekraft.settings.server_url.hint");
        serverUrl.setTooltip(Tooltip.create(Component.translatable("drivekraft.settings.server.tip")));
        y += 22;
        serverToken = field(l, y, 200, cfg.serverToken, "drivekraft.settings.server_token.hint");
        serverToken.addFormatter((s, i) -> FormattedCharSequence.forward("*".repeat(s.length()), Style.EMPTY));
        testButton = addRenderableWidget(Button.builder(Component.translatable("drivekraft.settings.test"), b -> testServer()).bounds(l + 204, y, 104, 20).build());
        y += 22;
        addRenderableWidget(CycleButton.<String>builder(v -> Component.translatable("drivekraft.settings.singleplayer." + v), cfg.singleplayerOpensDrivekraft() ? "drivekraft" : "vanilla")
                .withValues(java.util.List.of("vanilla", "drivekraft"))
                .withTooltip(v -> Tooltip.create(Component.translatable("drivekraft.settings.singleplayer.tip")))
                .create(l, y, 150, 20, Component.translatable("drivekraft.settings.singleplayer"), (b, v) -> cfg.singleplayer = v));
        addRenderableWidget(Button.builder(Component.translatable("drivekraft.settings.register"), b -> registerFileType())
                .bounds(l + 154, y, 154, 20).tooltip(Tooltip.create(Component.translatable("drivekraft.settings.register.tip"))).build());

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 100, height - 26, 200, 20).build());
    }

    private EditBox field(int x, int y, int w, String value, String hint) {
        EditBox f = new EditBox(font, x, y, w, 20, Component.translatable(hint));
        f.setMaxLength(512);
        f.setValue(value == null ? "" : value);
        f.setHint(Component.translatable(hint).withStyle(ChatFormatting.DARK_GRAY));
        addRenderableWidget(f);
        return f;
    }

    private static int nearest(int value, int... options) {
        int best = options[0];
        for (int o : options) if (Math.abs(o - value) < Math.abs(best - value)) best = o;
        return best;
    }

    private void applyFields() {
        cfg.extraDrives = Arrays.stream(extraDrives.getValue().split(";")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        cfg.extraDrives = new java.util.ArrayList<>(cfg.extraDrives);
        cfg.serverUrl = serverUrl.getValue().trim();
        cfg.serverToken = serverToken.getValue().trim();
    }

    private void testServer() {
        applyFields();
        if (!cfg.serverEnabled()) {
            serverStatus = Component.translatable("drivekraft.settings.server_disabled").withStyle(ChatFormatting.GRAY);
            return;
        }
        serverStatus = Component.translatable("drivekraft.server.connecting").withStyle(ChatFormatting.GRAY);
        RemoteClient rc = new RemoteClient(cfg.serverUrl, cfg.serverToken);
        CompletableFuture.supplyAsync(() -> {
            try {
                rc.ping();
                return rc.list().size();
            } catch (Exception e) {
                throw new RuntimeException(e.getMessage());
            }
        }, Util.ioPool()).whenComplete((n, e) -> minecraft.execute(() -> {
            serverStatus = e == null
                    ? Component.translatable("drivekraft.server.online", n).withStyle(ChatFormatting.GREEN)
                    : Component.literal(String.valueOf(e.getCause() != null ? e.getCause().getMessage() : e.getMessage())).withStyle(ChatFormatting.RED);
            // also shown on the button itself, for small windows
            testButton.setMessage(Component.literal(e == null ? "✔" : "✖").withStyle(e == null ? ChatFormatting.GREEN : ChatFormatting.RED)
                    .append(" ").append(Component.translatable("drivekraft.settings.test")));
            testButton.setTooltip(Tooltip.create(serverStatus));
        }));
    }

    private void registerFileType() {
        try {
            Path jar = FabricLoader.getInstance().getModContainer("drivekraft").orElseThrow().getOrigin().getPaths().get(0);
            Path java = Paths.get(ProcessHandle.current().info().command().orElse("java"));
            String msg = FileAssociation.register(jar, java);
            Compat.setScreen(new AlertScreen(() -> Compat.setScreen(this), Component.translatable("drivekraft.settings.register"), Component.literal(msg)));
        } catch (Exception e) {
            Compat.setScreen(new AlertScreen(() -> Compat.setScreen(this), Component.translatable("drivekraft.error.title"), Component.literal(String.valueOf(e.getMessage()))));
        }
    }

    private void label(GuiGraphicsExtractor context, EditBox f, String key) {
        Component t = Component.translatable(key);
        int x = f.getX() - font.width(t) - 6;
        if (x >= 2) context.text(font, t, x, f.getY() + 6, 0xFFA0A0A0);
    }

    @Override
    public void onClose() {
        applyFields();
        cfg.save();
        SyncQueue.kick();
        Compat.setScreen(parent);
        if (parent instanceof DrivekraftWorldsScreen d) d.refresh();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
        // small labels on the right edge of each text field
        label(context, extraDrives, "drivekraft.settings.extra_drives");
        label(context, serverUrl, "drivekraft.settings.server_url");
        label(context, serverToken, "drivekraft.settings.server_token");
        Component status = serverStatus.getString().isEmpty() && !SyncQueue.status().isEmpty() ? Component.literal(SyncQueue.status()).withStyle(ChatFormatting.GRAY) : serverStatus;
        int statusY = serverToken.getY() + 46;
        if (statusY + 9 < height - 28) context.centeredText(font, status, width / 2, statusY, 0xFFFFFFFF);
    }
}
