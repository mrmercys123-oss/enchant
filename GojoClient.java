package com.example.gojo.client;

import com.example.gojo.net.ActionPayload;
import com.example.gojo.net.StatePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class GojoClient implements ClientModInitializer {
    private static StatePayload state = new StatePayload(0, 0, 0);
    private final KeyBinding[] keys = new KeyBinding[4];

    public static boolean sixEyesActive() {
        return (state.flags() & 1) != 0 && (state.flags() & 4) != 0;
    }

    @Override
    public void onInitializeClient() {
        String[] names = {"cycle", "use", "infinity", "sixeyes"};
        int[] codes = {GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_G};
        for (int i = 0; i < 4; i++) {
            keys[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                    "key.gojo." + names[i], InputUtil.Type.KEYSYM, codes[i], "category.gojo"));
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (int i = 0; i < 4; i++) {
                while (keys[i].wasPressed()) {
                    if (client.player != null) ClientPlayNetworking.send(new ActionPayload(i));
                }
            }
        });
        // Q: когда героев два или больше, клавиша выброса меняет героя (из инвентаря выбрасывать можно)
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.player == null || client.currentScreen != null || (state.flags() & 32) == 0) return;
            while (client.options.dropKey.wasPressed()) ClientPlayNetworking.send(new ActionPayload(4));
        });
        ClientPlayNetworking.registerGlobalReceiver(StatePayload.ID,
                (payload, context) -> state = payload);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                state = new StatePayload(0, 0, 0));
        HudRenderCallback.EVENT.register((context, tickCounter) -> drawHud(context));
    }

    private static void drawHud(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        int flags = state.flags();
        if ((flags & 25) == 0 || client.options.hudHidden) return;

        int hero = (flags & 16) != 0 ? 2 : (flags & 8) != 0 ? 1 : 0;
        String title = new String[]{"Годжо", "Сукуна", "Сайтама"}[hero];
        int color = new int[]{0xFF6FD6FF, 0xFFFF5050, 0xFFFFD83D}[hero];
        String[] powers = new String[][]{
                {"Hollow Purple", "Blue", "Red"},
                {"Мировой разрез", "Разрез", "Фуга"},
                {"Обычный удар", "Серьёзный удар", "Серия ударов"}}[hero];

        java.util.List<String> extra = new java.util.ArrayList<>();
        if (hero == 0) {
            extra.add((flags & 2) != 0 ? "B Infinity: ВКЛ"
                    : state.cooldown() > 0
                    ? String.format("B Infinity: %d:%02d", state.cooldown() / 60, state.cooldown() % 60)
                    : "B Infinity: выкл");
            extra.add("G Six Eyes: " + (sixEyesActive() ? "ВКЛ" : "выкл"));
        }
        if (hero != 1) extra.add("Полёт: двойной прыжок");
        if ((flags & 32) != 0) extra.add("Q: сменить героя");

        int height = 12 * (1 + powers.length + extra.size());
        int x = context.getScaledWindowWidth() - 128;
        int y = context.getScaledWindowHeight() - height - 8;
        context.fill(x - 5, y - 5, x + 124, y + height + 2, 0x90000000);
        context.drawTextWithShadow(client.textRenderer, title, x, y, color);
        for (int i = 0; i < powers.length; i++) {
            y += 12;
            boolean selected = i == state.selected();
            context.drawTextWithShadow(client.textRenderer, (selected ? "> " : "  ") + powers[i],
                    x, y, selected ? color : 0xFFAAAAAA);
        }
        for (String line : extra) {
            y += 12;
            context.drawTextWithShadow(client.textRenderer, line, x, y, 0xFFFFFFFF);
        }
    }
}
