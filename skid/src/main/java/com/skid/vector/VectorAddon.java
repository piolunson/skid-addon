package com.skid.vector;

import com.skid.vector.commands.commands.*;
import com.skid.vector.modules.combat.PacketHoleFill;
import com.skid.vector.modules.combat.SurroundPlus;
import com.skid.vector.modules.misc.*;
import com.skid.vector.modules.movement.*;
import com.skid.vector.modules.player.*;
import com.skid.vector.modules.player.NoSwing;
import com.skid.vector.modules.player.PortalGodMode;
import com.skid.vector.modules.render.HoleRenderer;
import com.skid.vector.modules.render.StrafeDirection;
import com.skid.vector.modules.render.TracersPlus;
import com.skid.vector.modules.render.SkeletonESP;
import com.skid.vector.utils.ExecutorTask;
import meteordevelopment.meteorclient.addons.GithubRepo;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.commands.Commands;
import meteordevelopment.meteorclient.systems.modules.Modules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class VectorAddon extends MeteorAddon {
    public static final Logger LOG = LoggerFactory.getLogger("vector-addon");

    @Override
    public void onInitialize() {
        LOG.info("Initializing Vector Addon...");

        // Initialisation

        ExecutorTask.init();

        // Combat

        Modules.get().add(new PacketHoleFill());
        Modules.get().add(new SurroundPlus());

        // Misc

        Modules.get().add(new AntiScreen());
        Modules.get().add(new NoCollision());
        Modules.get().add(new NoWorldBorder());
        Modules.get().add(new PacketPlace());
        Modules.get().add(new PingSpoof());
        Modules.get().add(new Placeholders());
        Modules.get().add(new AutoPearlThrow());

        // Movement

        Modules.get().add(new EdgeJump());
        Modules.get().add(new EntityFly());
        Modules.get().add(new EntityPhase());
        Modules.get().add(new Fly());
        Modules.get().add(new NoFallPlus());
        Modules.get().add(new PacketDigits());
        Modules.get().add(new PacketFly());
        Modules.get().add(new RubberbandFly());
        Modules.get().add(new SpoofFlight());
        Modules.get().add(new SmartSprint());

        Modules.get().add(new PacketFlyOld());
        Modules.get().add(new TickShift());

        // Player

        Modules.get().add(new AutoRagequit());
        Modules.get().add(new AutoSteal());
        Modules.get().add(new InventoryScroll());
        Modules.get().add(new ItemFramePlacer());
        Modules.get().add(new ItemRelease());
        Modules.get().add(new NoSwing());
        Modules.get().add(new PortalGodMode());

        // Render

        Modules.get().add(new HoleRenderer());
        Modules.get().add(new SkeletonESP());
        Modules.get().add(new StrafeDirection());
        Modules.get().add(new TracersPlus());

        // Commands

        Commands.add(new BookDupeCommand());
        Commands.add(new CenterCommand());
        Commands.add(new DesyncCommand());
        Commands.add(new ItemCommand());
        Commands.add(new PlayerHeadCommand());
        Commands.add(new TeleportCommand());
        Commands.add(new TrashCommand());
        Commands.add(new UUIDCommand());

        // Done Initializing

        LOG.info("Done Initializing Vector Addon...");
    }

    @Override
    public String getWebsite() {
        return "https://github.com/piolunson/skid-addon";
    }

    @Override
    public GithubRepo getRepo() {
        return new GithubRepo("piolunson", "skid-addon");
    }

    public String getPackage() {
        return "com.skid.vector";
    }
}
