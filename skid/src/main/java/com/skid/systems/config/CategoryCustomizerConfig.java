package com.skid.systems.config;

import meteordevelopment.meteorclient.systems.System;
import meteordevelopment.meteorclient.systems.Systems;
import net.minecraft.nbt.NbtCompound;

import java.util.HashMap;
import java.util.Map;

public class CategoryCustomizerConfig extends System<CategoryCustomizerConfig> {
    public static final int MAX_SIZE = 400;

    public static class Entry {
        public boolean visible = true;
        public String customName = "";
        public int size = 0;
    }

    private final Map<String, Entry> entries = new HashMap<>();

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

    public void setVisible(String categoryName, boolean visible) {
        entry(categoryName).visible = visible;
    }

    public void setCustomName(String categoryName, String customName) {
        entry(categoryName).customName = customName == null ? "" : customName;
    }

    public void setSize(String categoryName, int size) {
        entry(categoryName).size = Math.max(0, Math.min(MAX_SIZE, size));
    }

    public void resetAll() {
        entries.clear();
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
            if (entry.visible && (entry.customName == null || entry.customName.isEmpty()) && entry.size == 0) continue;

            NbtCompound entryTag = new NbtCompound();
            entryTag.putBoolean("visible", entry.visible);
            entryTag.putString("name", entry.customName == null ? "" : entry.customName);
            entryTag.putInt("size", entry.size);
            categories.put(mapEntry.getKey(), entryTag);
        }

        tag.put("categories", categories);
        return tag;
    }

    @Override
    public CategoryCustomizerConfig fromTag(NbtCompound tag) {
        entries.clear();

        if (tag.contains("categories")) {
            NbtCompound categories = tag.getCompoundOrEmpty("categories");

            for (String key : categories.getKeys()) {
                NbtCompound entryTag = categories.getCompoundOrEmpty(key);
                Entry entry = new Entry();
                entry.visible = entryTag.getBoolean("visible", true);
                entry.customName = entryTag.getString("name", "");
                entry.size = Math.max(0, Math.min(MAX_SIZE, entryTag.getInt("size", 0)));
                entries.put(key, entry);
            }
        }

        return this;
    }
}
