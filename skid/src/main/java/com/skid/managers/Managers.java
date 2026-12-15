package com.skid.managers;

import com.skid.core.sound.SoundManager;
import com.skid.managers.anticheat.AntiCheatManager;
import com.skid.managers.combat.CombatManager;
import com.skid.managers.combat.PearlManager;
import com.skid.managers.combat.TotemManager;
import com.skid.managers.network.GDTogglerManager;
import com.skid.managers.network.NetworkManager;
import com.skid.managers.player.InteractionManager;
import com.skid.managers.player.InventoryManager;
import com.skid.managers.player.MovementManager;
import com.skid.managers.player.PositionManager;
import com.skid.managers.player.rotation.RotationManager;
import com.skid.managers.world.BlockManager;
import com.skid.managers.world.SocialManager;
import com.skid.managers.world.tick.TickManager;
import com.skid.render.Render3DEngine;

import static meteordevelopment.meteorclient.MeteorClient.*;

public class Managers {

    public static final CombatManager COMBAT = new CombatManager();
    public static final Render3DEngine ENGINE3D = new Render3DEngine();
    public static final BlockManager BLOCK = new BlockManager();
    public static final InventoryManager INVENTORY = new InventoryManager();
    public static final NetworkManager NETWORK = new NetworkManager();
    public static final TotemManager TOTEM = new TotemManager();
    public static final InteractionManager INTERACT = new InteractionManager();
    public static final MovementManager MOVEMENT = new MovementManager();
    public static final RotationManager ROTATION = new RotationManager();
    public static final PositionManager POSITION = new PositionManager();
    public static final AntiCheatManager ANTICHEAT = new AntiCheatManager();
    public static final TickManager TICK = new TickManager();
    public static final SocialManager SOCIAL = new SocialManager();
    public static final PearlManager PEARL = new PearlManager();
    public static final SoundManager SOUND = new SoundManager();

    public static void subscribe() {
        EVENT_BUS.subscribe(COMBAT);
        EVENT_BUS.subscribe(ENGINE3D);
        EVENT_BUS.subscribe(BLOCK);
        EVENT_BUS.subscribe(INVENTORY);
        EVENT_BUS.subscribe(NETWORK);
        EVENT_BUS.subscribe(TOTEM);
        EVENT_BUS.subscribe(MOVEMENT);
        EVENT_BUS.subscribe(INTERACT);
        EVENT_BUS.subscribe(new GDTogglerManager());
        EVENT_BUS.subscribe(ROTATION);
        EVENT_BUS.subscribe(POSITION);
        EVENT_BUS.subscribe(ANTICHEAT);
        EVENT_BUS.subscribe(TICK);
        EVENT_BUS.subscribe(PEARL);
        EVENT_BUS.subscribe(SOCIAL);
        EVENT_BUS.subscribe(SOUND);
    }

    public static void init() {
        subscribe();
    }

}
