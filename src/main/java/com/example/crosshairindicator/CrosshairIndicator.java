package com.example.crosshairindicator;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class CrosshairIndicator implements ClientModInitializer {
    static final double RANGE = 4.5;
    static final float FOV = 60f;
    static final float MAX_STEP = 4f;   // градусов за "тик" (1/20 сек)
    static final float STEP = 0.05f;

    private static boolean enabled = true;
    private static float strength = 0.15f;
    private static long lastNanos = 0;

    private static KeyBinding toggleKey, upKey, downKey;

    @Override
    public void onInitializeClient() {
        String cat = "key.categories.crosshairindicator";
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.crosshairindicator.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, cat));
        downKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.crosshairindicator.down", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_COMMA, cat));
        upKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.crosshairindicator.up", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_PERIOD, cat));

        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
        WorldRenderEvents.START.register(ctx -> onFrame(MinecraftClient.getInstance()));
    }

    // Клавиши — раз в тик
    private void onTick(MinecraftClient mc) {
        ClientPlayerEntity me = mc.player;

        while (toggleKey.wasPressed()) {
            enabled = !enabled;
            msg(me, "Crosshair Indicator: " + (enabled ? "ON" : "OFF"));
        }
        while (upKey.wasPressed()) {
            strength = MathHelper.clamp(strength + STEP, 0f, 1f);
            msg(me, "Strength: " + Math.round(strength * 100) + "%");
        }
        while (downKey.wasPressed()) {
            strength = MathHelper.clamp(strength - STEP, 0f, 1f);
            msg(me, "Strength: " + Math.round(strength * 100) + "%");
        }
    }

    // Наведение — каждый кадр
    private void onFrame(MinecraftClient mc) {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0f : (now - lastNanos) / 1_000_000_000f;
        lastNanos = now;
        dt = MathHelper.clamp(dt, 0f, 0.1f);
        float ticks = dt * 20f; // сколько "тиков" прошло за кадр

        ClientPlayerEntity me = mc.player;
        if (!enabled || me == null || mc.world == null || mc.currentScreen != null || ticks <= 0f) return;
        if (!me.getMainHandStack().isIn(ItemTags.SWORDS)) return;

        PlayerEntity target = null;
        float best = FOV;
        Vec3d eye = me.getEyePos();

        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == me || p.isSpectator() || !p.isAlive()) continue;
            if (me.distanceTo(p) > RANGE || !me.canSee(p)) continue;

                    // Целимся в ближайшую к текущему прицелу точку внутри хитбокса
        net.minecraft.util.math.Box box = target.getBoundingBox().contract(0.1, 0.1, 0.1);
        double dist = eye.distanceTo(box.getCenter());
        Vec3d look = me.getRotationVector(me.getPitch(), me.getYaw());
        Vec3d p = eye.add(look.multiply(dist));
        Vec3d aim = new Vec3d(
                MathHelper.clamp(p.x, box.minX, box.maxX),
                MathHelper.clamp(p.y, box.minY, box.maxY),
                MathHelper.clamp(p.z, box.minZ, box.maxZ));
        Vec3d to = aim.subtract(eye);
            float dy = Math.abs(MathHelper.wrapDegrees(yawTo(to) - me.getYaw()));
            float dp = Math.abs(pitchTo(to) - me.getPitch());
            float angle = Math.max(dy, dp);
            if (angle < best) {
                best = angle;
                target = p;
            }
        }
        if (target == null) return;

        Vec3d to = target.getBoundingBox().getCenter().subtract(eye);

        // доля поворота за кадр, не зависит от FPS
        float k = 1f - (float) Math.pow(1f - strength, ticks);
        float maxStep = MAX_STEP * ticks;

        float dYaw = MathHelper.wrapDegrees(yawTo(to) - me.getYaw()) * k;
        float dPitch = (pitchTo(to) - me.getPitch()) * k;
        dYaw = MathHelper.clamp(dYaw, -maxStep, maxStep);
        dPitch = MathHelper.clamp(dPitch, -maxStep, maxStep);

        float newPitch = MathHelper.clamp(me.getPitch() + dPitch, -90f, 90f);
        dPitch = newPitch - me.getPitch();

        me.setYaw(me.getYaw() + dYaw);
        me.setPitch(newPitch);
        me.prevYaw += dYaw;
        me.prevPitch += dPitch;
    }

    private static void msg(ClientPlayerEntity p, String s) {
        if (p != null) p.sendMessage(Text.literal(s), true);
    }

    private static float yawTo(Vec3d d) {
        return (float) (MathHelper.atan2(d.z, d.x) * 180.0 / Math.PI) - 90f;
    }

    private static float pitchTo(Vec3d d) {
        double h = Math.sqrt(d.x * d.x + d.z * d.z);
        return (float) -(MathHelper.atan2(d.y, h) * 180.0 / Math.PI);
    }
    }
