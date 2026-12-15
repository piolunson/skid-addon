package com.skid.systems.modules.misc;

import com.skid.Skid;
import com.skid.events.network.DecodePacketEvent;
import com.skid.systems.modules.SkidModule;
import meteordevelopment.orbit.EventHandler;

public class NoPacketKick extends SkidModule {

    public NoPacketKick() {
        super(Skid.MISC, "no-packet-kick", "Prevents getting kicked by packets");
    }

    @EventHandler
    public void onDecodePacket(DecodePacketEvent event) {
        event.cancel();
    }

}
