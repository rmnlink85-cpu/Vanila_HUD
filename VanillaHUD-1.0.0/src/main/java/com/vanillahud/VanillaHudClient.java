package com.vanillahud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.registry.RegistryKey;
import net.minecraft.world.biome.Biome;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

public class VanillaHudClient implements ClientModInitializer {
    private static boolean hudEnabled = true;
    private static KeyBinding toggleHudKey;

    @Override
    public void onInitializeClient() {
        toggleHudKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.vanillahud.toggle",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_H,
                "category.vanillahud"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleHudKey.wasPressed()) {
                hudEnabled = !hudEnabled;
            }
        });

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            if (hudEnabled) renderHud(drawContext, MinecraftClient.getInstance());
        });
    }

    private static void renderHud(DrawContext context, MinecraftClient client) {
        PlayerEntity player = client.player;
        if (player == null || client.world == null || client.options.hudHidden) return;

        int x = 8;
        int y = 8;
        int panelWidth = 176;
        int panelHeight = 67;
        context.fill(x, y, x + panelWidth, y + panelHeight, 0x990B0D12);
        context.fill(x, y, x + 2, y + panelHeight, 0xFFE0B34F);

        BlockPos pos = player.getBlockPos();
        Direction facing = player.getHorizontalFacing();
        String direction = switch (facing) {
            case NORTH -> "Север";
            case SOUTH -> "Юг";
            case EAST -> "Восток";
            case WEST -> "Запад";
            default -> facing.getName();
        };

        String biomeName = "Неизвестно";
        try {
            Optional<RegistryKey<Biome>> biomeKey = client.world.getBiome(pos).getKey();
            if (biomeKey.isPresent()) biomeName = biomeKey.get().getValue().getPath();
        } catch (Exception ignored) {
        }

        int white = 0xFFF2F2F2;
        int muted = 0xFFB7B7B7;
        context.drawTextWithShadow(client.textRenderer, "VANILLA HUD", x + 9, y + 7, 0xFFE8C36A);
        context.drawTextWithShadow(client.textRenderer,
                String.format("X: %d   Y: %d   Z: %d", pos.getX(), pos.getY(), pos.getZ()),
                x + 9, y + 21, white);
        context.drawTextWithShadow(client.textRenderer, "Направление: " + direction,
                x + 9, y + 34, muted);
        context.drawTextWithShadow(client.textRenderer, "Биом: " + biomeName,
                x + 9, y + 47, muted);

        renderTargetBlock(context, client, x, y + panelHeight + 5);
        renderStatusTip(context, client, x, y + panelHeight + 19);
    }

    private static void renderTargetBlock(DrawContext context, MinecraftClient client, int x, int y) {
        if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            String blockName = client.world.getBlockState(hit.getBlockPos()).getBlock().getName().getString();
            int width = Math.min(230, client.textRenderer.getWidth(blockName) + 14);
            context.fill(x, y, x + width, y + 15, 0x990B0D12);
            context.drawTextWithShadow(client.textRenderer, blockName, x + 7, y + 4, 0xFFFFFFFF);
        }
    }

    private static void renderStatusTip(DrawContext context, MinecraftClient client, int x, int y) {
        PlayerEntity player = client.player;
        String tip = null;
        if (player.getHealth() <= 6.0f) {
            tip = "Совет: здоровье на исходе — будь осторожен!";
        } else if (player.getHungerManager().getFoodLevel() <= 6) {
            tip = "Совет: пора пополнить запас еды.";
        } else if (player.getMainHandStack().isDamageable()
                && player.getMainHandStack().getMaxDamage() - player.getMainHandStack().getDamage() <= 8) {
            tip = "Совет: предмет в руке почти сломан.";
        }

        if (tip != null) {
            int width = Math.min(300, client.textRenderer.getWidth(tip) + 14);
            context.fill(x, y, x + width, y + 15, 0xAA332411);
            context.drawTextWithShadow(client.textRenderer, tip, x + 7, y + 4, 0xFFFFD27A);
        }
    }
}
