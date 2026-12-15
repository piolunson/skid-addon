package com.skid.systems.modules.misc;

import com.skid.Skid;
import com.skid.systems.modules.SkidModule;
import com.skid.systems.settings.playerlist.PlayerListGroupSetting;
import com.skid.systems.settings.playerlist.PlayerListGroup;
import com.skid.utils.collection.Message;
import com.skid.utils.collection.MessageTickQueue;
import com.mojang.authlib.GameProfile;
import meteordevelopment.meteorclient.events.game.GameJoinedEvent;
import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

public class SkidWelcome extends SkidModule {

    //private final List<Message> messageQueue = new LinkedList<>();
    //private int timer = 0;
    private Set<UUID> onlinePlayers = new HashSet<>();

    private ArrayList<PlayerListGroup> groupsList = new ArrayList<>();
    private ArrayList<String> namesList = new ArrayList<>();

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<List<PlayerListGroup>> groups = sgGeneral.add(new PlayerListGroupSetting.Builder()
        .name("Groups")
        .description("sdasdjgewqjhgfjhgewjhfg ew gfjhewgfhjgwehjf gjhwe few")
        .onChanged(this::refreshList)
        .build()
    );

    private final Setting<Integer> tickDelay = sgGeneral.add(new IntSetting.Builder()
        .name("Delay")
        .description("tick delay between the messages.")
        .defaultValue(0)
        .min(0)
        .sliderRange(0, 100)
        .onChanged(this::refreshTimer)
        .build()
    );

    private final MessageTickQueue queue = new MessageTickQueue(tickDelay.get());

    @Override
    public void onActivate() {
        onlinePlayers.clear();
    }

    public SkidWelcome() {
        super(Skid.MISC, "skid-welcome", "i love kiwi. i love kiwi. i love kiwi. i love kiwi. i love kiwi.");
    }

    @EventHandler
    private void onGameJoined(GameJoinedEvent event) {
        if (mc.player == null && mc.world == null) return;
        onlinePlayers.clear();
        mc.getNetworkHandler().getPlayerList().iterator().forEachRemaining(p -> {
            if (p.getProfile() != null) onlinePlayers.add(p.getProfile().id());
        });
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        onlinePlayers.clear();
    }

    /*@EventHandler(priority = EventPriority.HIGHEST)
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null && mc.world == null) return;
        if (messageQueue.isEmpty()) return;

        timer++;

        if (timer >= tickDelay.get()) {
            Message msg = messageQueue.get(0);
            ChatUtils.sendPlayerMsg(msg.message);
            timer = 0;

            if (msg.kill) messageQueue.clear();
            else messageQueue.removeFirst();
        }
    }*/

    @EventHandler
    private void onReceivePacket(PacketEvent.Receive event) {
        if (event.packet instanceof PlayerListS2CPacket pac) {
            pac.getEntries().forEach(entry -> {
                GameProfile profile = entry.profile();
                if (profile == null) return;

                String name = profile.name();
                if (!namesList.contains(name)) return;
                UUID playerUuid = profile.id();

                if (!pac.getActions().contains(PlayerListS2CPacket.Action.ADD_PLAYER)
                    && playerUuid != null && !onlinePlayers.contains(playerUuid)) return;

                handleMessage(name);
                onlinePlayers.add(playerUuid);
            });
        }
    }

    private void handleMessage(String name) {
        if (mc.world == null) return;

        AtomicReference<String> atomicMSG = new AtomicReference<>("");
        groupsList.forEach(group -> {
            if (group.containsPlayer(name)) {
                if (group.isEnabled()) atomicMSG.set(group.getMessage());
            }
        });

        if (atomicMSG.get() == "") return;

        String toSend = atomicMSG.get();
        toSend = toSend.contains("<NAME>") ? toSend.replace("<NAME>", name) : toSend;

        Message msg = new Message(toSend, false);
        queue.addMessage(msg);
    }

    public void refreshList(List<PlayerListGroup> newGroups) {
        groupsList.clear();
        groupsList.addAll(newGroups);

        namesList.clear();
        newGroups.forEach(group -> {
            if (group.getPlayers().isEmpty()) return;

            group.getPlayers().forEach(player -> {
                namesList.add(player.getName());
            });
        });
    }

    private void refreshTimer(int value) {
        queue.setDelay(value);
    }


}
