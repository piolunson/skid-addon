package com.skid.systems.screens;

import com.skid.systems.config.CategoryCustomizerConfig;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.WindowScreen;
import meteordevelopment.meteorclient.gui.widgets.containers.WTable;
import meteordevelopment.meteorclient.gui.widgets.input.WIntEdit;
import meteordevelopment.meteorclient.gui.widgets.input.WTextBox;
import meteordevelopment.meteorclient.gui.widgets.pressable.WButton;
import meteordevelopment.meteorclient.gui.widgets.pressable.WCheckbox;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;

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

        add(theme.label("Show, rename and resize every Meteor category. Size 0 = auto.")).expandX();
        add(theme.horizontalSeparator()).expandX();

        WTable table = add(theme.table()).expandX().minWidth(480).widget();
        table.add(theme.label("Show"));
        table.add(theme.label("Category"));
        table.add(theme.label("Custom name"));
        table.add(theme.label("Size"));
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
                .minWidth(150).expandX().widget();
            Runnable applyName = () -> {
                config.setCustomName(originalName, name.get());
                config.save();
            };
            name.action = applyName;
            name.actionOnUnfocused = applyName;

            WIntEdit size = table.add(theme.intEdit(
                    config.getSize(originalName), 0, CategoryCustomizerConfig.MAX_SIZE,
                    0, CategoryCustomizerConfig.MAX_SIZE))
                .minWidth(180).widget();
            size.action = () -> config.setSize(originalName, size.get());
            size.actionOnRelease = () -> {
                config.setSize(originalName, size.get());
                config.save();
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
}
