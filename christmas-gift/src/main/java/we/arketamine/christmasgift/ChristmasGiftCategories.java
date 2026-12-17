package we.arketamine.christmasgift;

import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;

/**
 * Finds the Skid category objects registered by the core addon, so that every
 * Christmas Gift module is placed into one of the Skid category tabs.
 */
public final class ChristmasGiftCategories {
    public static final Category COMBAT = find("Skid Combat");
    public static final Category MOVEMENT = find("Skid Movement");

    private ChristmasGiftCategories() {}

    private static Category find(String name) {
        for (Category category : Modules.loopCategories()) {
            if (category.name.equals(name)) return category;
        }
        throw new IllegalStateException("Skid category not found: " + name);
    }
}
