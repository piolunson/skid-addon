package com.skid.core;

import com.skid.managers.Managers;
import com.skid.core.sound.SoundManager;
import com.skid.systems.config.SkidConfig;
import com.skid.systems.enemies.Enemies;
import com.skid.utils.math.timer.CacheTimer;
import com.skid.utils.math.timer.Timer;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.entity.EntityAddedEvent;
import meteordevelopment.meteorclient.events.game.ReceiveMessageEvent;
import meteordevelopment.meteorclient.events.meteor.KeyEvent;
import meteordevelopment.meteorclient.utils.misc.input.KeyAction;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Random;

import static com.skid.core.sound.SoundManager.*;
import static meteordevelopment.meteorclient.MeteorClient.mc;

public final class Core {

    private final Timer soundTimer = new CacheTimer();
    private final Random r = new Random();

    public Core() {
        MeteorClient.EVENT_BUS.subscribe(this);
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (!mc.inGameHud.getChatHud().isChatFocused()) return;

        if (event.action == KeyAction.Press && SkidConfig.get().typing.get()) {
            Managers.SOUND.playSound(SoundManager.KEYPRESS, (int) humanizeVolume(0.8f, 1f), humanizePitch(0.8f, 1.2f));
        }
    }

    // these make 'typing' sound more realistic because of random values

    private float humanizePitch(float min, float max) {
        return min + r.nextFloat() * (max - min);
    }

    private float humanizeVolume(float min, float max) {
        float globalTypingVolume = (float) SkidConfig.get().typingVolume.get() / 100f;
        float randomed = (min + r.nextFloat() * (max - min));
        float returnValue = ((randomed * globalTypingVolume) * 100f);

        return returnValue;
    }

    @EventHandler
    public void onMessageReceive(ReceiveMessageEvent event) {
        String message = event.getMessage().getString().toLowerCase();
        SkidConfig cfg = SkidConfig.get();
        if (cfg == null) return;

        if (message.contains("skid") && !message.startsWith("§") && cfg.vineSound.get()) {              // skid
            Managers.SOUND.playSound(VINE, cfg.vineVolume.get());
        } else if (message.contains("verstappen") && cfg.verstappenSound.get()) {                        // verstappen
            Managers.SOUND.playSound(VERSTAPPEN, cfg.verstappenVolume.get());
        } else if ((message.contains("nigga") || message.contains("nigger")) && cfg.blackPerson.get()) { // n
            if (soundTimer.passed(6000)) {
                Managers.SOUND.playSound(BLACK, 10);
                soundTimer.reset();
            }
        } else if (message.contains("kiwi") && cfg.kiwiSound.get()) {                                    // kiwi
            Managers.SOUND.playSound(KIWI, cfg.kiwiVolume.get());
        }
    }

    @EventHandler
    public void onPlayerRender(EntityAddedEvent event) {
        if (!(event.entity instanceof PlayerEntity player)) return;
        if (!Enemies.get().isEnemy(player)) return;

        SkidConfig cfg = SkidConfig.get();
        if (cfg != null && cfg.hamburgerSound.get()) {
            Managers.SOUND.playSound(HAMBURGER, cfg.hamburgerVolume.get());
        }
    }

}
