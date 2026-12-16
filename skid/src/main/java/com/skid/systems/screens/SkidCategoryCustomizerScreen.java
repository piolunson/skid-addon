package com.skid.systems.screens;

import com.skid.systems.config.CategoryCustomizerConfig;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.WidgetScreen;
import meteordevelopment.meteorclient.gui.WindowScreen;
import meteordevelopment.meteorclient.gui.screens.ModulesScreen;
import meteordevelopment.meteorclient.gui.widgets.WItem;
import meteordevelopment.meteorclient.gui.widgets.containers.WHorizontalList;
import meteordevelopment.meteorclient.gui.widgets.containers.WTable;
import meteordevelopment.meteorclient.gui.widgets.containers.WWindow;
import meteordevelopment.meteorclient.gui.widgets.input.WIntEdit;
import meteordevelopment.meteorclient.gui.widgets.input.WTextBox;
import meteordevelopment.meteorclient.gui.widgets.pressable.WButton;
import meteordevelopment.meteorclient.gui.widgets.pressable.WCheckbox;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Field;
import java.util.List;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public class SkidCategoryCustomizerScreen extends WindowScreen {
    private final CategoryCustomizerConfig config;

    public SkidCategoryCustomizerScreen(GuiTheme theme) {
        super(theme, "Category Customizer");
        this.config = CategoryCustomizerConfig.get();
    }

    @Override
    public void initWidgets() {
        if (config == null) {
            add(theme.label("Category customizer config is not loaded.")).expandX();
            add(theme.button("Close")).expandX().widget().action = this::close;
            return;
        }

        add(theme.label("Show, rename, resize and change the icon of every Meteor category. Size 0 = auto.")).expandX();
        add(theme.horizontalSeparator()).expandX();

        WTable table = add(theme.table()).expandX().minWidth(620).widget();
        table.add(theme.label("Show"));
        table.add(theme.label("Category"));
        table.add(theme.label("Custom name"));
        table.add(theme.label("Size"));
        table.add(theme.label("Auto size"));
        table.add(theme.label("Icon"));
        table.row();

        for (Category category : Modules.loopCategories()) {
            String originalName = category.name;

            WCheckbox show = table.add(theme.checkbox(config.isVisible(originalName))).widget();
            show.action = () -> {
                config.setVisible(originalName, show.checked);
                config.save();
            };

            table.add(theme.label(originalName));

            WTextBox name = table.add(theme.textBox(config.getCustomName(originalName), originalName))
                .minWidth(120).expandX().widget();
            Runnable applyName = () -> {
                config.setCustomName(originalName, name.get());
                config.save();
            };
            name.action = applyName;
            name.actionOnUnfocused = applyName;

            WIntEdit size = table.add(theme.intEdit(
                    config.getSize(originalName), 0, CategoryCustomizerConfig.MAX_SIZE,
                    0, CategoryCustomizerConfig.MAX_SIZE))
                .minWidth(140).widget();
            size.action = () -> config.setSize(originalName, size.get());
            size.actionOnRelease = () -> {
                config.setSize(originalName, size.get());
                config.save();
            };

            int autoSize = autoSize(originalName);
            table.add(theme.label(autoSize > 0 ? "auto: " + autoSize : "auto"));

            WHorizontalList iconCell = table.add(theme.horizontalList()).widget();
            ItemStack iconStack = config.getIconStack(originalName, category.icon);
            WItem preview = iconCell.add(theme.item(iconStack)).widget();
            WButton pick = iconCell.add(theme.button("Pick")).widget();
            pick.action = () -> {
                SkidIconPickerScreen picker = new SkidIconPickerScreen(theme, originalName);
                picker.onClosed(this::reload);
                mc.setScreen(picker);
            };

            table.row();
        }

        add(theme.horizontalSeparator()).expandX();

        WButton reset = add(theme.button("Reset all")).expandX().widget();
        reset.action = () -> {
            config.resetAll();
            config.save();
            reload();
        };

        add(theme.button("Close")).expandX().widget().action = this::close;
    }

    private int autoSize(String categoryName) {
        ModulesScreen modulesScreen = findModulesScreen();
        if (modulesScreen == null) return -1;

        WWindow window = findWindow(modulesScreen, categoryName);
        if (window == null) return -1;

        CategoryCustomizerConfig.measuringAutoSize = true;
        try {
            window.calculateSize();
            double scale = theme.scale(1);
            return scale <= 0 ? -1 : (int) Math.round(window.width / scale);
        } catch (Exception ignored) {
            return -1;
        } finally {
            CategoryCustomizerConfig.measuringAutoSize = false;
            window.calculateSize();
        }
    }

    private ModulesScreen findModulesScreen() {
        Screen screen = parent;
        while (screen != null) {
            if (screen instanceof ModulesScreen modulesScreen) return modulesScreen;
            if (screen instanceof WidgetScreen widgetScreen) screen = widgetScreen.parent;
            else return null;
        }
        return null;
    }

    private WWindow findWindow(ModulesScreen modulesScreen, String categoryName) {
        try {
            Field controllerField = ModulesScreen.class.getDeclaredField("controller");
            controllerField.setAccessible(true);
            Object controller = controllerField.get(modulesScreen);
            if (controller == null) return null;

            Field windowsField = controller.getClass().getDeclaredField("windows");
            windowsField.setAccessible(true);
            Object value = windowsField.get(controller);
            if (value instanceof List<?> windows) {
                for (Object entry : windows) {
                    if (entry instanceof WWindow window && categoryName.equals(window.id)) return window;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
