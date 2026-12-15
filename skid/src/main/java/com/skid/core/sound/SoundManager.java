package com.skid.core.sound;

import com.skid.systems.config.SkidConfig;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public class SoundManager {

    public static final Identifier GUI_HOVER_ID = Identifier.of("skid:gui_hover");
    public static final SoundEvent GUI_HOVER = SoundEvent.of(GUI_HOVER_ID);

    public static final Identifier GUI_CLICK_LEFT_ID = Identifier.of("skid:gui_click_left");
    public static final SoundEvent GUI_CLICK_LEFT = SoundEvent.of(GUI_CLICK_LEFT_ID);

    public static final Identifier GUI_CLICK_RIGHT_ID = Identifier.of("skid:gui_click_right");
    public static final SoundEvent GUI_CLICK_RIGHT = SoundEvent.of(GUI_CLICK_RIGHT_ID);

    public static final Identifier VINE_ID = Identifier.of("skid:vine");
    public static final SoundEvent VINE = SoundEvent.of(VINE_ID);

    public static final Identifier SCREAM_ID = Identifier.of("skid:scream");
    public static final SoundEvent SCREAM = SoundEvent.of(SCREAM_ID);

    public static final Identifier VERSTAPPEN_ID = Identifier.of("skid:verstappen");
    public static final SoundEvent VERSTAPPEN = SoundEvent.of(VERSTAPPEN_ID);

    public static final Identifier HAMBURGER_ID = Identifier.of("skid:hamburger");
    public static final SoundEvent HAMBURGER = SoundEvent.of(HAMBURGER_ID);

    public static final Identifier BLACK_ID = Identifier.of("skid:blackperson");
    public static final SoundEvent BLACK = SoundEvent.of(BLACK_ID);

    public static final Identifier KEYPRESS_ID = Identifier.of("skid:keypress");
    public static final SoundEvent KEYPRESS = SoundEvent.of(KEYPRESS_ID);

    public static final Identifier KIWI_ID = Identifier.of("skid:kiwi");
    public static final SoundEvent KIWI = SoundEvent.of(KIWI_ID);

    public void playUISound(SoundEvent sound, float volume, float pitch) {
        mc.getSoundManager().play(
            net.minecraft.client.sound.PositionedSoundInstance.master(sound, pitch, volume)
        );
    }
    public void playSound(SoundEvent sound) {
        if (mc.player != null && mc.world != null && SkidConfig.get() != null) {
            mc.player.playSound(sound, (float) SkidConfig.get().globalVolume.get() / 100f, 1f);
        }
    }

    public void playSound(SoundEvent sound, int volume) {
        if (mc.player != null && mc.world != null) {
            mc.player.playSound(sound, volume / 100f, 1f);
        }
    }

    public void playSound(SoundEvent sound, int volume, float pitch) {
        if (mc.player != null && mc.world != null) {
            mc.player.playSound(sound, volume / 100f, pitch);
        }
    }

    public static void init() {
        Registry.register(Registries.SOUND_EVENT, VINE_ID, VINE);
        Registry.register(Registries.SOUND_EVENT, SCREAM_ID, SCREAM);
        Registry.register(Registries.SOUND_EVENT, VERSTAPPEN_ID, VERSTAPPEN);
        Registry.register(Registries.SOUND_EVENT, HAMBURGER_ID, HAMBURGER);
        Registry.register(Registries.SOUND_EVENT, BLACK_ID, BLACK);
        Registry.register(Registries.SOUND_EVENT, KEYPRESS_ID, KEYPRESS);
        Registry.register(Registries.SOUND_EVENT, KIWI_ID, KIWI);
        Registry.register(Registries.SOUND_EVENT, GUI_HOVER_ID, GUI_HOVER);
        Registry.register(Registries.SOUND_EVENT, GUI_CLICK_LEFT_ID, GUI_CLICK_LEFT);
        Registry.register(Registries.SOUND_EVENT, GUI_CLICK_RIGHT_ID, GUI_CLICK_RIGHT);
    }

}
