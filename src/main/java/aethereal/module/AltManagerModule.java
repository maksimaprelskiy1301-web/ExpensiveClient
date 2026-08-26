package aethereal.module;

import aethereal.model.AltData;
import aethereal.annotation.Aliases;
import aethereal.Expensive;
import aethereal.Lang;
import aethereal.type.Mc;
import aethereal.ui.ModuleTab;
import aethereal.ui.setting.ButtonSetting;
import aethereal.ui.setting.TextFieldSetting;
import aethereal.util.ChatUtil;
import aethereal.util.ServerUtil;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Aliases(aliases = {"Alt Manager", "Alts", "Account Manager", "Switch Account"})
public class AltManagerModule extends Module {
    private static final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private static final Path altsPath = Path.of("expensive/config/alts.json");

    public final TextFieldSetting usernameInput;
    public final TextFieldSetting passwordInput;
    public final TextFieldSetting switchInput;

    public List<AltData> alts = new ArrayList<>();

    public AltManagerModule() {
        super(ModuleTab.MISC, "Alt Manager");

        this.usernameInput = new TextFieldSetting(Lang.ALTMGR_USERNAME, Lang.ALTMGR_USERNAME_DESC)
                .setPlaceholder(Lang.ALTMGR_USERNAME_PH);
        this.passwordInput = new TextFieldSetting(Lang.ALTMGR_PASSWORD, Lang.ALTMGR_PASSWORD_DESC)
                .setPlaceholder(Lang.ALTMGR_PASSWORD_PH)
                .setPassword(true);
        this.switchInput = new TextFieldSetting(Lang.ALTMGR_SWITCH, Lang.ALTMGR_SWITCH_DESC)
                .setPlaceholder(Lang.ALTMGR_USERNAME_PH);

        loadAlts();

        ButtonSetting addButton = new ButtonSetting(Lang.ALTMGR_ADD, Lang.ALTMGR_ADD_DESC)
                .setButtonName(Lang.ALTMGR_ADD_BTN)
                .setRunnable(this::addAlt);

        ButtonSetting switchButton = new ButtonSetting(Lang.ALTMGR_SWITCH, Lang.ALTMGR_SWITCH_DESC)
                .setButtonName(Lang.ALTMGR_SWITCH_BTN)
                .setRunnable(this::switchAlt);

        ButtonSetting removeButton = new ButtonSetting(Lang.ALTMGR_REMOVE, Lang.ALTMGR_REMOVE_DESC)
                .setButtonName(Lang.ALTMGR_REMOVE_BTN)
                .setRunnable(this::removeAlt);

        ButtonSetting clearButton = new ButtonSetting(Lang.ALTMGR_CLEAR, Lang.ALTMGR_CLEAR_DESC)
                .setButtonName(Lang.ALTMGR_CLEAR_BTN)
                .setRunnable(this::clearAlts);

        addSettings(this.usernameInput, this.passwordInput, addButton, this.switchInput, switchButton, removeButton, clearButton);
    }

    private void addAlt() {
        String username = this.usernameInput.getText();
        if (username == null || username.isBlank()) {
            notify("Enter a username first!");
            return;
        }
        String password = this.passwordInput.getText() != null ? this.passwordInput.getText() : "";

        for (AltData alt : this.alts) {
            if (alt.username.equalsIgnoreCase(username)) {
                notify("Alt '" + username + "' already exists!");
                return;
            }
        }

        this.alts.add(new AltData(username, password));
        saveAlts();
        notify("Added alt: " + username);
        this.usernameInput.setText("");
        this.passwordInput.setText("");
    }

    private void switchAlt() {
        String username = this.switchInput.getText();
        if (username == null || username.isBlank()) {
            notify("Enter a username to switch to!");
            return;
        }

        ServerUtil.applySessionNickname(username);
        notify("Switched to: " + username + ". Reconnecting...");

        if (!Mc.INSTANCE.isSingleplayer() && Mc.INSTANCE.isWorldLoaded()) {
            ServerUtil.reconnectToServer();
        }
    }

    private void removeAlt() {
        String username = this.switchInput.getText();
        if (username == null || username.isBlank()) {
            notify("Enter a username to remove!");
            return;
        }

        boolean removed = this.alts.removeIf(alt -> alt.username.equalsIgnoreCase(username));
        if (removed) {
            saveAlts();
            notify("Removed alt: " + username);
            this.switchInput.setText("");
        } else {
            notify("Alt '" + username + "' not found!");
        }
    }

    private void clearAlts() {
        this.alts.clear();
        saveAlts();
        notify("All alts cleared!");
    }

    private void notify(String msg) {
        ChatUtil.addChatMessage(Text.literal(msg));
    }

    private void saveAlts() {
        try {
            Files.createDirectories(altsPath.getParent());
            Files.writeString(altsPath, gson.toJson(this.alts), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Expensive.LOGGER.error("Failed to save alts", e);
        }
    }

    private void loadAlts() {
        try {
            if (Files.exists(altsPath)) {
                String json = Files.readString(altsPath, StandardCharsets.UTF_8);
                List<AltData> loaded = gson.fromJson(json, new TypeToken<List<AltData>>() {}.getType());
                if (loaded != null) {
                    this.alts = loaded;
                }
            }
        } catch (Exception e) {
            Expensive.LOGGER.error("Failed to load alts", e);
        }
    }

    public String getCurrentUsername() {
        if (Mc.INSTANCE.getSession() != null) {
            return Mc.INSTANCE.getSession().getUsername();
        }
        return "Unknown";
    }

    public List<AltData> getAlts() {
        return this.alts;
    }
}
