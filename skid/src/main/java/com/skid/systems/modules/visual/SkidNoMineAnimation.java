package com.skid.systems.modules.visual;



import com.skid.Skid;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;

public class SkidNoMineAnimation extends Module {

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    public final Setting<Mode> mode = sgGeneral.add(new EnumSetting.Builder<Mode>()
        .name("mode")
        .description("Whose block-breaking animation to hide.")
        .defaultValue(Mode.Everyone)
        .build()
    );

    private final Setting<Boolean> hideParticles = sgGeneral.add(new BoolSetting.Builder()
        .name("hide-particles")
        .description("Also hides the block-breaking particles.")
        .defaultValue(true)
        .build()
    );

    public SkidNoMineAnimation() {
        super(Skid.VISUAL, "skid-no-mine-animation", "Hides the block-breaking (crack) animation.");
    }

    // Used by the mixin to decide whether to cancel a given breaking-info update.
    public boolean shouldCancel(int breakerId) {
        if (!isActive()) return false;

        boolean isSelf = mc.player != null && breakerId == mc.player.getId();

        return switch (mode.get()) {
            case Everyone -> true;
            case OthersOnly -> !isSelf;
            case SelfOnly -> isSelf;
        };
    }

    public boolean hideParticles() {
        return isActive() && hideParticles.get();
    }

    public enum Mode {
        Everyone, OthersOnly, SelfOnly
    }
}
