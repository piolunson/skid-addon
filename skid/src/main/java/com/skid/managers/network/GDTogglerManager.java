package com.skid.managers.network;

import com.skid.systems.config.SkidConfig;
import com.skid.systems.modules.misc.SkidDiscord;
import com.skid.utils.SkidChatUtils;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.orbit.EventHandler;

public class GDTogglerManager {

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (!Modules.get().isActive(SkidDiscord.class) && SkidConfig.get().skidDiscord.get()) {
            Modules.get().get(SkidDiscord.class).toggle();
            SkidChatUtils.sendInfo("Why would you turn it off?");
        }
    }

}
