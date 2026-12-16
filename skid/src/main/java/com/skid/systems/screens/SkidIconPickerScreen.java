package com.skid.systems.screens;

import com.skid.systems.config.CategoryCustomizerConfig;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.WindowScreen;
import meteordevelopment.meteorclient.gui.widgets.WItemWithLabel;
import meteordevelopment.meteorclient.gui.widgets.containers.WTable;
import meteordevelopment.meteorclient.gui.widgets.input.WTextBox;
import meteordevelopment.meteorclient.gui.widgets.pressable.WButton;
import meteordevelopment.meteorclient.utils.misc.Names;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;

public class SkidIconPickerScreen extends WindowScreen {
    private final CategoryCustomizerConfig config;
    private final String categoryName;

    private WTable table;
    private String filterText = "";

    public SkidIconPickerScreen(GuiTheme theme, String categoryName) {
        super(theme, "Select icon: " + categoryName);
        this.config = CategoryCustomizerConfig.get();
        this.categoryName = categoryName;
    }

    @Override
    public void initWidgets() {
        if (config == null) {
            add(theme.label("Category customizer config is not loaded.")).expandX();
            add(theme.button("Close")).expandX().widget().action = this::close;
            return;
        }

        WTextBox filter = add(theme.textBox("")).minWidth(400).expandX().widget();
        filter.setFocused(true);
        filter.action = () -> {
            filterText = filter.get().trim().toLowerCase();
            table.clear();
            initTable();
        };

        WButton reset = add(theme.button("Use default icon")).expandX().widget();
        reset.action = () -> {
            config.setIcon(categoryName, "");
            config.save();
            close();
        };

        table = add(theme.table()).expandX().widget();
        initTable();
    }

    private void initTable() {
        for (Item item : Registries.ITEM) {
            if (item == Items.AIR) continue;

            String id = Registries.ITEM.getId(item).getPath();
            String name = Names.get(item);
            if (!filterText.isEmpty()
                && !id.toLowerCase().contains(filterText)
                && !name.toLowerCase().contains(filterText)) continue;

            WItemWithLabel itemLabel = theme.itemWithLabel(item.getDefaultStack(), name);
            table.add(itemLabel);

            WButton select = table.add(theme.button("Select")).expandCellX().right().widget();
            select.action = () -> {
                config.setIcon(categoryName, Registries.ITEM.getId(item).toString());
                config.save();
                close();
            };

            table.row();
        }
    }
}
