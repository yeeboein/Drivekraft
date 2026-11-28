package com.drivekraft.gui;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.config.PlayMode;
import com.drivekraft.opener.FileAssociation;
import com.drivekraft.remote.RemoteClient;
import com.drivekraft.remote.SyncQueue;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.NoticeScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class DrivekraftSettingsScreen extends Screen {
    private final Screen parent;
    private final DrivekraftConfig cfg = DrivekraftConfig.get();
    private TextFieldWidget extraDrives;
    private TextFieldWidget serverUrl;
    private TextFieldWidget serverToken;
    private Text serverStatus = Text.empty();
    private ButtonWidget testButton;

    public DrivekraftSettingsScreen(Screen parent) {
        super(Text.translatable("drivekraft.settings.title"));
        this.parent = parent;
    }

    private static Text mb(int v, String zeroKey) {
        if (v == 0) return Text.translatable(zeroKey);
        return Text.literal(v >= 1024 ? (v / 1024) + " GB" : v + " MB");
    }

    @Override
    protected void init() {
        int l = width / 2 - 154;
        int r = width / 2 + 4;
        int y = 22;

        addDrawableChild(CyclingButtonWidget.<PlayMode>builder(m -> Text.translatable(m.translationKey())).values(PlayMode.values()).initially(cfg.defaultMode)
                .tooltip(m -> Tooltip.of(Text.translatable(m.translationKey() + ".desc")))
                .build(l, y, 150, 20, Text.translatable("drivekraft.settings.default_mode"), (b, v) -> cfg.defaultMode = v));
        addDrawableChild(CyclingButtonWidget.<Integer>builder(v -> v == 0 ? Text.translatable("drivekraft.settings.on_exit") : Text.literal(v + " min"))
                .values(List.of(0, 1, 2, 5, 10, 15, 30)).initially(nearest(cfg.autoSyncMinutes, 0, 1, 2, 5, 10, 15, 30))
                .tooltip(v -> Tooltip.of(Text.translatable("drivekraft.settings.autosync.tip")))
                .build(r, y, 150, 20, Text.translatable("drivekraft.settings.autosync"), (b, v) -> cfg.autoSyncMinutes = v));
        y += 22;
        addDrawableChild(CyclingButtonWidget.<Integer>builder(v -> mb(v, "drivekraft.settings.none"))
                .values(List.of(0, 128, 256, 512, 1024, 2048, 4096)).initially(nearest(cfg.reserveFreeMb, 0, 128, 256, 512, 1024, 2048, 4096))
                .tooltip(v -> Tooltip.of(Text.translatable("drivekraft.settings.reserve.tip")))
                .build(l, y, 150, 20, Text.translatable("drivekraft.settings.reserve"), (b, v) -> cfg.reserveFreeMb = v));
        addDrawableChild(CyclingButtonWidget.<Integer>builder(v -> mb(v, "drivekraft.settings.no_limit"))
                .values(List.of(0, 1024, 2048, 4096, 8192, 16384, 32768, 65536)).initially(nearest(cfg.maxDrivekraftMb, 0, 1024, 2048, 4096, 8192, 16384, 32768, 65536))
                .tooltip(v -> Tooltip.of(Text.translatable("drivekraft.settings.limit.tip")))
                .build(r, y, 150, 20, Text.translatable("drivekraft.settings.limit"), (b, v) -> cfg.maxDrivekraftMb = v));
        y += 22;
        addDrawableChild(CyclingButtonWidget.<Integer>builder(v -> Text.literal(String.valueOf(v)))
                .values(List.of(1, 3, 5, 10, 20)).initially(nearest(cfg.backupsToKeep, 1, 3, 5, 10, 20))
                .build(l, y, 150, 20, Text.translatable("drivekraft.settings.backups"), (b, v) -> cfg.backupsToKeep = v));
        addDrawableChild(CyclingButtonWidget.onOffBuilder(cfg.backupOnOpen)
                .tooltip(v -> Tooltip.of(Text.translatable("drivekraft.settings.backup_on_open.tip")))
                .build(r, y, 150, 20, Text.translatable("drivekraft.settings.backup_on_open"), (b, v) -> cfg.backupOnOpen = v));
        y += 22;
        addDrawableChild(CyclingButtonWidget.onOffBuilder(cfg.ejectReminder)
                .build(l, y, 150, 20, Text.translatable("drivekraft.settings.eject"), (b, v) -> cfg.ejectReminder = v));
        addDrawableChild(CyclingButtonWidget.onOffBuilder(cfg.showAllDrives)
                .tooltip(v -> Tooltip.of(Text.translatable("drivekraft.settings.all_drives.tip")))
                .build(r, y, 150, 20, Text.translatable("drivekraft.settings.all_drives"), (b, v) -> cfg.showAllDrives = v));

        y += 26;
        extraDrives = field(l, y, 308, String.join(";", cfg.extraDrives), "drivekraft.settings.extra_drives.hint");
        extraDrives.setTooltip(Tooltip.of(Text.translatable("drivekraft.settings.extra_drives.tip")));
        y += 22;
        serverUrl = field(l, y, 308, cfg.serverUrl, "drivekraft.settings.server_url.hint");
        serverUrl.setTooltip(Tooltip.of(Text.translatable("drivekraft.settings.server.tip")));
        y += 22;
        serverToken = field(l, y, 200, cfg.serverToken, "drivekraft.settings.server_token.hint");
        serverToken.setRenderTextProvider((s, i) -> OrderedText.styledForwardsVisitedString("*".repeat(s.length()), Style.EMPTY));
        testButton = addDrawableChild(ButtonWidget.builder(Text.translatable("drivekraft.settings.test"), b -> testServer()).dimensions(l + 204, y, 104, 20).build());
        y += 22;
        addDrawableChild(ButtonWidget.builder(Text.translatable("drivekraft.settings.register"), b -> registerFileType())
                .dimensions(l, y, 308, 20).tooltip(Tooltip.of(Text.translatable("drivekraft.settings.register.tip"))).build());

        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close()).dimensions(width / 2 - 100, height - 26, 200, 20).build());
    }

    private TextFieldWidget field(int x, int y, int w, String value, String hint) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, 20, Text.translatable(hint));
        f.setMaxLength(512);
        f.setText(value == null ? "" : value);
        f.setPlaceholder(Text.translatable(hint).formatted(Formatting.DARK_GRAY));
        addDrawableChild(f);
        return f;
    }

    private static int nearest(int value, int... options) {
        int best = options[0];
        for (int o : options) if (Math.abs(o - value) < Math.abs(best - value)) best = o;
        return best;
    }

    private void applyFields() {
        cfg.extraDrives = Arrays.stream(extraDrives.getText().split(";")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        cfg.extraDrives = new java.util.ArrayList<>(cfg.extraDrives);
        cfg.serverUrl = serverUrl.getText().trim();
        cfg.serverToken = serverToken.getText().trim();
    }

    private void testServer() {
        applyFields();
        if (!cfg.serverEnabled()) {
            serverStatus = Text.translatable("drivekraft.settings.server_disabled").formatted(Formatting.GRAY);
            return;
        }
        serverStatus = Text.translatable("drivekraft.server.connecting").formatted(Formatting.GRAY);
        RemoteClient rc = new RemoteClient(cfg.serverUrl, cfg.serverToken);
        CompletableFuture.supplyAsync(() -> {
            try {
                rc.ping();
                return rc.list().size();
            } catch (Exception e) {
                throw new RuntimeException(e.getMessage());
            }
        }, Util.getDownloadWorkerExecutor()).whenComplete((n, e) -> client.execute(() -> {
            serverStatus = e == null
                    ? Text.translatable("drivekraft.server.online", n).formatted(Formatting.GREEN)
                    : Text.literal(String.valueOf(e.getCause() != null ? e.getCause().getMessage() : e.getMessage())).formatted(Formatting.RED);
            // also shown on the button itself, for small windows
            testButton.setMessage(Text.literal(e == null ? "✔" : "✖").formatted(e == null ? Formatting.GREEN : Formatting.RED)
                    .append(" ").append(Text.translatable("drivekraft.settings.test")));
            testButton.setTooltip(Tooltip.of(serverStatus));
        }));
    }

    private void registerFileType() {
        try {
            Path jar = FabricLoader.getInstance().getModContainer("drivekraft").orElseThrow().getOrigin().getPaths().get(0);
            Path java = Paths.get(ProcessHandle.current().info().command().orElse("java"));
            String msg = FileAssociation.register(jar, java);
            client.setScreen(new NoticeScreen(() -> client.setScreen(this), Text.translatable("drivekraft.settings.register"), Text.literal(msg)));
        } catch (Exception e) {
            client.setScreen(new NoticeScreen(() -> client.setScreen(this), Text.translatable("drivekraft.error.title"), Text.literal(String.valueOf(e.getMessage()))));
        }
    }

    private void label(DrawContext context, TextFieldWidget f, String key) {
        Text t = Text.translatable(key);
        int x = f.getX() - textRenderer.getWidth(t) - 6;
        if (x >= 2) context.drawTextWithShadow(textRenderer, t, x, f.getY() + 6, 0xA0A0A0);
    }

    @Override
    public void close() {
        applyFields();
        cfg.save();
        SyncQueue.kick();
        client.setScreen(parent);
        if (parent instanceof DrivekraftWorldsScreen d) d.refresh();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);
        // small labels on the right edge of each text field
        label(context, extraDrives, "drivekraft.settings.extra_drives");
        label(context, serverUrl, "drivekraft.settings.server_url");
        label(context, serverToken, "drivekraft.settings.server_token");
        Text status = serverStatus.getString().isEmpty() && !SyncQueue.status().isEmpty() ? Text.literal(SyncQueue.status()).formatted(Formatting.GRAY) : serverStatus;
        int statusY = serverToken.getY() + 46;
        if (statusY + 9 < height - 28) context.drawCenteredTextWithShadow(textRenderer, status, width / 2, statusY, 0xFFFFFF);
    }
}
