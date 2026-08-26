package aethereal.ui;

import aethereal.Expensive;
import aethereal.model.AltData;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class AltManagerScreen extends Screen {
    private static final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private static final Path altsPath = Path.of("expensive/config/alts.json");

    private List<AltData> alts = new ArrayList<>();
    private TextFieldWidget usernameField;
    private TextFieldWidget passwordField;
    private int selectedAlt = -1;
    private int scrollOffset = 0;
    private final Screen parent;

    public AltManagerScreen(Screen parent) {
        super(Text.of("Alt Manager"));
        this.parent = parent;
        loadAlts();
    }

    @Override
    protected void init() {
        int panelRight = this.width - 20;
        int panelWidth = 200;
        int panelLeft = panelRight - panelWidth;
        int startY = 50;

        this.usernameField = new TextFieldWidget(this.textRenderer, panelLeft, startY + 20, panelWidth, 20, Text.of("Username"));
        this.usernameField.setPlaceholder(Text.of("Username"));
        this.addDrawableChild(this.usernameField);

        this.passwordField = new TextFieldWidget(this.textRenderer, panelLeft, startY + 45, panelWidth, 20, Text.of("Password"));
        this.passwordField.setPlaceholder(Text.of("Password (optional)"));
        this.passwordField.setRenderTextProvider((s, t) -> Text.literal("*".repeat(s.length())).asOrderedText());
        this.addDrawableChild(this.passwordField);

        int btnWidth = 95;
        int btnY = startY + 75;
        int gap = 5;

        this.addDrawableChild(new VanillaButton(panelLeft, btnY, btnWidth, 20, Text.of("Add"), b -> {
            String username = this.usernameField.getText();
            if (username != null && !username.isBlank()) {
                String password = this.passwordField.getText() != null ? this.passwordField.getText() : "";
                boolean exists = false;
                for (AltData alt : this.alts) {
                    if (alt.username.equalsIgnoreCase(username)) {
                        exists = true;
                        break;
                    }
                }
                if (!exists) {
                    this.alts.add(new AltData(username, password));
                    saveAlts();
                    this.usernameField.setText("");
                    this.passwordField.setText("");
                }
            }
        }));

        this.addDrawableChild(new VanillaButton(panelLeft + btnWidth + gap, btnY, btnWidth, 20, Text.of("Remove"), b -> {
            if (this.selectedAlt >= 0 && this.selectedAlt < this.alts.size()) {
                this.alts.remove(this.selectedAlt);
                saveAlts();
                this.selectedAlt = -1;
            }
        }));

        this.addDrawableChild(new VanillaButton(panelLeft, btnY + 25, panelWidth, 20, Text.of("Switch"), b -> {
            if (this.selectedAlt >= 0 && this.selectedAlt < this.alts.size()) {
                aethereal.util.ServerUtil.applySessionNickname(this.alts.get(this.selectedAlt).username);
                if (this.client != null) {
                    this.client.setScreen(null);
                }
            }
        }));

        this.addDrawableChild(new VanillaButton(panelLeft, btnY + 50, panelWidth, 20, Text.of("Clear All"), b -> {
            this.alts.clear();
            saveAlts();
            this.selectedAlt = -1;
        }));

        this.addDrawableChild(new VanillaButton(panelLeft, this.height - 30, panelWidth, 20, Text.of("Back"), b -> {
            if (this.client != null) {
                this.client.setScreen(this.parent);
            }
        }));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        int centerX = this.width / 2;

        context.drawCenteredTextWithShadow(this.textRenderer, "Alt Manager", centerX, 10, 0xFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer, "Current: " + getCurrentUsername(), centerX, 22, 0xAAAAAA);

        int listX = 20;
        int listY = 50;
        int listWidth = 250;
        int entryHeight = 16;
        int maxVisible = Math.min(this.alts.size(), (this.height - listY - 40) / entryHeight);

        if (this.alts.isEmpty()) {
            context.drawCenteredTextWithShadow(this.textRenderer, "No alts saved", listX + listWidth / 2, listY + 20, 0x888888);
        } else {
            for (int i = 0; i < maxVisible; i++) {
                int idx = i + this.scrollOffset;
                if (idx >= this.alts.size()) break;

                int entryY = listY + i * entryHeight;
                boolean selected = idx == this.selectedAlt;
                boolean hovered = mouseX >= listX && mouseX <= listX + listWidth && mouseY >= entryY && mouseY < entryY + entryHeight;

                if (selected) {
                    context.fill(listX, entryY, listX + listWidth, entryY + entryHeight, 0xFF4466AA);
                } else if (hovered) {
                    context.fill(listX, entryY, listX + listWidth, entryY + entryHeight, 0xFF3A3A3A);
                }

                String name = this.alts.get(idx).username;
                if (this.alts.get(idx).password != null && !this.alts.get(idx).password.isEmpty()) {
                    name += " *";
                }
                context.drawTextWithShadow(this.textRenderer, name, listX + 4, entryY + 4, selected ? 0xFFFFFF : 0xCCCCCC);
            }
        }

        context.drawCenteredTextWithShadow(this.textRenderer,
                (this.alts.isEmpty() ? "0" : Math.min(maxVisible + this.scrollOffset, this.alts.size())) + "/" + this.alts.size(),
                listX + listWidth / 2, listY + maxVisible * entryHeight + 4, 0x888888);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int listX = 20;
        int listY = 50;
        int listWidth = 250;
        int entryHeight = 16;
        int maxVisible = Math.min(this.alts.size(), (this.height - listY - 40) / entryHeight);

        if (mouseX >= listX && mouseX <= listX + listWidth) {
            for (int i = 0; i < maxVisible; i++) {
                int idx = i + this.scrollOffset;
                if (idx >= this.alts.size()) break;
                int entryY = listY + i * entryHeight;
                if (mouseY >= entryY && mouseY < entryY + entryHeight) {
                    this.selectedAlt = idx;
                    this.usernameField.setText(this.alts.get(idx).username);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int entryHeight = 16;
        int listY = 50;
        int maxVisible = Math.min(this.alts.size(), (this.height - listY - 40) / entryHeight);
        int maxScroll = Math.max(0, this.alts.size() - maxVisible);
        this.scrollOffset = MathHelper.clamp(this.scrollOffset - (int) verticalAmount, 0, maxScroll);
        return true;
    }

    @Override
    public boolean shouldPause() {
        return true;
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    private String getCurrentUsername() {
        if (this.client != null && this.client.getSession() != null) {
            return this.client.getSession().getUsername();
        }
        return "Unknown";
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
}
