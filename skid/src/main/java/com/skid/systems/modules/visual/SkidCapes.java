package com.skid.systems.modules.visual;

import com.skid.Skid;
import com.skid.systems.modules.SkidModule;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import net.minecraft.util.Identifier;

import java.util.Set;

public class SkidCapes extends SkidModule {

    private static final Set<String> DEV_NAMES = Set.of(
        "Awakeyv",
        "wuritz",
        "Barnika18",
        "piolunson"
    );

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    public final Setting<Boolean> everyoneConfig = sgGeneral.add(new BoolSetting.Builder()
        .name("Everyone")
        .description("Apply Skid cape to all players.")
        .defaultValue(false)
        .build()
    );

    private final Identifier capeTexture;
    private final Identifier devCapeTexture;

    public SkidCapes() {
        super(Skid.VISUAL, "skid-capes", "The thing");

        this.capeTexture = Identifier.of(Skid.MOD_ID, "textures/cape.png");
        this.devCapeTexture = Identifier.of(Skid.MOD_ID, "textures/cape_dev.png");
    }

    public Identifier getCapeTexture() {return capeTexture;}

    public Identifier getDevCapeTexture() {return devCapeTexture;}

    public boolean isDev(String username) {return DEV_NAMES.contains(username);}
}
