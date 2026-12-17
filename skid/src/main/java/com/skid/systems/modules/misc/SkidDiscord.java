package com.skid.systems.modules.misc;

import com.ferra13671.discordipc.DiscordIPC;
import com.ferra13671.discordipc.activity.Button;
import com.ferra13671.discordipc.activity.RichPresence;
import com.skid.Skid;
import com.skid.systems.modules.SkidModule;
import meteordevelopment.meteorclient.events.game.OpenScreenEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.WidgetScreen;
import meteordevelopment.meteorclient.gui.utils.StarscriptTextBoxRenderer;
import meteordevelopment.meteorclient.gui.widgets.WWidget;
import meteordevelopment.meteorclient.gui.widgets.pressable.WButton;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.misc.DiscordPresence;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.misc.MeteorStarscript;
import meteordevelopment.orbit.EventHandler;
import org.meteordev.starscript.Script;
import net.minecraft.client.gui.screen.*;
import net.minecraft.client.gui.screen.multiplayer.AddServerScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.DirectConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.*;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.gui.screen.world.*;
import net.minecraft.client.realms.gui.screen.RealmsScreen;
import net.minecraft.util.Pair;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

public class SkidDiscord extends SkidModule {

    public enum SelectMode {
        Random,
        Sequential
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgLine1 = settings.createGroup("Line 1");
    private final SettingGroup sgLine2 = settings.createGroup("Line 2");

    private final Setting<String> applicationId = sgGeneral.add(new StringSetting.Builder()
        .name("application-id")
        .description("Your Discord application ID. Make an app named Skid in the Discord Developer Portal and upload the logo with asset key \"skid\".")
        .defaultValue("1583236280492236930")
        .build()
    );

    // Line 1

    private final Setting<List<String>> line1Strings = sgLine1.add(new StringListSetting.Builder()
        .name("line-1-messages")
        .description("Messages used for the first line.")
        .defaultValue("{player}", "{server}", "asdasdsadasdsadasdsa", "I have brain damge")
        .onChanged(strings -> recompileLine1())
        .renderer(StarscriptTextBoxRenderer.class)
        .build()
    );

    private final Setting<Integer> line1UpdateDelay = sgLine1.add(new IntSetting.Builder()
        .name("line-1-update-delay")
        .description("How fast to update the first line in ticks.")
        .defaultValue(200)
        .min(10)
        .sliderRange(10, 200)
        .build()
    );

    private final Setting<SelectMode> line1SelectMode = sgLine1.add(new EnumSetting.Builder<SelectMode>()
        .name("line-1-select-mode")
        .description("How to select messages for the first line.")
        .defaultValue(SelectMode.Sequential)
        .build()
    );

    // Line 2

    private final Setting<List<String>> line2Strings = sgLine2.add(new StringListSetting.Builder()
        .name("line-2-messages")
        .description("Messages used for the second line.")
        .defaultValue("skid!", "{round(server.tps, 1)} TPS", "skido", "{server.player_count} Players online")
        .onChanged(strings -> recompileLine2())
        .renderer(StarscriptTextBoxRenderer.class)
        .build()
    );

    private final Setting<Integer> line2UpdateDelay = sgLine2.add(new IntSetting.Builder()
        .name("line-2-update-delay")
        .description("How fast to update the second line in ticks.")
        .defaultValue(60)
        .min(10)
        .sliderRange(10, 200)
        .build()
    );

    private final Setting<SelectMode> line2SelectMode = sgLine2.add(new EnumSetting.Builder<SelectMode>()
        .name("line-2-select-mode")
        .description("How to select messages for the second line.")
        .defaultValue(SelectMode.Sequential)
        .build()
    );

    // New RPC using com.ferra13671.discordipc
    private static final RichPresence rpc = new RichPresence();

    private SmallImage currentSmallImage;
    private int ticks;
    private boolean forceUpdate, lastWasInMainMenu;

    private final List<Script> line1Scripts = new ArrayList<>();
    private int line1Ticks, line1I;

    private final List<Script> line2Scripts = new ArrayList<>();
    private int line2Ticks, line2I;

    public static final List<Pair<String, String>> customStates = new ArrayList<>();

    public SkidDiscord() {
        super(Skid.MISC, "skid-discord", "Skid Discord RPC for you to show off.");

        runInMainMenu = true;
        currentSmallImage = SmallImage.Hulkenberg;
    }

    public static void registerCustomState(String packageName, String state) {
        for (var pair : customStates) {
            if (pair.getLeft().equals(packageName)) {
                pair.setRight(state);
                return;
            }
        }

        customStates.add(new Pair<>(packageName, state));
    }

    public static void unregisterCustomState(String packageName) {
        customStates.removeIf(pair -> pair.getLeft().equals(packageName));
    }

    @Override
    public void onActivate() {
        if (Modules.get().isActive(DiscordPresence.class)) Modules.get().get(DiscordPresence.class).toggle();

        long id;
        try {
            id = Long.parseLong(applicationId.get().trim());
        } catch (NumberFormatException e) {
            error("Set a valid Discord application ID in the module settings.");
            toggle();
            return;
        }

        if (!DiscordIPC.start(id, () -> {})) {
            error("Could not connect to Discord. Is Discord running?");
            return;
        }

        String largeText = "%s".formatted(Skid.NAME);

        rpc.update(activity -> activity
            .setLargeImage("skid")
            .setLargeText(largeText)
        );

        // button
        rpc.update(activity -> activity
            .setButtons(new Button("Website", "https://github.com/piolunson/skid-addon"))
        );

        currentSmallImage = SmallImage.Hulkenberg;

        recompileLine1();
        recompileLine2();

        ticks = 0;
        line1Ticks = 0;
        line2Ticks = 0;
        lastWasInMainMenu = false;

        line1I = 0;
        line2I = 0;

        DiscordIPC.setRichPresence(rpc);
    }

    @Override
    public void onDeactivate() {
        DiscordIPC.stop();
    }

    private void recompile(List<String> messages, List<Script> scripts) {
        scripts.clear();

        for (String message : messages) {
            Script script = MeteorStarscript.compile(message);
            if (script != null) scripts.add(script);
        }

        forceUpdate = true;
    }

    private void recompileLine1() {
        recompile(line1Strings.get(), line1Scripts);
    }

    private void recompileLine2() {
        recompile(line2Strings.get(), line2Scripts);
    }

    private void setDetails(String details) {
        rpc.update(activity -> activity.setDetails(details));
    }

    private void setState(String state) {
        rpc.update(activity -> activity.setState(state));
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        boolean update = false;

        // image
        if (ticks >= 200 || forceUpdate) {
            currentSmallImage = currentSmallImage.next();
            currentSmallImage.apply();
            update = true;

            ticks = 0;
        }
        else ticks++;

        if (Utils.canUpdate()) {
            // line 1
            if (line1Ticks >= line1UpdateDelay.get() || forceUpdate) {
                if (!line1Scripts.isEmpty()) {
                    int i = Utils.random(0, line1Scripts.size());
                    if (line1SelectMode.get() == SelectMode.Sequential) {
                        if (line1I >= line1Scripts.size()) line1I = 0;
                        i = line1I++;
                    }

                    String message = MeteorStarscript.run(line1Scripts.get(i));
                    if (message != null) setDetails(message);
                }
                update = true;

                line1Ticks = 0;
            } else line1Ticks++;

            // line 2
            if (line2Ticks >= line2UpdateDelay.get() || forceUpdate) {
                if (!line2Scripts.isEmpty()) {
                    int i = Utils.random(0, line2Scripts.size());
                    if (line2SelectMode.get() == SelectMode.Sequential) {
                        if (line2I >= line2Scripts.size()) line2I = 0;
                        i = line2I++;
                    }

                    String message = MeteorStarscript.run(line2Scripts.get(i));
                    if (message != null) setState(message);
                }
                update = true;

                line2Ticks = 0;
            } else line2Ticks++;
        }
        else {
            if (!lastWasInMainMenu) {
                setDetails("Skid Addon");

                if (mc.currentScreen instanceof TitleScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof SelectWorldScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof CreateWorldScreen || mc.currentScreen instanceof EditGameRulesScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof EditWorldScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof LevelLoadingScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof MultiplayerScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof AddServerScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof ConnectScreen || mc.currentScreen instanceof DirectConnectScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof WidgetScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof OptionsScreen || mc.currentScreen instanceof SkinOptionsScreen || mc.currentScreen instanceof SoundOptionsScreen || mc.currentScreen instanceof VideoOptionsScreen || mc.currentScreen instanceof ControlsOptionsScreen || mc.currentScreen instanceof LanguageOptionsScreen || mc.currentScreen instanceof ChatOptionsScreen || mc.currentScreen instanceof PackScreen || mc.currentScreen instanceof AccessibilityOptionsScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof CreditsScreen) setState("Brasil Hulkenberg");
                else if (mc.currentScreen instanceof RealmsScreen) setState("Brasil Hulkenberg");
                else {
                    boolean setState = false;
                    if (mc.currentScreen != null) {
                        String className = mc.currentScreen.getClass().getName();
                        for (var pair : customStates) {
                            if (className.startsWith(pair.getLeft())) {
                                setState(pair.getRight());
                                setState = true;
                                break;
                            }
                        }
                    }
                    if (!setState) setState("Brasil Hulkenberg");
                }

                update = true;
            }
        }

        if (update) DiscordIPC.setRichPresence(rpc);
        forceUpdate = false;
        lastWasInMainMenu = !Utils.canUpdate();
    }

    @EventHandler
    private void onOpenScreen(OpenScreenEvent event) {
        if (!Utils.canUpdate()) lastWasInMainMenu = false;
    }

    @Override
    public WWidget getWidget(GuiTheme theme) {
        WButton help = theme.button("Open documentation.");
        help.action = () -> Util.getOperatingSystem().open("https://github.com/MeteorDevelopment/meteor-client/wiki/Starscript");

        return help;
    }

    private enum SmallImage {
        Hulkenberg("skid", "Skid"),
        Mario("skid", "Skid");

        private final String key, text;

        SmallImage(String key, String text) {
            this.key = key;
            this.text = text;
        }

        void apply() {
            rpc.update(activity -> activity
                .setSmallImage(key)
                .setSmallText(text)
            );
        }

        SmallImage next() {
            if (this == Hulkenberg) return Mario;
            return Hulkenberg;
        }
    }

}
