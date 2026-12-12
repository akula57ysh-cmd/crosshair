package com.example.crosshairindicator;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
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
    static final float MAX_STEP = 4f;
    static final float STEP = 0.05f;

    private static boolean enabled = true;
    private static float strength = 0.15f;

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
    }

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

        if (!enabled || me == null || mc.world == null || mc.currentScreen != null) return;
        if (!me.getMainHandStack().isIn(ItemTags.SWORDS)) return;

        PlayerEntity target = null;
        float best = FOV;
        Vec3d eye = me.getEyePos();

        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == me || p.isSpectator() || !p.isAlive()) continue;
            if (me.distanceTo(p) > RANGE || !me.canSee(p)) continue;

            Vec3d to = p.getBoundingBox().getCenter().subtract(eye);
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
        float dYaw = MathHelper.wrapDegrees(yawTo(to) - me.getYaw()) * strength;
        float dPitch = (pitchTo(to) - me.getPitch()) * strength;
        dYaw = MathHelper.clamp(dYaw, -MAX_STEP, MAX_STEP);
        dPitch = MathHelper.clamp(dPitch, -MAX_STEP, MAX_STEP);

        me.setYaw(me.getYaw() + dYaw);
        me.setPitch(MathHelper.clamp(me.getPitch() + dPitch, -90f, 90f));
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
