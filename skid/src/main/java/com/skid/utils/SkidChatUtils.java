package com.skid.utils;

import meteordevelopment.meteorclient.mixininterface.IChatHud;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Objects;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public class SkidChatUtils {

    private static final String prefix = Formatting.GOLD + "" + Formatting.BOLD + "[Skid]";

    public static void sendInfo(String text) {
        if (mc.world == null) return;

        ChatUtils.forceNextPrefixClass(SkidChatUtils.class);
        String msg = prefix + " " + Formatting.GRAY + text;
        sendMessage(Text.of(msg), Objects.hash("skid-info"));
    }

    public static void sendMessage(String text) {
        if (mc.world == null) return;

        ChatUtils.forceNextPrefixClass(SkidChatUtils.class);
        String msg = prefix + Formatting.RESET + " " + text;
        sendMessage(Text.of(msg), Objects.hash("skid-msg"));
    }

    public static void sendMessage(String text, String id) {
        if (mc.world == null) return;

        ChatUtils.forceNextPrefixClass(SkidChatUtils.class);
        String msg = prefix + Formatting.RESET + " " + text;
        sendMessage(Text.of(msg), Objects.hash(id));
    }

    public static void sendError(String text) {
        if (mc.world == null) return;

        ChatUtils.forceNextPrefixClass(SkidChatUtils.class);
        String msg = prefix + " " + Formatting.RED + text;
        sendMessage(Text.of(msg), Objects.hash("skid-error"));
    }

    public static void sendMessage(Text text, int id) {
        ((IChatHud) mc.inGameHud.getChatHud()).meteor$add(text, id);
    }

}
