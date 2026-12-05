package com.gam0zing.newnew_warlock_core.arena.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.gam0zing.newnew_warlock_core.arena.ArenaDimension;
import com.gam0zing.newnew_warlock_core.arena.net.ArenaActionPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * 竞技场控制台：左右两个队伍面板，各自选择生物与数量，支持生成/清除，并可从界面进出竞技场。
 */
public class ArenaScreen extends Screen {

    private static final int MARGIN = 8;
    private static final int ROW_HEIGHT = 20;

    private static final int COLOR_PANEL = 0xC0101216;

    /** 全部可召唤且非杂项的实体类型 */
    private final List<EntityType<?>> allTypes = new ArrayList<>();

    private MobList firstList;
    private MobList secondList;
    private EditBox firstCount;
    private EditBox secondCount;
    private Button enterButton;
    private Button exitButton;
    private Button rebuildButton;

    /** 生成时是否套用生物重建（rebuild）数值 */
    private boolean rebuild = true;

    @Nullable
    private Component status;

    public ArenaScreen() {
        super(Component.translatable("screen.newnew_warlock_core.arena"));
    }

    @Override
    protected void init() {
        this.collectTypes();

        int top = 32;
        int panelWidth = (this.width - MARGIN * 3) / 2;
        int leftX = MARGIN;
        int rightX = MARGIN * 2 + panelWidth;
        int listTop = top + 20;
        int barTop = this.height - 58;
        int listHeight = Math.max(40, barTop - listTop - 4);

        this.firstList = new MobList(this.minecraft, panelWidth, listHeight, listTop, ROW_HEIGHT);
        this.firstList.updateSizeAndPosition(panelWidth, listHeight, leftX, listTop);
        this.addRenderableWidget(this.firstList);

        this.secondList = new MobList(this.minecraft, panelWidth, listHeight, listTop, ROW_HEIGHT);
        this.secondList.updateSizeAndPosition(panelWidth, listHeight, rightX, listTop);
        this.addRenderableWidget(this.secondList);

        EditBox firstSearch = new EditBox(this.font, leftX, top, panelWidth, 16,
            Component.translatable("screen.newnew_warlock_core.arena.search"));
        firstSearch.setMaxLength(64);
        firstSearch.setResponder(query -> this.refresh(this.firstList, query));
        this.addRenderableWidget(firstSearch);

        EditBox secondSearch = new EditBox(this.font, rightX, top, panelWidth, 16,
            Component.translatable("screen.newnew_warlock_core.arena.search"));
        secondSearch.setMaxLength(64);
        secondSearch.setResponder(query -> this.refresh(this.secondList, query));
        this.addRenderableWidget(secondSearch);

        this.firstCount = this.createCountBox(leftX, barTop);
        this.secondCount = this.createCountBox(rightX, barTop);

        this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.spawn"),
            button -> this.spawn(1)).bounds(leftX + 44, barTop, 70, 20).build());
        this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.spawn"),
            button -> this.spawn(2)).bounds(rightX + 44, barTop, 70, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.clear"),
            button -> this.clear(1)).bounds(leftX + panelWidth - 60, barTop, 60, 20).build());
        this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.clear"),
            button -> this.clear(2)).bounds(rightX + panelWidth - 60, barTop, 60, 20).build());

        int centerY = this.height - 30;
        this.rebuildButton = this.addRenderableWidget(Button.builder(
            this.rebuildLabel(),
            button -> {
                this.rebuild = !this.rebuild;
                button.setMessage(this.rebuildLabel());
            })
            .bounds(this.width / 2 - 104, centerY - 24, 208, 20).build());
        this.enterButton = this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.enter"),
            button -> this.send(new ArenaActionPayload(ArenaActionPayload.Action.ENTER, 0, 0, null, true)))
            .bounds(this.width / 2 - 104, centerY, 100, 20).build());
        this.exitButton = this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.exit"),
            button -> this.send(new ArenaActionPayload(ArenaActionPayload.Action.EXIT, 0, 0, null, true)))
            .bounds(this.width / 2 + 4, centerY, 100, 20).build());

        this.refresh(this.firstList, "");
        this.refresh(this.secondList, "");
        this.updateTravelButtons();
    }

    private EditBox createCountBox(int x, int y) {
        EditBox box = new EditBox(this.font, x, y, 40, 20,
            Component.translatable("screen.newnew_warlock_core.arena.count"));
        box.setMaxLength(2);
        box.setValue("1");
        this.addRenderableWidget(box);
        return box;
    }

    private void collectTypes() {
        this.allTypes.clear();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id == null || !type.canSummon() || type.getCategory() == MobCategory.MISC) {
                continue;
            }
            this.allTypes.add(type);
        }
        this.allTypes.sort((a, b) -> {
            Identifier first = BuiltInRegistries.ENTITY_TYPE.getKey(a);
            Identifier second = BuiltInRegistries.ENTITY_TYPE.getKey(b);
            return String.valueOf(first).compareTo(String.valueOf(second));
        });
    }

    private void refresh(MobList list, String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<EntityType<?>> filtered = new ArrayList<>();
        for (EntityType<?> type : this.allTypes) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            String idText = id == null ? "" : id.toString();
            String name = type.getDescription().getString().toLowerCase(Locale.ROOT);
            if (needle.isEmpty() || idText.contains(needle) || name.contains(needle)) {
                filtered.add(type);
            }
        }
        list.setTypes(filtered);
    }

    private void spawn(int team) {
        MobList list = team == 1 ? this.firstList : this.secondList;
        EditBox countBox = team == 1 ? this.firstCount : this.secondCount;
        MobEntry selected = list == null ? null : list.getSelected();
        if (selected == null) {
            this.status = Component.translatable("screen.newnew_warlock_core.arena.no_selection");
            return;
        }
        int count = parseCount(countBox == null ? "1" : countBox.getValue());
        this.status = null;
        this.send(new ArenaActionPayload(ArenaActionPayload.Action.SPAWN, team, count, selected.typeId(), this.rebuild));
    }

    private Component rebuildLabel() {
        return Component.translatable(this.rebuild
            ? "screen.newnew_warlock_core.arena.rebuild.on"
            : "screen.newnew_warlock_core.arena.rebuild.off");
    }

    private void clear(int team) {
        this.status = null;
        this.send(new ArenaActionPayload(ArenaActionPayload.Action.CLEAR, team, 0, null, this.rebuild));
    }

    private static int parseCount(String value) {
        try {
            int parsed = Integer.parseInt(value.trim());
            return Math.max(1, Math.min(parsed, ArenaDimension.MAX_PER_TEAM));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    private void send(ArenaActionPayload payload) {
        ClientPacketDistributor.sendToServer(payload);
    }

    private void updateTravelButtons() {
        LocalPlayer player = this.minecraft.player;
        boolean inArena = player != null && player.level().dimension().equals(ArenaDimension.LEVEL);
        if (this.enterButton != null) {
            this.enterButton.active = !inArena;
        }
        if (this.exitButton != null) {
            this.exitButton.active = inArena;
        }
    }

    @Override
    public void tick() {
        super.tick();
        this.updateTravelButtons();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int top = 32;
        int panelWidth = (this.width - MARGIN * 3) / 2;
        int leftX = MARGIN;
        int rightX = MARGIN * 2 + panelWidth;
        int listTop = top + 20;
        int barTop = this.height - 58;
        int listHeight = Math.max(40, barTop - listTop - 4);

        graphics.fill(leftX - 2, top - 4, leftX + panelWidth + 2, listTop + listHeight + 2, COLOR_PANEL);
        graphics.fill(rightX - 2, top - 4, rightX + panelWidth + 2, listTop + listHeight + 2, COLOR_PANEL);

        graphics.centeredText(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
        graphics.text(this.font, Component.translatable("screen.newnew_warlock_core.arena.team1"),
            leftX, top - 14, 0xFFFFD080);
        graphics.text(this.font, Component.translatable("screen.newnew_warlock_core.arena.team2"),
            rightX, top - 14, 0xFF80C0FF);

        if (this.status != null) {
            graphics.centeredText(this.font, this.status, this.width / 2, this.height - 44, 0xFFFF6060);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 可滚动的生物列表 */
    private static final class MobList extends ObjectSelectionList<MobEntry> {

        private final int rowWidth;

        MobList(Minecraft minecraft, int width, int height, int y, int itemHeight) {
            super(minecraft, width, height, y, itemHeight);
            this.rowWidth = Math.max(60, width - 20);
        }

        @Override
        public int getRowWidth() {
            return this.rowWidth;
        }

        void setTypes(List<EntityType<?>> types) {
            this.clearEntries();
            for (EntityType<?> type : types) {
                this.addEntry(new MobEntry(type));
            }
        }
    }

    /** 列表条目：显示生物名称与注册名，点击即选中 */
    private static final class MobEntry extends ObjectSelectionList.Entry<MobEntry> {

        @Nullable
        private final Identifier typeId;
        private final Component name;

        MobEntry(EntityType<?> type) {
            this.typeId = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            this.name = type.getDescription();
        }

        @Nullable
        Identifier typeId() {
            return this.typeId;
        }

        @Override
        public Component getNarration() {
            return this.name;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
            int color = hovered ? 0xFFFFFF80 : 0xFFFFFFFF;
            int x = this.getX() + 4;
            int y = this.getY() + 1;
            graphics.text(Minecraft.getInstance().font, this.name, x, y, color);
            graphics.text(Minecraft.getInstance().font,
                String.valueOf(this.typeId), x, y + 9, 0xFF808080);
        }
    }
}
