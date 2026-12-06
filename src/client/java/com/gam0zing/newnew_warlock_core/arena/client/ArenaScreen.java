package com.gam0zing.newnew_warlock_core.arena.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.gam0zing.newnew_warlock_core.arena.ArenaDimension;
import com.gam0zing.newnew_warlock_core.arena.ArenaState;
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
    private Button dropsButton;

    /** 布局参数：搜索框 / 两侧面板 / 队伍操作栏的坐标，init 时算一次，渲染时复用 */
    private int searchY;
    private int panelWidth;
    private int leftX;
    private int rightX;
    private int listTop;
    private int barTop;
    private int listHeight;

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

        // 自下而上固定五行：队伍操作栏 → 重建开关 → 掉落/还原 → 进出按钮 → 状态文字
        int travelY = this.height - 34;
        int resetY = this.height - 58;
        int rebuildY = this.height - 82;
        this.searchY = 30;
        this.panelWidth = (this.width - MARGIN * 3) / 2;
        this.leftX = MARGIN;
        this.rightX = MARGIN * 2 + this.panelWidth;
        this.listTop = this.searchY + 20;
        this.barTop = this.height - 106;
        this.listHeight = Math.max(40, this.barTop - 6 - this.listTop);

        // 数量框、生成、清除三件套按面板宽度自适应，窄屏也不会互相压住
        int countWidth = 36;
        int clearWidth = 56;
        int spawnWidth = Math.max(40, Math.min(100, this.panelWidth - countWidth - clearWidth - 12));

        this.firstList = new MobList(this.minecraft, this.panelWidth, this.listHeight, this.listTop, ROW_HEIGHT);
        this.firstList.updateSizeAndPosition(this.panelWidth, this.listHeight, this.leftX, this.listTop);
        this.addRenderableWidget(this.firstList);

        this.secondList = new MobList(this.minecraft, this.panelWidth, this.listHeight, this.listTop, ROW_HEIGHT);
        this.secondList.updateSizeAndPosition(this.panelWidth, this.listHeight, this.rightX, this.listTop);
        this.addRenderableWidget(this.secondList);

        EditBox firstSearch = new EditBox(this.font, this.leftX, this.searchY, this.panelWidth, 16,
            Component.translatable("screen.newnew_warlock_core.arena.search"));
        firstSearch.setMaxLength(64);
        firstSearch.setResponder(query -> this.refresh(this.firstList, query));
        this.addRenderableWidget(firstSearch);

        EditBox secondSearch = new EditBox(this.font, this.rightX, this.searchY, this.panelWidth, 16,
            Component.translatable("screen.newnew_warlock_core.arena.search"));
        secondSearch.setMaxLength(64);
        secondSearch.setResponder(query -> this.refresh(this.secondList, query));
        this.addRenderableWidget(secondSearch);

        this.firstCount = this.createCountBox(this.leftX, this.barTop, countWidth);
        this.secondCount = this.createCountBox(this.rightX, this.barTop, countWidth);

        this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.spawn"),
            button -> this.spawn(1)).bounds(this.leftX + countWidth + 4, this.barTop, spawnWidth, 20).build());
        this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.spawn"),
            button -> this.spawn(2)).bounds(this.rightX + countWidth + 4, this.barTop, spawnWidth, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.clear"),
            button -> this.clear(1)).bounds(this.leftX + this.panelWidth - clearWidth, this.barTop, clearWidth, 20).build());
        this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.clear"),
            button -> this.clear(2)).bounds(this.rightX + this.panelWidth - clearWidth, this.barTop, clearWidth, 20).build());

        this.rebuildButton = this.addRenderableWidget(Button.builder(
            this.rebuildLabel(),
            button -> {
                this.rebuild = !this.rebuild;
                button.setMessage(this.rebuildLabel());
            })
            .bounds(this.width / 2 - 104, rebuildY, 208, 20).build());

        int halfWidth = Math.min(150, (this.width - 24) / 2 - 2);
        this.dropsButton = this.addRenderableWidget(Button.builder(
            this.dropsLabel(),
            button -> this.send(new ArenaActionPayload(ArenaActionPayload.Action.TOGGLE_DROPS, 0, 0, null, true)))
            .bounds(this.width / 2 - halfWidth - 2, resetY, halfWidth, 20).build());
        this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.reset"),
            button -> this.send(new ArenaActionPayload(ArenaActionPayload.Action.RESET_CHUNKS, 0, 0, null, true)))
            .bounds(this.width / 2 + 2, resetY, halfWidth, 20).build());

        this.enterButton = this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.enter"),
            button -> this.send(new ArenaActionPayload(ArenaActionPayload.Action.ENTER, 0, 0, null, true)))
            .bounds(this.width / 2 - 104, travelY, 100, 20).build());
        this.exitButton = this.addRenderableWidget(Button.builder(
            Component.translatable("screen.newnew_warlock_core.arena.exit"),
            button -> this.send(new ArenaActionPayload(ArenaActionPayload.Action.EXIT, 0, 0, null, true)))
            .bounds(this.width / 2 + 4, travelY, 100, 20).build());

        this.refresh(this.firstList, "");
        this.refresh(this.secondList, "");
        this.updateTravelButtons();
        // 打开界面时向服务端确认当前开关状态，避免按钮文字与实际生效值不一致
        this.send(new ArenaActionPayload(ArenaActionPayload.Action.QUERY_STATE, 0, 0, null, true));
    }

    private EditBox createCountBox(int x, int y, int width) {
        EditBox box = new EditBox(this.font, x, y, width, 20,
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

    private Component dropsLabel() {
        return Component.translatable(ArenaState.dropsBlocked
            ? "screen.newnew_warlock_core.arena.drops.off"
            : "screen.newnew_warlock_core.arena.drops.on");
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
        if (this.dropsButton != null) {
            this.dropsButton.setMessage(this.dropsLabel());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(this.leftX - 2, this.searchY - 4,
            this.leftX + this.panelWidth + 2, this.listTop + this.listHeight + 2, COLOR_PANEL);
        graphics.fill(this.rightX - 2, this.searchY - 4,
            this.rightX + this.panelWidth + 2, this.listTop + this.listHeight + 2, COLOR_PANEL);

        graphics.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
        graphics.text(this.font, Component.translatable("screen.newnew_warlock_core.arena.team1"),
            this.leftX, this.searchY - 12, 0xFFFFD080);
        graphics.text(this.font, Component.translatable("screen.newnew_warlock_core.arena.team2"),
            this.rightX, this.searchY - 12, 0xFF80C0FF);

        if (this.status != null) {
            graphics.centeredText(this.font, this.status, this.width / 2, this.height - 12, 0xFFFF6060);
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
