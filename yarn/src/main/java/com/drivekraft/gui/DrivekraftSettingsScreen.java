package com.drivekraft.gui;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.config.PlayMode;
import com.drivekraft.opener.FileAssociation;
import com.drivekraft.remote.RemoteClient;
import com.drivekraft.remote.SyncQueue;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.NoticeScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
//#if MC >= 1.16.2
import net.minecraft.text.OrderedText;
//#endif
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class DrivekraftSettingsScreen extends DkScreen {
    private final Screen parent;
    private final DrivekraftConfig cfg = DrivekraftConfig.get();
    private TextFieldWidget extraDrives;
    private TextFieldWidget serverUrl;
    private TextFieldWidget serverToken;
    private Text serverStatus = Txt.empty();
    private ButtonWidget testButton;

    public DrivekraftSettingsScreen(Screen parent) {
        super(Txt.tr("drivekraft.settings.title"));
        this.parent = parent;
    }

    private static Text mb(int v, String zeroKey) {
        if (v == 0) return Txt.tr(zeroKey);
        return Txt.lit(v >= 1024 ? (v / 1024) + " GB" : v + " MB");
    }

    @Override
    protected void init() {
        int l = width / 2 - 154;
        int r = width / 2 + 4;
        int y = 22;

        add(Widgets.<PlayMode>cycle(m -> Txt.tr(m.translationKey()), cfg.defaultMode, java.util.List.of(PlayMode.values()))
                .tooltip(m -> Widgets.tip(Txt.tr(m.translationKey() + ".desc")))
                .build(l, y, 150, 20, Txt.tr("drivekraft.settings.default_mode"), (b, v) -> cfg.defaultMode = v));
        add(Widgets.<Integer>cycle(v -> v == 0 ? Txt.tr("drivekraft.settings.on_exit") : Txt.lit(v + " min"), nearest(cfg.autoSyncMinutes, 0, 1, 2, 5, 10, 15, 30), List.of(0, 1, 2, 5, 10, 15, 30))
                .tooltip(v -> Widgets.tip(Txt.tr("drivekraft.settings.autosync.tip")))
                .build(r, y, 150, 20, Txt.tr("drivekraft.settings.autosync"), (b, v) -> cfg.autoSyncMinutes = v));
        y += 22;
        add(Widgets.<Integer>cycle(v -> mb(v, "drivekraft.settings.none"), nearest(cfg.reserveFreeMb, 0, 128, 256, 512, 1024, 2048, 4096), List.of(0, 128, 256, 512, 1024, 2048, 4096))
                .tooltip(v -> Widgets.tip(Txt.tr("drivekraft.settings.reserve.tip")))
                .build(l, y, 150, 20, Txt.tr("drivekraft.settings.reserve"), (b, v) -> cfg.reserveFreeMb = v));
        add(Widgets.<Integer>cycle(v -> mb(v, "drivekraft.settings.no_limit"), nearest(cfg.maxDrivekraftMb, 0, 1024, 2048, 4096, 8192, 16384, 32768, 65536), List.of(0, 1024, 2048, 4096, 8192, 16384, 32768, 65536))
                .tooltip(v -> Widgets.tip(Txt.tr("drivekraft.settings.limit.tip")))
                .build(r, y, 150, 20, Txt.tr("drivekraft.settings.limit"), (b, v) -> cfg.maxDrivekraftMb = v));
        y += 22;
        add(Widgets.<Integer>cycle(v -> Txt.lit(String.valueOf(v)), nearest(cfg.backupsToKeep, 1, 3, 5, 10, 20), List.of(1, 3, 5, 10, 20))
                .build(l, y, 150, 20, Txt.tr("drivekraft.settings.backups"), (b, v) -> cfg.backupsToKeep = v));
        add(CycleButton.onOff(cfg.backupOnOpen)
                .tooltip(v -> Widgets.tip(Txt.tr("drivekraft.settings.backup_on_open.tip")))
                .build(r, y, 150, 20, Txt.tr("drivekraft.settings.backup_on_open"), (b, v) -> cfg.backupOnOpen = v));
        y += 22;
        add(CycleButton.onOff(cfg.ejectReminder)
                .build(l, y, 100, 20, Txt.tr("drivekraft.settings.eject"), (b, v) -> cfg.ejectReminder = v));
        add(CycleButton.onOff(cfg.showAllDrives)
                .tooltip(v -> Widgets.tip(Txt.tr("drivekraft.settings.all_drives.tip")))
                .build(l + 104, y, 100, 20, Txt.tr("drivekraft.settings.all_drives"), (b, v) -> cfg.showAllDrives = v));
        add(CycleButton.onOff(cfg.autoArchive)
                .tooltip(v -> Widgets.tip(Txt.tr("drivekraft.settings.auto_file.tip")))
                .build(l + 208, y, 100, 20, Txt.tr("drivekraft.settings.auto_file"), (b, v) -> cfg.autoArchive = v));

        y += 26;
        extraDrives = field(l, y, 308, String.join(";", cfg.extraDrives), "drivekraft.settings.extra_drives.hint");
        Widgets.setTooltip(extraDrives, Widgets.tip(Txt.tr("drivekraft.settings.extra_drives.tip")));
        y += 22;
        serverUrl = field(l, y, 308, cfg.serverUrl, "drivekraft.settings.server_url.hint");
        Widgets.setTooltip(serverUrl, Widgets.tip(Txt.tr("drivekraft.settings.server.tip")));
        y += 22;
        serverToken = field(l, y, 200, cfg.serverToken, "drivekraft.settings.server_token.hint");
        //#if MC >= 1.21.9
        serverToken.addFormatter((s, i) -> OrderedText.styledForwardsVisitedString("*".repeat(s.length()), Style.EMPTY));
        //#elif MC >= 1.16.2
        serverToken.setRenderTextProvider((s, i) -> OrderedText.styledForwardsVisitedString("*".repeat(s.length()), Style.EMPTY));
        //#else
        serverToken.setRenderTextProvider((s, i) -> "*".repeat(s.length()));
        //#endif
        testButton = add(Widgets.builder(Txt.tr("drivekraft.settings.test"), b -> testServer()).dimensions(l + 204, y, 104, 20).build());
        y += 22;
        add(Widgets.<String>cycle(v -> Txt.tr("drivekraft.settings.singleplayer." + v), cfg.singleplayerOpensDrivekraft() ? "drivekraft" : "vanilla", List.of("vanilla", "drivekraft"))
                .tooltip(v -> Widgets.tip(Txt.tr("drivekraft.settings.singleplayer.tip")))
                .build(l, y, 150, 20, Txt.tr("drivekraft.settings.singleplayer"), (b, v) -> cfg.singleplayer = v));
        add(Widgets.builder(Txt.tr("drivekraft.settings.register"), b -> registerFileType())
                .dimensions(l + 154, y, 154, 20).tooltip(Widgets.tip(Txt.tr("drivekraft.settings.register.tip"))).build());

        add(Widgets.builder(Txt.tr("gui.done"), b -> close()).dimensions(width / 2 - 100, height - 26, 200, 20).build());
    }

    private TextFieldWidget field(int x, int y, int w, String value, String hint) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, 20, Txt.tr(hint));
        f.setMaxLength(512);
        f.setText(value == null ? "" : value);
        Widgets.placeholder(f, Txt.tr(hint).formatted(Formatting.DARK_GRAY));
        add(f);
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
            serverStatus = Txt.tr("drivekraft.settings.server_disabled").formatted(Formatting.GRAY);
            return;
        }
        serverStatus = Txt.tr("drivekraft.server.connecting").formatted(Formatting.GRAY);
        RemoteClient rc = new RemoteClient(cfg.serverUrl, cfg.serverToken);
        CompletableFuture.supplyAsync(() -> {
            try {
                rc.ping();
                return rc.list().size();
            } catch (Exception e) {
                throw new RuntimeException(e.getMessage());
            }
        }, com.drivekraft.Drivekraft.io()).whenComplete((n, e) -> client.execute(() -> {
            serverStatus = e == null
                    ? Txt.tr("drivekraft.server.online", n).formatted(Formatting.GREEN)
                    : Txt.lit(String.valueOf((Object) (e.getCause() != null ? e.getCause().getMessage() : e.getMessage()))).formatted(Formatting.RED);
            // also shown on the button itself, for small windows
            testButton.setMessage(Txt.lit(e == null ? "✔" : "✖").formatted(e == null ? Formatting.GREEN : Formatting.RED)
                    .append(" ").append(Txt.tr("drivekraft.settings.test")));
            Widgets.setTooltip(testButton, Widgets.tip(serverStatus));
        }));
    }

    private void registerFileType() {
        try {
            Path jar = FabricLoader.getInstance().getModContainer("drivekraft").orElseThrow().getOrigin().getPaths().get(0);
            Path java = Paths.get(ProcessHandle.current().info().command().orElse("java"));
            String msg = FileAssociation.register(jar, java);
            Nav.open(new NoticeScreen(() -> Nav.open(this), Txt.tr("drivekraft.settings.register"), Txt.lit(msg)));
        } catch (Exception e) {
            Nav.open(new NoticeScreen(() -> Nav.open(this), Txt.tr("drivekraft.error.title"), Txt.lit(String.valueOf(e.getMessage()))));
        }
    }

    private void label(GuiCtx context, TextFieldWidget f, String key) {
        Text t = Txt.tr(key);
        int x = Widgets.x(f) - textRenderer.getWidth(t) - 6;
        if (x >= 2) new Gfx(context).drawTextWithShadow(textRenderer, t, x, Widgets.y(f) + 6, 0xA0A0A0);
    }

    //#if MC < 1.18
    @Override
    public void onClose() {
        close();
    }
    //#endif

    //#if MC >= 1.18
    @Override
    //#endif
    public void close() {
        applyFields();
        cfg.save();
        SyncQueue.kick();
        Nav.open(parent);
        if (parent instanceof DrivekraftWorldsScreen d) d.refresh();
    }

    @Override
    public void render(GuiCtx context, int mouseX, int mouseY, float delta) {
        //#if MC < 1.20.2
        renderBackground(context);
        //#endif
        super.render(context, mouseX, mouseY, delta);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);
        // small labels on the right edge of each text field
        label(context, extraDrives, "drivekraft.settings.extra_drives");
        label(context, serverUrl, "drivekraft.settings.server_url");
        label(context, serverToken, "drivekraft.settings.server_token");
        Text status = serverStatus.getString().isEmpty() && !SyncQueue.status().isEmpty() ? Txt.lit(SyncQueue.status()).formatted(Formatting.GRAY) : serverStatus;
        int statusY = Widgets.y(serverToken) + 46;
        if (statusY + 9 < height - 28) new Gfx(context).drawCenteredTextWithShadow(textRenderer, status, width / 2, statusY, 0xFFFFFF);
    }
}
