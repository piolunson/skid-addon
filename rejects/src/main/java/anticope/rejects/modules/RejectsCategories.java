package anticope.rejects.modules;

import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;

/**
 * Finds the Skid category objects registered by the core addon, so that every
 * Meteor Rejects module is placed into one of the Skid category tabs.
 */
public final class RejectsCategories {
    public static final Category COMBAT = find("Skid Combat");
    public static final Category MISC = find("Skid Misc");
    public static final Category MOVEMENT = find("Skid Movement");
    public static final Category VISUAL = find("Skid Visual");
    public static final Category WORLD = find("Skid World");

    private RejectsCategories() {}

    private static Category find(String name) {
        for (Category category : Modules.loopCategories()) {
            if (category.name.equals(name)) return category;
        }
        throw new IllegalStateException("Skid category not found: " + name);
    }
}
