package dev.basescout.gui;

import dev.basescout.BaseFinder;
import dev.basescout.BaseScoutClient;
import dev.basescout.BaseScoutConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Dark, panel-based click GUI. Drag headers to move, right-click a header to collapse.
 * Rows: left click = toggle / +, right click = -. Mouse is polled through GLFW so this
 * does not depend on the Screen input method signatures that changed in 1.21.9.
 */
public class ClickGuiScreen extends Screen {
    private static final int W = 132, HEAD = 17, ROW = 14;
    private static final int BG = 0xE0101015, ROW_BG = 0xD01A1A22, ROW_HOVER = 0xD0262632;
    private static final int TEXT = 0xFFE8E8EE, DIM = 0xFF8A8A99;

    private record Row(Supplier<String> label, Supplier<String> value, BooleanSupplier on, IntConsumer click) {}

    private static final class Panel {
        final String title;
        int x, y;
        boolean open = true;
        final Supplier<List<Row>> rows;
        Panel(String title, Supplier<List<Row>> rows) { this.title = title; this.rows = rows; }
    }

    private final List<Panel> panels = new ArrayList<>();
    private Panel dragging;
    private int dragDX, dragDY;
    private boolean lDown, rDown;
    // Starts true so the keypress that opened the GUI doesn't immediately close it.
    private boolean kDown = true;

    public ClickGuiScreen() {
        super(Text.literal("BaseScout"));
        BaseScoutConfig c = BaseScoutClient.config;

        panels.add(new Panel("Scanner", () -> List.of(
                toggle("Enabled", () -> c.enabled, v -> c.enabled = v),
                new Row(() -> "Server", () -> c.serverAllowed() ? "ALLOWED" : "LOCKED", c::serverAllowed, b -> {}),
                number("Threshold", () -> c.alertThreshold, v -> c.alertThreshold = v, 1, 1, 500),
                toggle("Ignore spawn", () -> c.ignoreSpawn, v -> c.ignoreSpawn = v),
                number("Spawn radius", () -> c.spawnIgnoreRadiusBlocks, v -> c.spawnIgnoreRadiusBlocks = v, 250, 0, 10000)
        )));
        panels.add(new Panel("Dimensions", () -> List.of(
                toggle("Overworld", () -> c.scanOverworld, v -> c.scanOverworld = v),
                toggle("Nether", () -> c.scanNether, v -> c.scanNether = v),
                toggle("End", () -> c.scanEnd, v -> c.scanEnd = v)
        )));
        panels.add(new Panel("Output", () -> List.of(
                toggle("Chat alerts", () -> c.chatAlerts, v -> c.chatAlerts = v),
                toggle("Log to file", () -> c.logToFile, v -> c.logToFile = v),
                toggle("HUD", () -> c.hud, v -> c.hud = v),
                new Row(() -> "Accent", () -> BaseScoutConfig.PALETTE_NAMES[Math.floorMod(c.accentIndex, BaseScoutConfig.PALETTE.length)],
                        () -> true, b -> {
                    c.accentIndex = Math.floorMod(c.accentIndex + (b == 0 ? 1 : -1), BaseScoutConfig.PALETTE.length);
                    c.save();
                })
        )));
        panels.add(new Panel("Weights", () -> {
            List<Row> rows = new ArrayList<>();
            for (var e : c.weights.entrySet()) {
                String key = e.getKey();
                String name = key.replace("minecraft:", "");
                rows.add(number(name, () -> c.weights.getOrDefault(key, 0), v -> c.weights.put(key, v), 1, 0, 50));
            }
            return rows;
        }));
        panels.add(new Panel("Possible bases", () -> {
            List<Row> rows = new ArrayList<>();
            BaseFinder f = BaseScoutClient.finder;
            if (f.hits().isEmpty()) {
                rows.add(new Row(() -> "none yet", () -> "", () -> false, b -> {}));
                return rows;
            }
            f.hits().stream()
                    .sorted((a, b) -> Integer.compare(b.score(), a.score()))
                    .limit(12)
                    .forEach(h -> rows.add(new Row(
                            () -> h.sample().getX() + " " + h.sample().getZ(),
                            () -> String.valueOf(h.score()),
                            () -> false,
                            b -> MinecraftClient.getInstance().keyboard.setClipboard(h.sample().getX() + " " + h.sample().getZ()))));
            return rows;
        }));

        int i = 0;
        for (Panel p : panels) {
            int[] saved = c.panelPos.get(p.title);
            if (saved != null && saved.length == 2) { p.x = saved[0]; p.y = saved[1]; }
            else { p.x = 12 + i * (W + 8); p.y = 24; }
            i++;
        }
    }

    private static Row toggle(String name, BooleanSupplier get, Consumer<Boolean> set) {
        return new Row(() -> name, () -> get.getAsBoolean() ? "ON" : "OFF", get, b -> set.accept(!get.getAsBoolean()));
    }

    private static Row number(String name, IntSupplier get, IntConsumer set, int step, int min, int max) {
        return new Row(() -> name, () -> String.valueOf(get.getAsInt()), () -> false,
                b -> set.accept(Math.max(min, Math.min(max, get.getAsInt() + (b == 0 ? step : -step)))));
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        BaseScoutConfig c = BaseScoutClient.config;
        int accent = c.accent();

        ctx.fillGradient(0, 0, width, height, 0xA0000000, 0xC0000000);

        // Poll mouse buttons
        long win = client.getWindow().getHandle();
        boolean l = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean r = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        if (l && !lDown) press(mx, my, 0);
        if (r && !rDown) press(mx, my, 1);
        if (!l && lDown && dragging != null) {
            c.panelPos.put(dragging.title, new int[]{dragging.x, dragging.y});
            c.save();
            dragging = null;
        }
        if (dragging != null && l) {
            dragging.x = mx - dragDX;
            dragging.y = my - dragDY;
        }
        lDown = l; rDown = r;

        // Right Shift toggles the GUI closed again.
        boolean k = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        if (k && !kDown) { close(); return; }
        kDown = k;

        // Title strip
        ctx.drawTextWithShadow(textRenderer, "BaseScout", 12, 8, accent);
        ctx.drawTextWithShadow(textRenderer, "left click: toggle / +   right click: -   right click header: collapse   click a base: copy coords", 70, 8, DIM);

        for (Panel p : panels) drawPanel(ctx, p, mx, my, accent);
    }

    private void drawPanel(DrawContext ctx, Panel p, int mx, int my, int accent) {
        List<Row> rows = p.open ? p.rows.get() : List.of();
        int h = HEAD + rows.size() * ROW;
        ctx.fill(p.x - 1, p.y - 1, p.x + W + 1, p.y + h + 1, BG);
        ctx.fillGradient(p.x, p.y, p.x + W, p.y + HEAD, accent, (accent & 0x00FFFFFF) | 0xB0000000);
        ctx.drawTextWithShadow(textRenderer, p.title, p.x + 6, p.y + 5, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, p.open ? "-" : "+", p.x + W - 10, p.y + 5, 0xFFFFFFFF);

        int y = p.y + HEAD;
        for (Row row : rows) {
            boolean hover = mx >= p.x && mx < p.x + W && my >= y && my < y + ROW;
            ctx.fill(p.x, y, p.x + W, y + ROW, hover ? ROW_HOVER : ROW_BG);
            boolean on = row.on().getAsBoolean();
            if (on) ctx.fill(p.x, y, p.x + 2, y + ROW, accent);
            ctx.drawTextWithShadow(textRenderer, row.label().get(), p.x + 6, y + 3, on ? TEXT : 0xFFC4C4CF);
            String v = row.value().get();
            int vw = textRenderer.getWidth(v);
            ctx.drawTextWithShadow(textRenderer, v, p.x + W - vw - 6, y + 3, on ? accent : DIM);
            y += ROW;
        }
    }

    private void press(int mx, int my, int button) {
        for (int i = panels.size() - 1; i >= 0; i--) {
            Panel p = panels.get(i);
            if (mx < p.x || mx >= p.x + W) continue;
            if (my >= p.y && my < p.y + HEAD) {
                if (button == 0) { dragging = p; dragDX = mx - p.x; dragDY = my - p.y; bringToFront(p); }
                else p.open = !p.open;
                return;
            }
            if (!p.open) continue;
            List<Row> rows = p.rows.get();
            int y = p.y + HEAD;
            for (Row row : rows) {
                if (my >= y && my < y + ROW) {
                    row.click().accept(button);
                    BaseScoutClient.config.save();
                    return;
                }
                y += ROW;
            }
        }
    }

    private void bringToFront(Panel p) { panels.remove(p); panels.add(p); }
}
