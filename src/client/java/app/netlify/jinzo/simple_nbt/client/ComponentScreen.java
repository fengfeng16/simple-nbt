package app.netlify.jinzo.simple_nbt.client;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class ComponentScreen extends Screen {
    private final Screen parent;
    private final List<String> names = Registries.DATA_COMPONENT_TYPE.getIds().stream()
            .filter(Simple_nbtClient::eligible).filter(id -> Registries.DATA_COMPONENT_TYPE.get(id).getCodec() != null)
            .map(Object::toString).sorted().toList();
    private String query = "";
    private boolean descending;
    private ComponentList available, selected;

    ComponentScreen(Screen parent) {
        super(Text.translatable("screen.simple_nbt.components"));
        this.parent = parent;
    }

    protected void init() {
        int half = (width - 24) / 2;
        available = addDrawableChild(new ComponentList(8, half, false));
        selected = addDrawableChild(new ComponentList(width - 8 - half, half, true));
        var hint = Text.translatable("simple_nbt.search");
        var search = addDrawableChild(new TextFieldWidget(textRenderer, 8, 23, width - 100, 20, hint));
        search.setPlaceholder(hint);
        search.setText(query);
        search.setChangedListener(value -> {
            query = value;
            refresh(true);
        });
        addDrawableChild(ButtonWidget.builder(sortLabel(), b -> {
            descending = !descending;
            b.setMessage(sortLabel());
            refresh(true);
        }).dimensions(width - 85, 23, 77, 20).build());
        addDrawableChild(ButtonWidget.builder(customNbtLabel(), button -> {
            Simple_nbtClient.showCustomNbt = !Simple_nbtClient.showCustomNbt;
            button.setMessage(customNbtLabel());
            Simple_nbtClient.save();
        }).dimensions(width / 2 - 125, height - 24, 160, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close())
                .dimensions(width / 2 + 40, height - 24, 85, 20).build());
        refresh(true);
    }

    private Text customNbtLabel() {
        return Text.translatable("simple_nbt.show_custom_nbt",
                Text.translatable(Simple_nbtClient.showCustomNbt ? "options.on" : "options.off"));
    }

    private Text sortLabel() {
        return Text.translatable("simple_nbt.sort", descending ? "Z-A" : "A-Z");
    }

    private void refresh(boolean resetScroll) {
        available.reload(resetScroll);
        selected.reload(resetScroll);
    }

    private final class ComponentList extends AlwaysSelectedEntryListWidget<Row> {
        private final boolean showingSelected;

        ComponentList(int x, int w, boolean showingSelected) {
            super(ComponentScreen.this.client, w, ComponentScreen.this.height - 95, 63, 18);
            setX(x);
            this.showingSelected = showingSelected;
        }

        void reload(boolean resetScroll) {
            double scroll = getScrollY();
            String filter = query.strip().toLowerCase(Locale.ROOT);
            setSelected(null);
            setFocused((net.minecraft.client.gui.Element) null);
            replaceEntries(names.stream()
                    .filter(name -> Simple_nbtClient.selected.contains(name) == showingSelected && name.contains(filter))
                    .sorted(descending ? Comparator.reverseOrder() : Comparator.naturalOrder())
                    .map(Row::new).toList());
            setScrollY(resetScroll ? 0 : scroll);
        }

        public int getRowWidth() { return getWidth() - 16; }

        public boolean mouseClicked(Click click, boolean doubleClick) {
            Row row = getEntryAtPosition(click.x(), click.y());
            if (click.button() == 0 && row != null) {
                if (showingSelected) Simple_nbtClient.selected.remove(row.name);
                else Simple_nbtClient.selected.add(row.name);
                Simple_nbtClient.save();
                refresh(false);
                return true;
            }
            return super.mouseClicked(click, doubleClick);
        }
    }

    private final class Row extends AlwaysSelectedEntryListWidget.Entry<Row> {
        private final String name;
        Row(String name) { this.name = name; }
        public Text getNarration() { return Text.literal(name); }
        public void render(DrawContext ctx, int mx, int my, boolean hovered, float delta) {
            if (hovered) ctx.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0x554488aa);
            String path = name.substring(name.indexOf(':') + 1);
            ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(path, getContentWidth()), getContentX(), getContentY(), 0xffffffff);
            if (hovered) ctx.drawTooltip(textRenderer, getNarration(), mx, my);
        }
    }

    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xffffffff);
        ctx.drawTextWithShadow(textRenderer, listTitle("simple_nbt.available", available), available.getX(), 50, 0xffffffff);
        ctx.drawTextWithShadow(textRenderer, listTitle("simple_nbt.selected", selected), selected.getX(), 50, 0xffffffff);
    }

    private Text listTitle(String key, ComponentList list) {
        var title = Text.translatable(key, list.children().size());
        if (!query.isBlank()) {
            title.append("  ").append(Text.translatable("simple_nbt.filtered").formatted(net.minecraft.util.Formatting.GOLD));
        }
        return title;
    }

    public void close() { client.setScreen(parent); }
}