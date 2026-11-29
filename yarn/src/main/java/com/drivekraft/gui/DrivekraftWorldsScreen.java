package com.drivekraft.gui;

import com.drivekraft.Drivekraft;
import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.remote.RemoteClient;
import com.drivekraft.remote.RemoteWorld;
import com.drivekraft.remote.SyncQueue;
import com.drivekraft.session.SessionManager;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldIndex;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** The "Drivekraft Worlds" menu: every world on your USB drives (and your server), in one list. */
public class DrivekraftWorldsScreen extends DkScreen {
    private final Screen parent;
    private final WorldIcons icons = new WorldIcons();
    private WorldListWidget list;
    private TextFieldWidget search;
    private ButtonWidget playButton;
    private ButtonWidget modeButton;
    private ButtonWidget createButton;
    private ButtonWidget toolsButton;

    private List<UsbDrive> drives = List.of();
    private List<WorldRef> localWorlds = List.of();
    private List<WorldRef> serverWorlds = List.of();
    private Text serverLine = Txt.empty();
    private boolean scanning;
    private boolean loadedOnce;
    private String selectedId = "";

    private static boolean showVanillaOnce;

    /** True once after "This Computer" was pressed, so the Singleplayer redirect lets the vanilla list open. */
    public static boolean consumeShowVanillaOnce() {
        boolean v = showVanillaOnce;
        showVanillaOnce = false;
        return v;
    }

    public DrivekraftWorldsScreen(Screen parent) {
        super(Txt.tr("drivekraft.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        search = new TextFieldWidget(textRenderer, width / 2 - 100, 22, 200, 20, search, Txt.tr("selectWorld.search"));
        search.setChangedListener(s -> rebuildList());
        addInput(search);
        add(Widgets.builder(Txt.tr("drivekraft.button.this_computer"), b -> {
                    showVanillaOnce = true;
                    Nav.open(new net.minecraft.client.gui.screen.world.SelectWorldScreen(this));
                })
                .dimensions(6, 2, Math.max(60, Math.min(90, width / 2 - 112)), 18).tooltip(Widgets.tip(Txt.tr("drivekraft.button.this_computer.tip"))).build());
        add(Widgets.builder(Txt.tr("drivekraft.button.downloads"), b -> Nav.open(new DownloadsScreen(this, null)))
                .dimensions(6, 22, Math.max(60, Math.min(90, width / 2 - 112)), 20).tooltip(Widgets.tip(Txt.tr("drivekraft.button.downloads.tip"))).build());
        add(Widgets.builder(Txt.tr("drivekraft.button.refresh"), b -> refresh())
                .dimensions(width / 2 + 104, 22, 50, 20).tooltip(Widgets.tip(Txt.tr("drivekraft.button.refresh.tip"))).build());

        list = add(new WorldListWidget(this, client, width, height - 112, 48, icons));

        int l = width / 2 - 154;
        playButton = add(Widgets.builder(Txt.tr("drivekraft.button.play"), b -> playSelected())
                .dimensions(l, height - 52, 100, 20).build());
        modeButton = add(Widgets.builder(Txt.empty(), b -> toggleMode())
                .dimensions(l + 104, height - 52, 100, 20).build());
        createButton = add(Widgets.builder(Txt.tr("drivekraft.button.create"), b -> createOnUsb())
                .dimensions(l + 208, height - 52, 100, 20).tooltip(Widgets.tip(Txt.tr("drivekraft.button.create.tip"))).build());

        add(Widgets.builder(Txt.tr("drivekraft.button.add"), b -> Nav.open(new ImportWorldScreen(this, drives)))
                .dimensions(l, height - 28, 74, 20).tooltip(Widgets.tip(Txt.tr("drivekraft.button.add.tip"))).build());
        toolsButton = add(Widgets.builder(Txt.tr("drivekraft.button.tools"), b -> openTools())
                .dimensions(l + 78, height - 28, 74, 20).build());
        add(Widgets.builder(Txt.tr("drivekraft.button.settings"), b -> Nav.open(new DrivekraftSettingsScreen(this)))
                .dimensions(l + 156, height - 28, 74, 20).build());
        add(Widgets.builder(Txt.tr("gui.back"), b -> close())
                .dimensions(l + 234, height - 28, 74, 20).build());

        if (!loadedOnce) {
            loadedOnce = true;
            refresh();
        } else {
            rebuildList();
        }
        onSelectionChanged();
        //#if MC < 1.20.5
        setInitialFocus(search);
        //#endif
    }

    //#if MC >= 1.20.5
    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }
    //#endif

    /** Rescans drives, unsynced worlds and the server. */
    public void refresh() {
        if (scanning) return;
        scanning = true;
        CompletableFuture.supplyAsync(WorldIndex::scanLocal, com.drivekraft.Drivekraft.io()).whenComplete((res, err) -> client.execute(() -> {
            scanning = false;
            if (err != null) {
                Drivekraft.LOG.error("Scan failed", err);
                return;
            }
            drives = res.drives();
            localWorlds = res.worlds();
            rebuildList();
            onSelectionChanged();
        }));
        refreshServer();
    }

    private void refreshServer() {
        DrivekraftConfig cfg = DrivekraftConfig.get();
        if (!cfg.serverEnabled()) {
            serverWorlds = List.of();
            serverLine = Txt.empty();
            return;
        }
        serverLine = Txt.tr("drivekraft.server.connecting").formatted(Formatting.GRAY);
        CompletableFuture.supplyAsync(() -> {
            try {
                return RemoteClient.fromConfig().list();
            } catch (Exception e) {
                throw new RuntimeException(e.getMessage(), e);
            }
        }, com.drivekraft.Drivekraft.io()).whenComplete((remote, err) -> client.execute(() -> {
            List<WorldRef> worlds = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            if (err == null) {
                for (RemoteWorld r : remote) {
                    WorldRef w = WorldRef.server(r);
                    if (SyncQueue.pendingFor(r.id).isPresent()) w.status = "drivekraft.list.pending_upload";
                    worlds.add(w);
                    seen.add(r.id);
                }
                serverLine = Txt.tr("drivekraft.server.online", remote.size()).formatted(Formatting.GREEN);
            } else {
                serverLine = Txt.tr("drivekraft.server.offline").formatted(Formatting.RED);
            }
            // worlds saved while offline that the server does not have yet
            for (SyncQueue.Pending p : SyncQueue.pending()) {
                if (seen.contains(p.id)) continue;
                RemoteWorld r = new RemoteWorld();
                r.id = p.id;
                r.name = p.name;
                r.size = FileUtil.size(SyncQueue.fileFor(p.id));
                r.modified = p.queuedAt;
                WorldRef w = WorldRef.server(r);
                w.status = "drivekraft.list.pending_upload";
                worlds.add(w);
            }
            serverWorlds = worlds;
            rebuildList();
        }));
    }

    private void rebuildList() {
        if (list == null) return;
        String q = search == null ? "" : search.getText().toLowerCase(Locale.ROOT);
        List<WorldRef> all = new ArrayList<>(localWorlds);
        List<WorldRef> sorted = new ArrayList<>(all.stream().filter(w -> w.kind != WorldRef.Kind.UNSYNCED).toList());
        sorted.sort(Comparator.comparingLong((WorldRef w) -> w.lastPlayed).reversed());
        List<WorldRef> shown = new ArrayList<>(all.stream().filter(w -> w.kind == WorldRef.Kind.UNSYNCED).toList());
        shown.addAll(sorted);
        shown.addAll(serverWorlds);
        if (!q.isEmpty()) shown.removeIf(w -> !w.name.toLowerCase(Locale.ROOT).contains(q));
        list.setWorlds(shown, selectedId);
    }

    @Nullable
    public WorldRef selected() {
        WorldListWidget.Entry e = list == null ? null : Nav.selected(list);
        return e == null ? null : e.world;
    }

    public void onSelectionChanged() {
        if (playButton == null) return;
        WorldRef w = selected();
        selectedId = w == null ? selectedId : w.id;
        playButton.active = w != null;
        playButton.setMessage(w != null && w.kind == WorldRef.Kind.UNSYNCED
                ? Txt.tr("drivekraft.button.retry_save") : Txt.tr("drivekraft.button.play"));
        toolsButton.active = w != null;
        createButton.active = !drives.isEmpty();
        boolean modeApplies = w != null && w.onUsb();
        modeButton.active = modeApplies;
        if (modeApplies) {
            modeButton.setMessage(Txt.tr(w.mode().translationKey()));
            Widgets.setTooltip(modeButton, Widgets.tip(Txt.tr(w.mode().translationKey() + ".desc")));
        } else if (w != null && w.kind == WorldRef.Kind.SERVER) {
            modeButton.setMessage(Txt.tr("drivekraft.mode.server"));
            Widgets.setTooltip(modeButton, Widgets.tip(Txt.tr("drivekraft.mode.server.desc")));
        } else {
            modeButton.setMessage(Txt.tr(DrivekraftConfig.get().defaultMode.translationKey()));
            Widgets.clearTooltip(modeButton);
        }
    }

    public void playSelected() {
        WorldRef w = selected();
        if (w != null) WorldLauncher.play(this, w);
    }

    private void toggleMode() {
        WorldRef w = selected();
        if (w == null || !w.onUsb()) return;
        w.setMode(w.mode().next());
        onSelectionChanged();
    }

    private void openTools() {
        WorldRef w = selected();
        if (w != null) Nav.open(new WorldToolsScreen(this, w, drives));
    }

    private void createOnUsb() {
        if (drives.isEmpty()) return;
        if (drives.size() == 1) {
            startCreate(drives.get(0));
            return;
        }
        Nav.open(new ChoiceScreen(this, Txt.tr("drivekraft.pick_drive.title"), Txt.tr("drivekraft.pick_drive.create"),
                drives.stream().map(d -> (Text) Txt.lit(d.summary())).toList(), i -> startCreate(drives.get(i))));
    }

    private void startCreate(UsbDrive drive) {
        SessionManager.armNewWorld(drive);
        //#if MC >= 1.21.9
        CreateWorldScreen.show(client, () -> Nav.open(this));
        //#elif MC >= 1.21.2
        CreateWorldScreen.show(client, this);
        //#elif MC >= 1.19
        CreateWorldScreen.create(client, this);
        //#elif MC >= 1.16.2
        Nav.open(CreateWorldScreen.create(this));
        //#else
        Nav.open(new CreateWorldScreen(this));
        //#endif
    }

    //#if MC >= 1.16.2
    @Override
    //#if MC >= 1.21.4
    public void onFilesDropped(List<Path> paths) {
    //#else
    public void filesDragged(List<Path> paths) {
    //#endif
        for (Path p : paths) {
            if (p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(Drivekraft.EXTENSION) && Files.isRegularFile(p)) {
                WorldLauncher.playFile(this, p);
                return;
            }
        }
    }
    //#endif

    @Override
    public void tick() {
        super.tick();
        // the create screen was left without making a world
        if (client.currentScreen == this) SessionManager.disarmNewWorld();
    }

    @Override
    public void removed() {
        // keep icons while sub screens are open; they are freed on close()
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
        icons.clear();
        Nav.open(parent);
    }

    @Override
    public void render(GuiCtx context, int mouseX, int mouseY, float delta) {
        //#if MC < 1.20.2
        renderBackground(context);
        //#endif
        super.render(context, mouseX, mouseY, delta);
        search.render(context, mouseX, mouseY, delta);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);

        Text status;
        if (scanning && localWorlds.isEmpty()) {
            status = Txt.tr("drivekraft.status.scanning").formatted(Formatting.GRAY);
        } else if (drives.isEmpty()) {
            status = Txt.tr("drivekraft.status.no_drive").formatted(Formatting.YELLOW);
        } else {
            UsbDrive d = drives.get(0);
            String more = drives.size() > 1 ? "  (+" + (drives.size() - 1) + ")" : "";
            status = Txt.lit(d.label() + ": " + FileUtil.humanSize(d.freeBytes()) + " free" + more).formatted(Formatting.GRAY);
        }
        Text line = serverLine.getString().isEmpty() ? status : status.copy().append(Txt.lit("  |  ").formatted(Formatting.DARK_GRAY)).append(serverLine);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, line, width / 2, height - 63, 0xFFFFFF);

        if (!scanning && list.children().isEmpty()) {
            new Gfx(context).drawCenteredTextWithShadow(textRenderer, Txt.tr(drives.isEmpty() ? "drivekraft.empty.no_drive" : "drivekraft.empty.no_worlds"),
                    width / 2, 48 + (height - 112) / 2 - 10, 0xA0A0A0);
            new Gfx(context).drawCenteredTextWithShadow(textRenderer, Txt.tr("drivekraft.empty.hint"), width / 2, 48 + (height - 112) / 2 + 2, 0x808080);
        }
    }
}
