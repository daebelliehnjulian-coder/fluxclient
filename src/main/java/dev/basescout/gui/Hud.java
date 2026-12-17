package dev.basescout.gui;

import dev.basescout.BaseScoutClient;
import dev.basescout.BaseScoutConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Watermark (top-left) + enabled-feature list (top-right). */
public final class Hud {
    private Hud() {}

    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
                Identifier.of("basescout", "hud"), (ctx, tick) -> render(ctx));
    }

    private static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BaseScoutConfig c = BaseScoutClient.config;
        if (c == null || !c.hud || mc.options.hudHidden || mc.currentScreen instanceof ClickGuiScreen) return;
        TextRenderer tr = mc.textRenderer;
        int accent = c.accent();

        // Watermark
        String a = "Base", b = "Scout";
        String tail = "  |  " + BaseScoutClient.finder.hits().size() + " hits" + (c.serverAllowed() ? "" : "  |  server not allowlisted");
        int w = tr.getWidth(a + b + tail) + 8;
        ctx.fill(2, 2, 2 + w, 15, 0xB0101015);
        ctx.fill(2, 2, 2 + w, 3, accent);
        ctx.drawTextWithShadow(tr, a, 6, 5, accent);
        ctx.drawTextWithShadow(tr, b, 6 + tr.getWidth(a), 5, 0xFFFFFFFF);
        ctx.drawTextWithShadow(tr, tail, 6 + tr.getWidth(a + b), 5, 0xFF8A8A99);

        // Feature list
        List<String> f = new ArrayList<>();
        if (c.enabled) f.add("Scanner >=" + c.alertThreshold);
        if (c.chatAlerts) f.add("Chat alerts");
        if (c.logToFile) f.add("Log");
        if (c.scanOverworld) f.add("Overworld");
        if (c.scanNether) f.add("Nether");
        if (c.scanEnd) f.add("End");
        f.sort(Comparator.comparingInt((String s) -> tr.getWidth(s)).reversed());
        int sw = mc.getWindow().getScaledWidth();
        int y = 2;
        for (String s : f) {
            int tw = tr.getWidth(s);
            ctx.fill(sw - tw - 8, y, sw - 2, y + 11, 0x90101015);
            ctx.fill(sw - 3, y, sw - 2, y + 11, accent);
            ctx.drawTextWithShadow(tr, s, sw - tw - 6, y + 2, accent);
            y += 11;
        }
    }
}
