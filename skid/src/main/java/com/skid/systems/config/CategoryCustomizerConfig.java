package com.skid.systems.config;

import meteordevelopment.meteorclient.systems.System;
import meteordevelopment.meteorclient.systems.Systems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public class CategoryCustomizerConfig extends System<CategoryCustomizerConfig> {
    public static final int MAX_SIZE = 400;

    /** Set while the customizer measures the auto width of a category window. */
    public static boolean measuringAutoSize = false;

    public static class Entry {
        public boolean visible = true;
        public String customName = "";
        public int size = 0;
        public String icon = "";
    }

    private final Map<String, Entry> entries = new HashMap<>();
    private int revision = 0;

    public CategoryCustomizerConfig() {
        super("skid-category-customizer");
    }

    public static CategoryCustomizerConfig get() {
        return Systems.get(CategoryCustomizerConfig.class);
    }

    public boolean isVisible(String categoryName) {
        Entry entry = entries.get(categoryName);
        return entry == null || entry.visible;
    }

    public String getCustomName(String categoryName) {
        Entry entry = entries.get(categoryName);
        return entry == null || entry.customName == null ? "" : entry.customName;
    }

    public String getDisplayName(String categoryName) {
        String customName = getCustomName(categoryName);
        return customName.isBlank() ? categoryName : customName;
    }

    public int getSize(String categoryName) {
        Entry entry = entries.get(categoryName);
        return entry == null ? 0 : entry.size;
    }

    public String getIcon(String categoryName) {
        Entry entry = entries.get(categoryName);
        return entry == null || entry.icon == null ? "" : entry.icon;
    }

    public ItemStack getIconStack(String categoryName, ItemStack fallback) {
        String id = getIcon(categoryName);
        if (id.isEmpty()) return fallback;

        Identifier identifier = Identifier.tryParse(id);
        if (identifier == null) return fallback;

        Optional<Item> item = Registries.ITEM.getOptionalValue(identifier);
        return item.map(Item::getDefaultStack).orElse(fallback);
    }

    public int revision() {
        return revision;
    }

    public void setVisible(String categoryName, boolean visible) {
        Entry entry = entry(categoryName);
        if (entry.visible == visible) return;
        entry.visible = visible;
        revision++;
    }

    public void setCustomName(String categoryName, String customName) {
        String value = customName == null ? "" : customName;
        Entry entry = entry(categoryName);
        if (value.equals(entry.customName)) return;
        entry.customName = value;
        revision++;
    }

    public void setSize(String categoryName, int size) {
        int value = Math.max(0, Math.min(MAX_SIZE, size));
        Entry entry = entry(categoryName);
        if (entry.size == value) return;
        entry.size = value;
        revision++;
    }

    public void setIcon(String categoryName, String icon) {
        String value = icon == null ? "" : icon.trim().toLowerCase(Locale.ROOT);
        if (!value.isEmpty() && !value.contains(":")) value = "minecraft:" + value;

        Entry entry = entry(categoryName);
        if (value.equals(entry.icon)) return;
        entry.icon = value;
        revision++;
    }

    public void resetAll() {
        entries.clear();
        revision++;
    }

    private Entry entry(String categoryName) {
        return entries.computeIfAbsent(categoryName, key -> new Entry());
    }

    @Override
    public NbtCompound toTag() {
        NbtCompound tag = new NbtCompound();
        NbtCompound categories = new NbtCompound();

        for (Map.Entry<String, Entry> mapEntry : entries.entrySet()) {
            Entry entry = mapEntry.getValue();
            boolean defaultName = entry.customName == null || entry.customName.isEmpty();
            boolean defaultIcon = entry.icon == null || entry.icon.isEmpty();
            if (entry.visible && defaultName && entry.size == 0 && defaultIcon) continue;

            NbtCompound entryTag = new NbtCompound();
            entryTag.putBoolean("visible", entry.visible);
            entryTag.putString("name", entry.customName == null ? "" : entry.customName);
            entryTag.putInt("size", entry.size);
            entryTag.putString("icon", entry.icon == null ? "" : entry.icon);
            categories.put(mapEntry.getKey(), entryTag);
        }

        tag.put("categories", categories);
        return tag;
    }

    @Override
    public CategoryCustomizerConfig fromTag(NbtCompound tag) {
        entries.clear();
        revision++;

        if (tag.contains("categories")) {
            NbtCompound categories = tag.getCompoundOrEmpty("categories");

            for (String key : categories.getKeys()) {
                NbtCompound entryTag = categories.getCompoundOrEmpty(key);
                Entry entry = new Entry();
                entry.visible = entryTag.getBoolean("visible", true);
                entry.customName = entryTag.getString("name", "");
                entry.size = Math.max(0, Math.min(MAX_SIZE, entryTag.getInt("size", 0)));
                entry.icon = entryTag.getString("icon", "");
                entries.put(key, entry);
            }
        }

        return this;
    }
}
