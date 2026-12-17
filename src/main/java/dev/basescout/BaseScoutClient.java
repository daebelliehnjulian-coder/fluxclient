package dev.basescout;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.basescout.gui.ClickGuiScreen;
import dev.basescout.gui.Hud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BaseScoutClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("basescout");
    public static BaseScoutConfig config;
    public static BaseFinder finder;

    private static KeyBinding toggleKey, guiKey;

    @Override
    public void onInitializeClient() {
        config = BaseScoutConfig.load();
        finder = new BaseFinder(config);

        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> finder.onChunkLoad(world, chunk));
        Hud.register();

        // 1.21.9+ keybind categories are objects, not strings.
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("basescout", "main"));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.basescout.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, category));
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.basescout.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggleKey.wasPressed()) {
                config.enabled = !config.enabled;
                config.save();
                if (mc.player != null)
                    mc.player.sendMessage(Text.literal("[BaseScout] Scanner " + (config.enabled ? "ON" : "OFF")), true);
            }
            while (guiKey.wasPressed()) {
                if (mc.currentScreen == null) mc.setScreen(new ClickGuiScreen());
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
            dispatcher.register(ClientCommandManager.literal("basescout")
                .then(ClientCommandManager.literal("gui").executes(ctx -> {
                    // Screens can't open while chat is closing; defer to next tick.
                    ctx.getSource().getClient().send(() -> ctx.getSource().getClient().setScreen(new ClickGuiScreen()));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(ClientCommandManager.literal("list").executes(ctx -> {
                    var src = ctx.getSource();
                    if (finder.hits().isEmpty()) src.sendFeedback(Text.literal("No possible bases found yet."));
                    finder.hits().stream()
                        .sorted((a, b) -> Integer.compare(b.score(), a.score()))
                        .limit(20)
                        .forEach(h -> src.sendFeedback(Text.literal(h.describe())));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(ClientCommandManager.literal("server")
                    .then(ClientCommandManager.literal("list").executes(ctx -> {
                        ctx.getSource().sendFeedback(Text.literal("Allowlist: " + config.serverAllowlist));
                        return Command.SINGLE_SUCCESS;
                    }))
                    .then(ClientCommandManager.literal("add")
                        .then(ClientCommandManager.argument("host", StringArgumentType.word()).executes(ctx -> {
                            String h = StringArgumentType.getString(ctx, "host").toLowerCase();
                            if (!config.serverAllowlist.contains(h)) config.serverAllowlist.add(h);
                            config.save();
                            ctx.getSource().sendFeedback(Text.literal("Allowlist: " + config.serverAllowlist));
                            return Command.SINGLE_SUCCESS;
                        })))
                    .then(ClientCommandManager.literal("remove")
                        .then(ClientCommandManager.argument("host", StringArgumentType.word()).executes(ctx -> {
                            config.serverAllowlist.remove(StringArgumentType.getString(ctx, "host").toLowerCase());
                            config.save();
                            ctx.getSource().sendFeedback(Text.literal("Allowlist: " + config.serverAllowlist));
                            return Command.SINGLE_SUCCESS;
                        }))))
                .then(ClientCommandManager.literal("clear").executes(ctx -> {
                    finder.clear();
                    ctx.getSource().sendFeedback(Text.literal("Cleared."));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(ClientCommandManager.literal("reload").executes(ctx -> {
                    config = BaseScoutConfig.load();
                    finder = new BaseFinder(config);
                    ctx.getSource().sendFeedback(Text.literal("Config reloaded. (Re-enter chunks to rescan.)"));
                    return Command.SINGLE_SUCCESS;
                }))
                .then(ClientCommandManager.literal("threshold")
                    .then(ClientCommandManager.argument("n", IntegerArgumentType.integer(1, 500))
                        .executes(ctx -> {
                            config.alertThreshold = IntegerArgumentType.getInteger(ctx, "n");
                            config.save();
                            ctx.getSource().sendFeedback(Text.literal("Threshold = " + config.alertThreshold));
                            return Command.SINGLE_SUCCESS;
                        })))));
    }
}
