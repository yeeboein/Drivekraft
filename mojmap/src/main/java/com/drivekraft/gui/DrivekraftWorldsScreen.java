package com.drivekraft.gui;

import com.drivekraft.mc.Compat;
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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** The "Drivekraft Worlds" menu: every world on your USB drives (and your server), in one list. */
public class DrivekraftWorldsScreen extends Screen {
    private final Screen parent;
    private final WorldIcons icons = new WorldIcons();
    private WorldListWidget list;
    private EditBox search;
    private Button playButton;
    private Button modeButton;
    private Button createButton;
    private Button toolsButton;

    private List<UsbDrive> drives = List.of();
    private List<WorldRef> localWorlds = List.of();
    private List<WorldRef> serverWorlds = List.of();
    private Component serverLine = Component.empty();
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
        super(Component.translatable("drivekraft.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        search = new EditBox(font, width / 2 - 100, 22, 200, 20, search, Component.translatable("selectWorld.search"));
        search.setResponder(s -> rebuildList());
        addWidget(search);
        addRenderableWidget(Button.builder(Component.translatable("drivekraft.button.this_computer"), b -> {
                    showVanillaOnce = true;
                    Compat.setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(this));
                })
                .bounds(6, 2, Math.max(60, Math.min(90, width / 2 - 112)), 18).tooltip(Tooltip.create(Component.translatable("drivekraft.button.this_computer.tip"))).build());
        addRenderableWidget(Button.builder(Component.translatable("drivekraft.button.downloads"), b -> Compat.setScreen(new DownloadsScreen(this, null)))
                .bounds(6, 22, Math.max(60, Math.min(90, width / 2 - 112)), 20).tooltip(Tooltip.create(Component.translatable("drivekraft.button.downloads.tip"))).build());
        addRenderableWidget(Button.builder(Component.translatable("drivekraft.button.refresh"), b -> refresh())
                .bounds(width / 2 + 104, 22, 50, 20).tooltip(Tooltip.create(Component.translatable("drivekraft.button.refresh.tip"))).build());

        list = addRenderableWidget(new WorldListWidget(this, minecraft, width, height - 112, 48, icons));

        int l = width / 2 - 154;
        playButton = addRenderableWidget(Button.builder(Component.translatable("drivekraft.button.play"), b -> playSelected())
                .bounds(l, height - 52, 100, 20).build());
        modeButton = addRenderableWidget(Button.builder(Component.empty(), b -> toggleMode())
                .bounds(l + 104, height - 52, 100, 20).build());
        createButton = addRenderableWidget(Button.builder(Component.translatable("drivekraft.button.create"), b -> createOnUsb())
                .bounds(l + 208, height - 52, 100, 20).tooltip(Tooltip.create(Component.translatable("drivekraft.button.create.tip"))).build());

        addRenderableWidget(Button.builder(Component.translatable("drivekraft.button.add"), b -> Compat.setScreen(new ImportWorldScreen(this, drives)))
                .bounds(l, height - 28, 74, 20).tooltip(Tooltip.create(Component.translatable("drivekraft.button.add.tip"))).build());
        toolsButton = addRenderableWidget(Button.builder(Component.translatable("drivekraft.button.tools"), b -> openTools())
                .bounds(l + 78, height - 28, 74, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("drivekraft.button.settings"), b -> Compat.setScreen(new DrivekraftSettingsScreen(this)))
                .bounds(l + 156, height - 28, 74, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose())
                .bounds(l + 234, height - 28, 74, 20).build());

        if (!loadedOnce) {
            loadedOnce = true;
            refresh();
        } else {
            rebuildList();
        }
        onSelectionChanged();
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    /** Rescans drives, unsynced worlds and the server. */
    public void refresh() {
        if (scanning) return;
        scanning = true;
        CompletableFuture.supplyAsync(WorldIndex::scanLocal, Util.ioPool()).whenComplete((res, err) -> minecraft.execute(() -> {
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
            serverLine = Component.empty();
            return;
        }
        serverLine = Component.translatable("drivekraft.server.connecting").withStyle(ChatFormatting.GRAY);
        CompletableFuture.supplyAsync(() -> {
            try {
                return RemoteClient.fromConfig().list();
            } catch (Exception e) {
                throw new RuntimeException(e.getMessage(), e);
            }
        }, Util.ioPool()).whenComplete((remote, err) -> minecraft.execute(() -> {
            List<WorldRef> worlds = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            if (err == null) {
                for (RemoteWorld r : remote) {
                    WorldRef w = WorldRef.server(r);
                    if (SyncQueue.pendingFor(r.id).isPresent()) w.status = "drivekraft.list.pending_upload";
                    worlds.add(w);
                    seen.add(r.id);
                }
                serverLine = Component.translatable("drivekraft.server.online", remote.size()).withStyle(ChatFormatting.GREEN);
            } else {
                serverLine = Component.translatable("drivekraft.server.offline").withStyle(ChatFormatting.RED);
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
        String q = search == null ? "" : search.getValue().toLowerCase(Locale.ROOT);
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
        WorldListWidget.Entry e = list == null ? null : list.getSelected();
        return e == null ? null : e.world;
    }

    public void onSelectionChanged() {
        if (playButton == null) return;
        WorldRef w = selected();
        selectedId = w == null ? selectedId : w.id;
        playButton.active = w != null;
        playButton.setMessage(w != null && w.kind == WorldRef.Kind.UNSYNCED
                ? Component.translatable("drivekraft.button.retry_save") : Component.translatable("drivekraft.button.play"));
        toolsButton.active = w != null;
        createButton.active = !drives.isEmpty();
        boolean modeApplies = w != null && w.onUsb();
        modeButton.active = modeApplies;
        if (modeApplies) {
            modeButton.setMessage(Component.translatable(w.mode().translationKey()));
            modeButton.setTooltip(Tooltip.create(Component.translatable(w.mode().translationKey() + ".desc")));
        } else if (w != null && w.kind == WorldRef.Kind.SERVER) {
            modeButton.setMessage(Component.translatable("drivekraft.mode.server"));
            modeButton.setTooltip(Tooltip.create(Component.translatable("drivekraft.mode.server.desc")));
        } else {
            modeButton.setMessage(Component.translatable(DrivekraftConfig.get().defaultMode.translationKey()));
            modeButton.setTooltip(null);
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
        if (w != null) Compat.setScreen(new WorldToolsScreen(this, w, drives));
    }

    private void createOnUsb() {
        if (drives.isEmpty()) return;
        if (drives.size() == 1) {
            startCreate(drives.get(0));
            return;
        }
        Compat.setScreen(new ChoiceScreen(this, Component.translatable("drivekraft.pick_drive.title"), Component.translatable("drivekraft.pick_drive.create"),
                drives.stream().map(d -> (Component) Component.literal(d.summary())).toList(), i -> startCreate(drives.get(i))));
    }

    private void startCreate(UsbDrive drive) {
        SessionManager.armNewWorld(drive);
        CreateWorldScreen.openFresh(minecraft, () -> Compat.setScreen(this));
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        for (Path p : paths) {
            if (p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(Drivekraft.EXTENSION) && Files.isRegularFile(p)) {
                WorldLauncher.playFile(this, p);
                return;
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        // the create screen was left without making a world
        if (Compat.screen() == this) SessionManager.disarmNewWorld();
    }

    @Override
    public void removed() {
        // keep icons while sub screens are open; they are freed on close()
    }

    @Override
    public void onClose() {
        icons.clear();
        Compat.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        
        context.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);

        Component status;
        if (scanning && localWorlds.isEmpty()) {
            status = Component.translatable("drivekraft.status.scanning").withStyle(ChatFormatting.GRAY);
        } else if (drives.isEmpty()) {
            status = Component.translatable("drivekraft.status.no_drive").withStyle(ChatFormatting.YELLOW);
        } else {
            UsbDrive d = drives.get(0);
            String more = drives.size() > 1 ? "  (+" + (drives.size() - 1) + ")" : "";
            status = Component.literal(d.label() + ": " + FileUtil.humanSize(d.freeBytes()) + " free" + more).withStyle(ChatFormatting.GRAY);
        }
        Component line = serverLine.getString().isEmpty() ? status : status.copy().append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY)).append(serverLine);
        context.centeredText(font, line, width / 2, height - 63, 0xFFFFFFFF);

        if (!scanning && list.children().isEmpty()) {
            context.centeredText(font, Component.translatable(drives.isEmpty() ? "drivekraft.empty.no_drive" : "drivekraft.empty.no_worlds"),
                    width / 2, 48 + (height - 112) / 2 - 10, 0xFFA0A0A0);
            context.centeredText(font, Component.translatable("drivekraft.empty.hint"), width / 2, 48 + (height - 112) / 2 + 2, 0xFF808080);
        }
    }
}
