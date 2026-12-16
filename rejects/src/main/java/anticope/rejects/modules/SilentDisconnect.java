package anticope.rejects.modules;

import anticope.rejects.MeteorRejectsAddon;
import meteordevelopment.meteorclient.systems.modules.Module;

public class SilentDisconnect extends Module {
    public SilentDisconnect() {
        super(RejectsCategories.MISC, "silent-disconnect", "Won't show a disconnect screen when you disconnect.");
    }
}
