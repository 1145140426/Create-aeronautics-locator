package com.example.aerolocator.client;

import com.example.aerolocator.Aerolocator;
import com.example.aerolocator.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 定位器编辑界面（版式仿机械动力无线红石遥控器）。
 *
 * <p>要点：
 * <ul>
 *   <li><b>不模糊背景</b>：重写 {@link #renderBackground}，不调用原版的模糊效果，只压一层暗色；</li>
 *   <li><b>颜色块</b>（左上）：显示已选路径点的颜色，并随物品保存；</li>
 *   <li><b>维度选择器</b>（右上）：点开是展开式下拉，样式对齐机械动力里
 *       「列车时刻表 → 到达车站」的选择列表（深底 + 浅黄高亮当前项）；</li>
 *   <li><b>路径点补全</b>：<b>只有点到名称框</b>时才出现，点界面别处立即失焦、列表消失。</li>
 * </ul>
 */
public class LocatorEditScreen extends Screen {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Aerolocator.MOD_ID, "textures/gui/locator_edit.png");
    private static final ResourceLocation ICON_TRASH =
            ResourceLocation.fromNamespaceAndPath(Aerolocator.MOD_ID, "textures/gui/icon_trash.png");
    private static final ResourceLocation ICON_CHECK =
            ResourceLocation.fromNamespaceAndPath(Aerolocator.MOD_ID, "textures/gui/icon_check.png");

    private static final int PANEL_W = 256;
    private static final int PANEL_H = 166;
    private static final int MAX_COORD = 30_000_000;
    private static final int ROW_H = 12;

    private static final int NAME_X = 10;
    private static final int NAME_Y = 10;
    private static final int NAME_W = 186;
    private static final int NAME_H = 16;
    private static final int SWATCH_X = 10;
    private static final int SWATCH_W = 18;
    private static final int DIM_X = 204;
    private static final int DIM_W = 44;

    // 机械动力风格的列表配色
    private static final int LIST_OUTER = 0xFF000000;
    private static final int LIST_BORDER = 0xFF8B8B8B;
    private static final int LIST_BG = 0xFF1A1A1A;
    private static final int LIST_HOVER = 0xFF2E2E2E;
    private static final int LIST_SELECTED = 0xFFC8A24A;
    private static final int TEXT_LIGHT = 0xFFE0E0E0;
    private static final int TEXT_DIM = 0xFF8FA0B0;
    private static final int TEXT_ON_SELECTED = 0xFF201A08;

    private final InteractionHand hand;
    private final String initialName;
    private final String initialX;
    private final String initialZ;
    private final List<LocatorWaypoints.Entry> waypoints = LocatorWaypoints.load();
    private final List<LocatorWaypoints.DimensionOption> dimensions;

    private EditBox nameField;
    private EditBox xField;
    private EditBox zField;
    private Button confirmButton;
    private Button deleteButton;
    private Button dimensionButton;
    private int left;
    private int top;
    private int dimensionIndex;
    /** 玩家当前所在方块坐标，作为 X / Z 输入框的「预留值」。 */
    private int playerX;
    private int playerZ;
    private boolean dimensionOpen;
    @Nullable
    private Integer pickedColor;
    @Nullable
    private Component error;

    public LocatorEditScreen(InteractionHand hand, String name, String x, String z,
                            @Nullable ResourceLocation dimension, @Nullable Integer color) {
        super(Component.translatable("aerolocator.ui.title"));
        this.hand = hand;
        this.initialName = name;
        this.initialX = x;
        this.initialZ = z;
        this.pickedColor = color;
        this.dimensions = LocatorWaypoints.dimensions(this.waypoints);
        ResourceLocation current = dimension != null ? dimension
                : (Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.dimension().location());
        for (int i = 0; i < this.dimensions.size(); i++) {
            if (current != null && this.dimensions.get(i).dimensionId().equals(current)) {
                this.dimensionIndex = i;
                break;
            }
        }
    }

    @Override
    protected void init() {
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;

        // 预留玩家当前坐标（未点击输入框时以浅灰占位显示，按 Tab 一键填入）
        if (Minecraft.getInstance().player != null) {
            this.playerX = net.minecraft.util.Mth.floor(Minecraft.getInstance().player.getX());
            this.playerZ = net.minecraft.util.Mth.floor(Minecraft.getInstance().player.getZ());
        }

        this.nameField = new EditBox(this.font, this.left + NAME_X, this.top + NAME_Y, NAME_W, NAME_H,
                Component.translatable("aerolocator.ui.name"));
        this.nameField.setMaxLength(64);
        this.nameField.setValue(this.initialName);
        this.addRenderableWidget(this.nameField);

        this.dimensionButton = Button.builder(dimensionLabel(), button -> this.toggleDimensionDrop())
                .bounds(this.left + DIM_X, this.top + NAME_Y, DIM_W, NAME_H)
                .tooltip(Tooltip.create(Component.translatable("aerolocator.ui.dimension")))
                .build();
        this.addRenderableWidget(this.dimensionButton);

        this.xField = new EditBox(this.font, this.left + 48, this.top + 63, 160, 20, Component.literal("X"));
        this.xField.setMaxLength(12);
        this.xField.setValue(this.initialX);
        this.xField.setHint(Component.empty());
        this.addRenderableWidget(this.xField);

        this.zField = new EditBox(this.font, this.left + 48, this.top + 95, 160, 20, Component.literal("Z"));
        this.zField.setMaxLength(12);
        this.zField.setValue(this.initialZ);
        this.zField.setHint(Component.empty());
        this.addRenderableWidget(this.zField);

        this.deleteButton = Button.builder(Component.empty(), button -> this.clear())
                .bounds(this.left + 210, this.top + 145, 16, 16)
                .tooltip(Tooltip.create(Component.translatable("aerolocator.ui.delete")))
                .build();
        this.addRenderableWidget(this.deleteButton);

        this.confirmButton = Button.builder(Component.empty(), button -> this.apply())
                .bounds(this.left + 230, this.top + 145, 16, 16)
                .tooltip(Tooltip.create(Component.translatable("aerolocator.ui.confirm")))
                .build();
        this.addRenderableWidget(this.confirmButton);

        // 注意：不调用 setInitialFocus —— 名称框要等玩家点它才进入交互状态
    }

    /**
     * 去掉原版的「界面背景模糊」，只压一层半透明黑，保留身后的世界。
     */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x40000000);
    }

    private Component dimensionLabel() {
        if (this.dimensions.isEmpty()) {
            return Component.literal("?");
        }
        String label = this.dimensions.get(this.dimensionIndex).label();
        return Component.literal(label.length() > 4 ? label.substring(0, 4) : label);
    }

    private void toggleDimensionDrop() {
        this.dimensionOpen = !this.dimensionOpen;
        if (this.dimensionOpen && this.nameField != null) {
            this.nameField.setFocused(false);
            this.setFocused(null);
        }
    }

    private ResourceLocation selectedDimension() {
        return this.dimensions.isEmpty()
                ? (Minecraft.getInstance().level == null
                ? net.minecraft.world.level.Level.OVERWORLD.location()
                : Minecraft.getInstance().level.dimension().location())
                : this.dimensions.get(this.dimensionIndex).dimensionId();
    }

    // ------------------------------------------------------------------ 列表布局

    private boolean nameFocused() {
        return this.nameField != null && this.nameField.isFocused();
    }

    private List<LocatorWaypoints.Entry> suggestions() {
        if (!nameFocused() || this.dimensionOpen) {
            return List.of();
        }
        String text = this.nameField.getValue().trim();
        if (text.isEmpty()) {
            return List.of();
        }
        List<LocatorWaypoints.Entry> matched = new ArrayList<>(LocatorWaypoints.matching(
                this.waypoints, selectedDimension().toString(), text));
        return matched.size() > 6 ? matched.subList(0, 6) : matched;
    }

    private int suggestionTop() {
        return this.top + NAME_Y + NAME_H + 1;
    }

    private int dropWidth() {
        int w = 48;
        for (LocatorWaypoints.DimensionOption option : this.dimensions) {
            w = Math.max(w, this.font.width(option.label()) + 14);
        }
        return w;
    }

    private int dropX() {
        return this.left + DIM_X + DIM_W - dropWidth();
    }

    private int dropY() {
        return this.top + NAME_Y + NAME_H + 1;
    }

    // ------------------------------------------------------------------ 输入

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // 1) 维度下拉打开时优先消费点击
        if (this.dimensionOpen) {
            int w = dropWidth();
            int x0 = dropX();
            int y0 = dropY();
            for (int i = 0; i < this.dimensions.size(); i++) {
                int rowY = y0 + i * ROW_H;
                if (mouseX >= x0 && mouseX < x0 + w && mouseY >= rowY && mouseY < rowY + ROW_H) {
                    this.dimensionIndex = i;
                    this.dimensionOpen = false;
                    this.pickedColor = null;
                    this.dimensionButton.setMessage(dimensionLabel());
                    return true;
                }
            }
            this.dimensionOpen = false;
            return true;
        }

        // 2) 路径点补全列表
        List<LocatorWaypoints.Entry> list = suggestions();
        if (!list.isEmpty()) {
            int x0 = this.left + NAME_X;
            for (int i = 0; i < list.size(); i++) {
                int rowY = suggestionTop() + i * ROW_H;
                if (mouseX >= x0 && mouseX < x0 + NAME_W && mouseY >= rowY && mouseY < rowY + ROW_H) {
                    LocatorWaypoints.Entry entry = list.get(i);
                    this.nameField.setValue(entry.name());
                    this.xField.setValue(String.valueOf(entry.x()));
                    this.zField.setValue(String.valueOf(entry.z()));
                    this.pickedColor = LocatorWaypoints.colorRgb(entry.color());
                    blurAll();
                    return true;
                }
            }
        }

        // 3) 其余交给控件；点到空白处则全部失焦（名称框退出交互状态，补全随之消失）
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (!handled) {
            blurAll();
        }
        return handled;
    }

    /** Tab：把玩家当前坐标填进「当前聚焦的那个输入框」（X 框→玩家 X，Z 框→玩家 Z）。 */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_TAB) {
            // Tab 只填「当前点中的那个输入框」：X 框填玩家 X，Z 框填玩家 Z
            if (this.xField != null && this.xField.isFocused()) {
                this.xField.setValue(String.valueOf(this.playerX));
                this.error = null;
                return true;
            }
            if (this.zField != null && this.zField.isFocused()) {
                this.zField.setValue(String.valueOf(this.playerZ));
                this.error = null;
                return true;
            }
            // 焦点不在 X/Z 上时，交回原版处理（Tab 正常切换焦点）
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** 空输入框里画上「预留值」占位文字（玩家当前坐标）。 */
    private void renderPlaceholder(GuiGraphics graphics, EditBox field, int value) {
        if (field == null || field.isFocused() || !field.getValue().isEmpty()) {
            return;
        }
        graphics.drawString(this.font, Component.literal(String.valueOf(value)),
                field.getX() + 5, field.getY() + (field.getHeight() - 8) / 2, 0xFF9A9A9A, false);
    }

    private void blurAll() {
        if (this.nameField != null) {
            this.nameField.setFocused(false);
        }
        if (this.xField != null) {
            this.xField.setFocused(false);
        }
        if (this.zField != null) {
            this.zField.setFocused(false);
        }
        this.setFocused(null);
    }

    // ------------------------------------------------------------------ 保存 / 清空

    private void apply() {
        String name = this.nameField.getValue().trim();
        String rawX = this.xField.getValue().trim();
        String rawZ = this.zField.getValue().trim();

        Integer x = parse(rawX);
        Integer z = parse(rawZ);
        if ((!rawX.isEmpty() && x == null) || (!rawZ.isEmpty() && z == null)) {
            this.error = Component.translatable("aerolocator.ui.bad_coords");
            return;
        }
        if (x == null ^ z == null) {
            this.error = Component.translatable("aerolocator.ui.need_both_coords");
            return;
        }
        boolean hasCoords = x != null && z != null;
        if (!hasCoords && name.isEmpty()) {
            this.error = Component.translatable("aerolocator.ui.nothing");
            return;
        }
        PacketDistributor.sendToServer(new Net.EditLocatorPayload(
                this.hand == InteractionHand.OFF_HAND ? 1 : 0,
                Net.EditLocatorPayload.ACTION_APPLY,
                name, hasCoords, hasCoords ? x : 0, hasCoords ? z : 0,
                selectedDimension().toString()));
        this.onClose();
    }

    private void clear() {
        PacketDistributor.sendToServer(new Net.EditLocatorPayload(
                this.hand == InteractionHand.OFF_HAND ? 1 : 0,
                Net.EditLocatorPayload.ACTION_CLEAR,
                "", false, 0, 0, ""));
        this.onClose();
    }

    @Nullable
    private static Integer parse(String text) {
        if (text.isEmpty()) {
            return null;
        }
        try {
            int value = Integer.parseInt(text);
            return Math.abs(value) > MAX_COORD ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ 渲染

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blit(TEXTURE, this.left, this.top, 0, 0, PANEL_W, PANEL_H);


        graphics.drawString(this.font, Component.literal("X"), this.left + 32, this.top + 69, 0xFFE8D79A, false);
        graphics.drawString(this.font, Component.literal("Z"), this.left + 32, this.top + 101, 0xFFE8D79A, false);

        if (this.error != null) {
            graphics.drawString(this.font, this.error, this.left + (PANEL_W - this.font.width(this.error)) / 2,
                    this.top + 124, 0xFFFF6060, false);
        }

        super.render(graphics, mouseX, mouseY, partialTick);

        renderPlaceholder(graphics, this.xField, this.playerX);
        renderPlaceholder(graphics, this.zField, this.playerZ);

        drawIcon(graphics, this.deleteButton, ICON_TRASH);
        drawIcon(graphics, this.confirmButton, ICON_CHECK);

        renderDimensionDrop(graphics, mouseX, mouseY);
        renderSuggestions(graphics, mouseX, mouseY);
    }

    /** 机械动力风格的列表底板：外黑边 + 内浅灰描边 + 深底。 */
    private void listBackground(GuiGraphics graphics, int x, int y, int w, int rows) {
        int h = rows * ROW_H;
        graphics.fill(x - 2, y - 2, x + w + 2, y + h + 2, LIST_OUTER);
        graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, LIST_BORDER);
        graphics.fill(x, y, x + w, y + h, LIST_BG);
    }

    private void renderDimensionDrop(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!this.dimensionOpen || this.dimensions.isEmpty()) {
            return;
        }
        int w = dropWidth();
        int x0 = dropX();
        int y0 = dropY();
        listBackground(graphics, x0, y0, w, this.dimensions.size());
        for (int i = 0; i < this.dimensions.size(); i++) {
            int rowY = y0 + i * ROW_H;
            boolean hovered = mouseX >= x0 && mouseX < x0 + w && mouseY >= rowY && mouseY < rowY + ROW_H;
            boolean selected = i == this.dimensionIndex;
            if (selected) {
                graphics.fill(x0, rowY, x0 + w, rowY + ROW_H, LIST_SELECTED);
            } else if (hovered) {
                graphics.fill(x0, rowY, x0 + w, rowY + ROW_H, LIST_HOVER);
            }
            graphics.drawString(this.font, Component.literal(this.dimensions.get(i).label()),
                    x0 + 5, rowY + 2, selected ? TEXT_ON_SELECTED : TEXT_LIGHT, false);
        }
    }

    private void renderSuggestions(GuiGraphics graphics, int mouseX, int mouseY) {
        List<LocatorWaypoints.Entry> list = suggestions();
        if (list.isEmpty()) {
            return;
        }
        int x0 = this.left + NAME_X;
        int y0 = suggestionTop();
        listBackground(graphics, x0, y0, NAME_W, list.size());
        for (int i = 0; i < list.size(); i++) {
            LocatorWaypoints.Entry entry = list.get(i);
            int rowY = y0 + i * ROW_H;
            boolean hovered = mouseX >= x0 && mouseX < x0 + NAME_W
                    && mouseY >= rowY && mouseY < rowY + ROW_H;
            if (hovered) {
                graphics.fill(x0, rowY, x0 + NAME_W, rowY + ROW_H, LIST_SELECTED);
            }
            int textColor = hovered ? TEXT_ON_SELECTED : TEXT_LIGHT;
            int color = LocatorWaypoints.colorRgb(entry.color());
            graphics.fill(x0 + 3, rowY + 3, x0 + 8, rowY + 9, 0xFF000000 | color);
            graphics.renderOutline(x0 + 3, rowY + 3, 5, 6, hovered ? TEXT_ON_SELECTED : 0xFF000000);
            graphics.drawString(this.font, Component.literal(entry.name()), x0 + 11, rowY + 2, textColor, false);
            String coords = entry.x() + ", " + entry.z();
            graphics.drawString(this.font, Component.literal(coords),
                    x0 + NAME_W - 4 - this.font.width(coords), rowY + 2,
                    hovered ? 0xFF403010 : TEXT_DIM, false);
        }
    }

    private static void drawIcon(GuiGraphics graphics, Button button, ResourceLocation icon) {
        int x = button.getX();
        int y = button.getY();
        graphics.blit(icon, x, y, 0, 0, 16, 16, 16, 16);
        if (button.isHovered()) {
            graphics.fill(x, y, x + 16, y + 16, 0x40FFFFFF);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        String name = this.nameField == null ? this.initialName : this.nameField.getValue();
        String x = this.xField == null ? this.initialX : this.xField.getValue();
        String z = this.zField == null ? this.initialZ : this.zField.getValue();
        super.resize(minecraft, width, height);
        this.nameField.setValue(name);
        this.xField.setValue(x);
        this.zField.setValue(z);
    }
}
