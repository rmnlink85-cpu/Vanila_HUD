package com.vanillahud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.world.Heightmap;
import org.lwjgl.glfw.GLFW;

public class VanillaHudClient implements ClientModInitializer {
    private static KeyBinding toggleHud;
    private static boolean hudEnabled = true;
    private static float mapAngle = 0;

    @Override
    public void onInitializeClient() {
        toggleHud = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.vanilla_hud.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H,
            "category.vanilla_hud"
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleHud.wasPressed()) hudEnabled = !hudEnabled;
            if (client.player != null) {
                float target = client.player.getYaw();
                mapAngle = MathHelper.lerpAngleDegrees(0.22f, mapAngle, target);
            }
        });
        HudRenderCallback.EVENT.register((draw, tickCounter) -> renderHud(MinecraftClient.getInstance(), draw));
    }

    private void renderHud(MinecraftClient mc, DrawContext draw) {
        if (!hudEnabled || mc.player == null || mc.world == null || mc.options.hudHidden) return;
        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        var p = mc.player;

        // Vanilla-style compact information panel.
        int x = 8, y = 8, w = 148, h = 48;
        panel(draw, x, y, w, h);
        String biome = mc.world.getBiome(p.getBlockPos()).getKey()
            .map(key -> key.getValue().getPath().replace('_', ' ')).orElse("unknown");
        draw.drawText(mc.textRenderer, "XYZ  " + p.getBlockX() + "  " + p.getBlockY() + "  " + p.getBlockZ(), x+7, y+6, 0xFFFFFF, false);
        draw.drawText(mc.textRenderer, "Facing  " + direction(p.getYaw()), x+7, y+18, 0xE0E0E0, false);
        draw.drawText(mc.textRenderer, "Biome  " + trim(biome, 18), x+7, y+30, 0xB8D7B0, false);

        renderMinimap(mc, draw, sw - 82, 82);

        // Contextual block helper.
        if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            BlockState state = mc.world.getBlockState(pos);
            String name = state.getBlock().getName().getString();
            int bx = 8, by = sh - 34;
            panel(draw, bx, by, Math.min(230, mc.textRenderer.getWidth(name)+18), 25);
            draw.drawText(mc.textRenderer, name, bx+8, by+8, 0xFFFFFF, false);
        }

        // Survival hints: only show when useful.
        String hint = null;
        if (p.getHealth() <= 6.0f) hint = "Tip: health is low — find a safe place";
        else if (p.getHungerManager().getFoodLevel() <= 6) hint = "Tip: hunger is low — eat something";
        else if (p.getMainHandStack().isDamageable() &&
                 p.getMainHandStack().getMaxDamage()-p.getMainHandStack().getDamage() <= 8)
            hint = "Tip: your held tool is nearly broken";
        if (hint != null) {
            int tw = mc.textRenderer.getWidth(hint) + 16;
            int tx = (sw-tw)/2;
            panel(draw, tx, sh-58, tw, 25);
            draw.drawText(mc.textRenderer, hint, tx+8, sh-50, 0xFFFFAA, false);
        }

        // Small inventory durability helper.
        if (!p.getMainHandStack().isEmpty() && p.getMainHandStack().isDamageable()) {
            int remaining = p.getMainHandStack().getMaxDamage()-p.getMainHandStack().getDamage();
            draw.drawText(mc.textRenderer, "Durability: " + remaining + "/" +
                p.getMainHandStack().getMaxDamage(), 8, sh-48, 0xFFFFFF, false);
        }
    }

    private void renderMinimap(MinecraftClient mc, DrawContext draw, int cx, int cy) {
        final int radius = 34;
        BlockPos player = mc.player.getBlockPos();
        double yaw = Math.toRadians(mapAngle);
        // Circular clipped pixel map; north/world axes rotate with player.
        for (int py=-radius; py<=radius; py+=2) {
            for (int px=-radius; px<=radius; px+=2) {
                if (px*px+py*py > radius*radius) continue;
                double rx = px*Math.cos(yaw) - py*Math.sin(yaw);
                double rz = px*Math.sin(yaw) + py*Math.cos(yaw);
                int wx = player.getX() + (int)Math.round(rx/2.0);
                int wz = player.getZ() + (int)Math.round(rz/2.0);
                int color = 0xFF526B43;
                try {
                    int top = mc.world.getTopY(Heightmap.Type.WORLD_SURFACE, wx, wz)-1;
                    BlockState state = mc.world.getBlockState(new BlockPos(wx, top, wz));
                    color = mapColor(state);
                } catch (Exception ignored) {}
                draw.fill(cx+px, cy+py, cx+px+2, cy+py+2, color);
            }
        }
        // Dark ring and player marker.
        for (int a=0; a<360; a+=3) {
            double r = Math.toRadians(a);
            int px = cx + (int)(Math.cos(r)*radius);
            int py = cy + (int)(Math.sin(r)*radius);
            draw.fill(px-1, py-1, px+2, py+2, 0xDD202020);
        }
        draw.fill(cx-2, cy-2, cx+3, cy+3, 0xFFFFD34E);
        draw.fill(cx-1, cy-1, cx+2, cy+2, 0xFFFFFFFF);
    }

    private int mapColor(BlockState state) {
        String id = state.getBlock().getTranslationKey();
        if (id.contains("water")) return 0xFF315F9C;
        if (id.contains("lava")) return 0xFFE36B24;
        if (id.contains("leaves")) return 0xFF315D35;
        if (id.contains("grass") || id.contains("moss")) return 0xFF638B45;
        if (id.contains("sand")) return 0xFFC9B77A;
        if (id.contains("snow") || id.contains("ice")) return 0xFFE2EDF2;
        if (id.contains("stone") || id.contains("deepslate")) return 0xFF777777;
        if (id.contains("log") || id.contains("wood")) return 0xFF765438;
        return 0xFF887B68;
    }

    private void panel(DrawContext d, int x, int y, int w, int h) {
        d.fill(x, y, x+w, y+h, 0x990B0B0B);
        d.fill(x, y, x+w, y+1, 0x88777777);
        d.fill(x, y+h-1, x+w, y+h, 0x88777777);
        d.fill(x, y, x+1, y+h, 0x88777777);
        d.fill(x+w-1, y, x+w, y+h, 0x88777777);
    }
    private String direction(float yaw) {
        String[] dirs = {"South", "South-West", "West", "North-West", "North", "North-East", "East", "South-East"};
        return dirs[Math.floorMod(Math.round(yaw/45f), 8)];
    }
    private String trim(String s, int n) { return s.length() > n ? s.substring(0,n) + "…" : s; }
}
