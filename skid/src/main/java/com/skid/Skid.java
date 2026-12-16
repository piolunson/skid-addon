package com.skid;

import com.skid.commands.DiscordTurnOffCommand;
import com.skid.commands.ExportCommand;
import com.skid.core.Core;
import com.skid.commands.EnemiesCommand;
import com.skid.systems.config.CategoryCustomizerConfig;
import com.skid.systems.config.SkidConfig;
import com.skid.systems.config.SkidTab;
import com.skid.systems.hud.*;
import com.skid.systems.modules.combat.*;
import com.skid.systems.modules.misc.*;
import com.skid.systems.modules.movement.*;
import com.skid.systems.modules.visual.*;
import com.skid.systems.enemies.EnemiesTab;
import com.skid.managers.Managers;
import com.skid.systems.enemies.Enemies;
import com.skid.systems.modules.world.*;
import com.skid.systems.settings.FloatSetting;
import com.skid.systems.settings.playerlist.PlayerListGroupSetting;
import com.mojang.logging.LogUtils;
import meteordevelopment.meteorclient.addons.GithubRepo;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.commands.Commands;
import meteordevelopment.meteorclient.gui.tabs.Tabs;
import meteordevelopment.meteorclient.gui.utils.SettingsWidgetFactory;
import meteordevelopment.meteorclient.gui.widgets.input.WDoubleEdit;
import meteordevelopment.meteorclient.systems.Systems;
import meteordevelopment.meteorclient.systems.hud.Hud;
import meteordevelopment.meteorclient.systems.hud.HudElementInfo;
import meteordevelopment.meteorclient.systems.hud.HudGroup;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.misc.DiscordPresence;
import meteordevelopment.meteorclient.utils.misc.Version;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.item.Items;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

public class Skid extends MeteorAddon {

    public static final Logger LOG = LogUtils.getLogger();

    // Categories
    public static final Category COMBAT = new Category("Skid Combat", Items.MILK_BUCKET.getDefaultStack());
    public static final Category MISC = new Category("Skid Misc", Items.MILK_BUCKET.getDefaultStack());
    public static final Category MOVEMENT = new Category("Skid Movement", Items.MILK_BUCKET.getDefaultStack());
    public static final Category VISUAL = new Category("Skid Visual", Items.MILK_BUCKET.getDefaultStack());
    public static final Category WORLD = new Category("Skid World", Items.MILK_BUCKET.getDefaultStack());

    public static final List<Category> CATEGORIES = new ArrayList<>();

    public static final HudGroup HUD_GROUP = new HudGroup("Skid");
    public static final List<HudElementInfo<?>> HUD_ELEMENTS = new ArrayList<>();

    public static final String MOD_ID = "skid";
    public static final ModMetadata MOD_META;
    public static final String NAME;
    public static final Version VERSION;

    public static Core core;

    static {
        MOD_META = FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow().getMetadata();

        NAME = MOD_META.getName();

        String versionString = MOD_META.getVersion().getFriendlyString();
        if (versionString.contains("-")) versionString = versionString.split("-")[0];

        VERSION = new Version(versionString);
    }

    @Override
    public void onInitialize() {
        LOG.info("Welcome to Skid :D");

        // Register custom factories for settings
        SettingsWidgetFactory.registerCustomFactory(PlayerListGroupSetting.class, (theme) ->
            (table, setting) -> PlayerListGroupSetting.fillTable(theme, table, (PlayerListGroupSetting) setting)
        );
        SettingsWidgetFactory.registerCustomFactory(FloatSetting.class, (theme) ->
            (table, setting) -> {
                FloatSetting floatSetting = (FloatSetting) setting;
                WDoubleEdit edit = theme.doubleEdit(floatSetting.get(), floatSetting.min, floatSetting.max, floatSetting.sliderMin, floatSetting.sliderMax, floatSetting.decimalPlaces, floatSetting.noSlider);
                table.add(edit).expandX();

                Runnable action = () -> {
                    if (!floatSetting.set((float) edit.get())) edit.set(floatSetting.get());
                };

                if (floatSetting.onSliderRelease) edit.actionOnRelease = action;
                else edit.action = action;
            }
        );

        if (Modules.get().isActive(DiscordPresence.class)
            && SkidConfig.get().skidDiscord.get())
        {
            Modules.get().get(DiscordPresence.class).toggle();
            LOG.info("oh no la policia");
        }

        // Tabs
        initTabs();

        // Commands
        Commands.add(new EnemiesCommand());
        Commands.add(new ExportCommand());
        Commands.add(new DiscordTurnOffCommand());

        // Systems
        initSystems();

        initModules(Modules.get());

        // Managers mert ez menőn néz ki
        Managers.init();

        // HUD
        initHUD(Hud.get());

        // For export
        CATEGORIES.add(COMBAT);
        CATEGORIES.add(MISC);
        CATEGORIES.add(MOVEMENT);
        CATEGORIES.add(VISUAL);
        CATEGORIES.add(WORLD);

        core = new Core();
    }

    private void initTabs() {
        Tabs.add(new EnemiesTab());
        Tabs.add(new SkidTab());
    }

    private void initSystems() {
        Systems.add(new Enemies());
        Systems.add(new SkidConfig());
        Systems.add(new CategoryCustomizerConfig());
    }

    private void initModules(Modules modules) {
        modules.add(new SkidAutoEZ());
       // modules.add(new SkidLogoutPoints());
        modules.add(new SkidLogoutSpots());
        modules.add(new SkidNoMineAnimation());
        modules.add(new SkidAutoPortal());
        modules.add(new MineESP());
        modules.add(new SkidNuker());
        modules.add(new NoSwing());
        modules.add(new SkidSurround());
        modules.add(new SkidWelcome());
        modules.add(new SkidSkinBlink());
        modules.add(new SkidGoodbye());
        modules.add(new SkidSurroundV2());
        modules.add(new SkidAutoCrystal());
        modules.add(new SkidDiscord());
        modules.add(new SkidSpeedmine());
        modules.add(new SkidAutoTool());
        modules.add(new SkidReplenish());
        modules.add(new SkidScaffold());
        modules.add(new PenisESP());
        modules.add(new SkidAutoTotem());
        modules.add(new SkidVelocity());
        modules.add(new KFCSpawnKill());
        modules.add(new SkidCriticals());
        modules.add(new SkidGhostBlocks());
        modules.add(new SkidSelfTrap());
        modules.add(new CombatBrainrot());
        modules.add(new PacketDebug());
        modules.add(new SkidAutoMine());
        modules.add(new SkidAutoMineV2());
        modules.add(new SkidAutoXP());
        modules.add(new SkidAutoArmor());
        modules.add(new SkidAutoTrap());
        modules.add(new SkidCapes());
        modules.add(new SkidPhase());
        //modules.add(new SkidMainMenu());
        modules.add(new SkidTimer());
        modules.add(new AutoSigma());
        modules.add(new Einstein());
        modules.add(new SkidAutoWindmill());
        modules.add(new SkidAutoPenis());
        modules.add(new NoPacketKick());
        modules.add(new AntiLadder());
        modules.add(new AutoBrainrot());
        modules.add(new SkidNoSlow());
        //modules.add(new TsunodaBlinker());
        modules.add(new SkidSwing());
        modules.add(new SkidNametags());
        //modules.add(new AutoOminous());
        modules.add(new FastLatency());
        modules.add(new FastPlace());
        modules.add(new AutoWeb());
        modules.add(new AutoCrawlTrap());
        modules.add(new BasePlace());
        modules.add(new AutoRename());
        modules.add(new FriendProtector());
        modules.add(new Parkinsons());
        modules.add(new GyattESP());
        modules.add(new AutoAnchor());
        modules.add(new Blinker());
        modules.add(new SkidCategoryCustomizer());
        modules.add(new SkidChristmasGift());
    }

    private void initHUD(Hud hud) {
        hud.register(PvPNeccessaryHud.INFO);
        hud.register(ActiveSkidHud.INFO);
        hud.register(PacketsHud.INFO);
        hud.register(WatermarkHud.INFO);
        hud.register(BetterPlayerRadarHud.INFO);
        hud.register(LogoHud.INFO);
        hud.register(PingHud.INFO);
        hud.register(SkidTargetHud.INFO);

        HUD_ELEMENTS.add(PvPNeccessaryHud.INFO);
        HUD_ELEMENTS.add(ActiveSkidHud.INFO);
        HUD_ELEMENTS.add(PacketsHud.INFO);
        HUD_ELEMENTS.add(WatermarkHud.INFO);
        HUD_ELEMENTS.add(BetterPlayerRadarHud.INFO);
        HUD_ELEMENTS.add(LogoHud.INFO);
        HUD_ELEMENTS.add(PingHud.INFO);
        HUD_ELEMENTS.add(SkidTargetHud.INFO);
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(COMBAT);
        Modules.registerCategory(MISC);
        Modules.registerCategory(MOVEMENT);
        Modules.registerCategory(VISUAL);
        Modules.registerCategory(WORLD);
    }

    @Override
    public String getPackage() {
        return "com.skid";
    }

    @Override
    public GithubRepo getRepo() {
        return new GithubRepo("piolunson", "skid-addon");
    }

    @Override
    public String getWebsite() {
        return "https://github.com/piolunson/skid-addon";
    }

    @Override
    public String getCommit() {
        ModMetadata modMetadata = FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow().getMetadata();
        String commit = modMetadata.getCustomValue("github:sha").getAsString();
        return commit.isEmpty() ? null : commit;
    }

}
