package com.drivekraft.gui;

import com.drivekraft.Drivekraft;
import com.drivekraft.tools.Progress;
import net.minecraft.client.gui.screen.NoticeScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/** Shows a progress bar while file work runs in the background, then continues or shows the error. */
public class TaskScreen extends DkScreen implements Progress {
    public interface Task<T> {
        T run(Progress progress) throws Exception;
    }

    private final Screen parent;
    private final Task<?> task;
    private final Consumer<Object> onDone;
    private volatile Text status = Txt.empty();
    private volatile float fraction = -1;
    private boolean started;

    @SuppressWarnings("unchecked")
    private <T> TaskScreen(Screen parent, Text title, Task<T> task, Consumer<T> onDone) {
        super(title);
        this.parent = parent;
        this.task = task;
        this.onDone = (Consumer<Object>) onDone;
    }

    public static <T> void run(Screen parent, Text title, Task<T> task, Consumer<T> onDone) {
        Nav.open(new TaskScreen(parent, title, task, onDone));
    }

    @Override
    protected void init() {
        if (started) return;
        started = true;
        CompletableFuture.supplyAsync(() -> {
            try {
                return task.run(this);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, com.drivekraft.Drivekraft.io()).whenComplete((result, error) -> client.execute(() -> {
            if (error == null) {
                onDone.accept(result);
            } else {
                Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
                Drivekraft.LOG.error("{} failed", getTitle().getString(), cause);
                String msg = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
                Nav.open(new NoticeScreen(() -> Nav.open(parent), Txt.tr("drivekraft.error.title"), Txt.lit(msg)));
            }
        }));
    }

    @Override
    public void update(String statusKey, float fraction) {
        this.status = Txt.tr(statusKey);
        this.fraction = fraction;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void render(GuiCtx context, int mouseX, int mouseY, float delta) {
        //#if MC < 1.20.2
        renderBackground(context);
        //#endif
        super.render(context, mouseX, mouseY, delta);
        int cx = width / 2;
        int y = height / 2 - 30;
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, title, cx, y, 0xFFFFFF);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, status, cx, y + 16, 0xA0A0A0);
        int barW = 200;
        int x0 = cx - barW / 2;
        int by = y + 32;
        new Gfx(context).fill(x0 - 1, by - 1, x0 + barW + 1, by + 7, 0xFF000000);
        new Gfx(context).fill(x0, by, x0 + barW, by + 6, 0xFF3A3A3A);
        float f = fraction;
        if (f >= 0) {
            new Gfx(context).fill(x0, by, x0 + (int) (barW * f), by + 6, 0xFF55C255);
            new Gfx(context).drawCenteredTextWithShadow(textRenderer, Txt.lit((int) (f * 100) + "%"), cx, by + 12, 0xFFFFFF);
        } else {
            // unknown length: a block sliding back and forth
            long t = Util.getMeasuringTimeMs() / 8 % (2 * (barW - 40));
            int pos = (int) (t < barW - 40 ? t : 2 * (barW - 40) - t);
            new Gfx(context).fill(x0 + pos, by, x0 + pos + 40, by + 6, 0xFF55C255);
        }
    }
}
