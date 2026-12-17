package we.arketamine.christmasgift;

import com.mojang.logging.LogUtils;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Modules;
import org.slf4j.Logger;
import we.arketamine.christmasgift.modules.Disabler;
import we.arketamine.christmasgift.modules.MaceKill;
import we.arketamine.christmasgift.modules.TridentFly;
import we.arketamine.christmasgift.modules.mace.MaceFlightController;

/**
 * Christmas Gift Meteor Client addon entrypoint registering {@link TridentFly}, {@link Disabler}, and {@link MaceKill}.
 */
public class ChristmasGiftAddon extends MeteorAddon {
    public static final Logger LOG = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        LOG.info("Initializing Christmas Gift addon");
        MaceFlightController.init();
        Modules.get().add(new TridentFly());
        Modules.get().add(new Disabler());
        Modules.get().add(new MaceKill());
    }

    @Override
    public String getPackage() {
        return "we.arketamine.christmasgift";
    }
}
