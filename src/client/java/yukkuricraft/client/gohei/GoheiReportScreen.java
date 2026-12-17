package yukkuricraft.client.gohei;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import yukkuricraft.gohei.GoheiTheme;
import yukkuricraft.network.GoheiActionPayload;
import yukkuricraft.network.GoheiReport;

import java.util.ArrayList;
import java.util.List;

// The window the gohei opens. By default a compact summary (the key lines, plus anything that is a warning or a
// problem); the Full button shows every line, in tabs. Lines that are about a place have a [Locate] link, bars show
// hunger and stash, and the buttons below follow the Yukkuri and run whatever buttons features have registered
// (see GoheiButtons).
public class GoheiReportScreen extends Screen {
    private static final int PANEL_WIDTH = 330;
    private static final int PADDING = 8;
    private static final int LINE_HEIGHT = 10;
    private static final int GAP = 3;
    private static final int BAR_WIDTH = 120;
    private static final int BAR_HEIGHT = 5;
    private static final int TAB_HEIGHT = 16;
    private static final String THEME_BUTTON = "theme"; // the server's button (see GoheiItem) shown as a swatch
    private static final int SWATCH = 12;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 4;
    private static final int MIN_BUTTON_WIDTH = 56;
    private static final int MAX_BUTTON_WIDTH = 72;

    // Kept between windows (they are reopened when a button changes something), so the choice sticks
    private static boolean compactView = true;
    private static int lastTab;

    private record Row(GoheiReport.Line line, List<FormattedCharSequence> text, int height) {
    }

    private record Box(int left, int top, int right, int bottom, BlockPos pos, String label) {
    }

    private final GoheiReport report;
    private final GoheiStyle style;
    private Button themeButton;
    private final List<Row> rows = new ArrayList<>();
    private final List<Box> locateBoxes = new ArrayList<>();
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int textTop;
    private int textHeight;
    private int contentHeight;
    private double scroll;

    public GoheiReportScreen(GoheiReport report) {
        super(Component.literal(report.title()));
        this.report = report;
        this.style = GoheiStyle.of(GoheiTheme.byId(report.theme()));
    }

    private boolean showsTabs() {
        return !compactView && report.tabs().size() > 1;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(PANEL_WIDTH, width - 20);
        if (lastTab >= report.tabs().size()) {
            lastTab = 0;
        }
        List<Button> buttons = makeButtons();
        int perRow = Math.max(1, (panelWidth + BUTTON_GAP) / (MIN_BUTTON_WIDTH + BUTTON_GAP));
        int rowCount = (buttons.size() + perRow - 1) / perRow;
        int footer = rowCount * (BUTTON_HEIGHT + BUTTON_GAP) + 8;
        panelHeight = Math.max(80, height - footer - 20);
        panelX = (width - panelWidth) / 2;
        panelY = 10;
        textTop = panelY + PADDING + LINE_HEIGHT + 6;
        if (lastTab >= report.tabs().size()) {
            lastTab = 0;
        }
        if (showsTabs()) {
            int count = report.tabs().size();
            int tabWidth = (panelWidth - PADDING * 2 - (count - 1) * 2) / count;
            for (int i = 0; i < count; i++) {
                final int index = i;
                Button tab = Button.builder(Component.literal(report.tabs().get(i).name()), button -> {
                    lastTab = index;
                    scroll = 0;
                    rebuildWidgets();
                }).bounds(panelX + PADDING + i * (tabWidth + 2), textTop - 2, tabWidth, TAB_HEIGHT).build();
                tab.active = i != lastTab;
                addRenderableWidget(tab);
            }
            textTop += TAB_HEIGHT + 4;
        }
        textHeight = panelY + panelHeight - PADDING - textTop;
        buildRows();
        placeButtons(buttons, perRow);
        addThemeSwatch();
    }

    // Is the tab with this name the one showing? (Only the full view has tabs.)
    private boolean isTabOpen(String name) {
        return showsTabs() && report.tabs().get(lastTab).name().equals(name);
    }

    // Follow (it only changes this player's view), then the server's buttons (see GoheiButtons), then Full/Compact
    // and Done
    private List<Button> makeButtons() {
        List<Button> buttons = new ArrayList<>();
        if (report.entityId() >= 0) {
            buttons.add(Button.builder(Component.literal("Follow"), button -> {
                onClose();
                ClientFollow.start(report.entityId());
            }).tooltip(Tooltip.create(Component.literal("See through its eyes. Sneak to stop."))).build());
            for (GoheiReport.Button server : report.buttons()) {
                if (server.id().equals(THEME_BUTTON)) {
                    continue; // a small swatch in the corner of the panel instead
                }
                if (!server.tab().isEmpty() && !isTabOpen(server.tab())) {
                    continue; // belongs to a tab that isn't showing
                }
                buttons.add(Button.builder(Component.literal(server.label()), button -> ClientPlayNetworking.send(
                                new GoheiActionPayload(server.id(), report.entityId())))
                        .tooltip(Tooltip.create(Component.literal(server.tooltip()))).build());
            }
        }
        buttons.add(Button.builder(Component.literal(compactView ? "Full" : "Compact"), button -> {
            compactView = !compactView;
            scroll = 0;
            rebuildWidgets();
        }).tooltip(Tooltip.create(Component.literal(compactView
                ? "Show everything, in tabs" : "Show just the summary"))).build());
        buttons.add(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).build());
        return buttons;
    }

    // A small square in the panel's top corner: it shows the colours the next theme would have, and a click switches
    private void addThemeSwatch() {
        themeButton = null;
        if (report.entityId() < 0 || report.buttons().stream().noneMatch(b -> b.id().equals(THEME_BUTTON))) {
            return;
        }
        GoheiTheme next = GoheiTheme.byId(report.theme()).next();
        themeButton = Button.builder(Component.empty(), button -> ClientPlayNetworking.send(
                        new GoheiActionPayload(THEME_BUTTON, report.entityId())))
                .bounds(panelX + panelWidth - SWATCH - 4, panelY + 4, SWATCH, SWATCH)
                .tooltip(Tooltip.create(Component.literal("Window colours: " + GoheiTheme.byId(report.theme())
                        .displayName() + ". Click for " + next.displayName() + ".")))
                .build();
        addRenderableWidget(themeButton);
    }

    // The next theme's colours drawn over the little button: its panel, with a stripe of its border
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (themeButton != null) {
            GoheiStyle next = GoheiStyle.of(GoheiTheme.byId(report.theme()).next());
            int x = themeButton.getX() + 2;
            int y = themeButton.getY() + 2;
            graphics.fill(x, y, x + SWATCH - 4, y + SWATCH - 4, next.panel());
            graphics.fill(x, y, x + SWATCH - 4, y + 2, next.border());
            graphics.fill(x, y + SWATCH - 6, x + SWATCH - 4, y + SWATCH - 4, next.border());
        }
    }

    // Rows of buttons under the panel, each row centred
    private void placeButtons(List<Button> buttons, int perRow) {
        int columns = Math.min(buttons.size(), perRow);
        int buttonWidth = Math.min(MAX_BUTTON_WIDTH, (panelWidth - BUTTON_GAP * (columns - 1)) / columns);
        for (int start = 0; start < buttons.size(); start += perRow) {
            int inRow = Math.min(perRow, buttons.size() - start);
            int x = width / 2 - (buttonWidth * inRow + BUTTON_GAP * (inRow - 1)) / 2;
            int y = panelY + panelHeight + 6 + (start / perRow) * (BUTTON_HEIGHT + BUTTON_GAP);
            for (int i = start; i < start + inRow; i++) {
                Button button = buttons.get(i);
                button.setX(x);
                button.setY(y);
                button.setWidth(buttonWidth);
                addRenderableWidget(button);
                x += buttonWidth + BUTTON_GAP;
            }
        }
    }

    private void buildRows() {
        rows.clear();
        List<GoheiReport.Line> shown = new ArrayList<>();
        if (compactView) {
            for (GoheiReport.Tab tab : report.tabs()) {
                for (GoheiReport.Line line : tab.lines()) {
                    if (line.compact() || line.level() == GoheiReport.WARN || line.level() == GoheiReport.BAD) {
                        shown.add(line);
                    }
                }
            }
        } else if (!report.tabs().isEmpty()) {
            shown.addAll(report.tabs().get(lastTab).lines());
        }
        int locateWidth = font.width("[Locate]") + 6;
        for (GoheiReport.Line line : shown) {
            int wrapWidth = panelWidth - PADDING * 2 - 6 - (line.pos().isPresent() ? locateWidth : 0);
            List<FormattedCharSequence> text = font.split(styled(line), wrapWidth);
            int height = text.size() * LINE_HEIGHT + (line.bar() >= 0 ? BAR_HEIGHT + 3 : 0) + GAP;
            rows.add(new Row(line, text, height));
        }
        contentHeight = rows.stream().mapToInt(Row::height).sum();
        scroll = Math.clamp(scroll, 0.0, Math.max(0, contentHeight - textHeight));
    }

    // Problems (yellow, red) are marked with "!" as well as colour; the label stays gold otherwise
    private Component styled(GoheiReport.Line line) {
        int level = Math.clamp(line.level(), 0, 3);
        boolean problem = level == GoheiReport.WARN || level == GoheiReport.BAD;
        int labelColor = problem ? style.levelColor(level) : style.label();
        MutableComponent text = Component.empty();
        String label = (problem ? "! " : "") + (line.label().isEmpty() ? "" : line.label() + ": ");
        if (!label.isEmpty()) {
            text.append(Component.literal(label).withStyle(Style.EMPTY.withColor(labelColor)));
        }
        return text.append(Component.literal(line.value()).withStyle(Style.EMPTY.withColor(style.levelColor(level))));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(panelX - 1, panelY - 1, panelX + panelWidth + 1, panelY + panelHeight + 1, style.border());
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, style.panel());
        graphics.drawString(font, title.getVisualOrderText(), width / 2 - font.width(title) / 2, panelY + PADDING,
                style.title(), style.shadow());
        graphics.fill(panelX + PADDING, panelY + PADDING + LINE_HEIGHT + 2, panelX + panelWidth - PADDING,
                panelY + PADDING + LINE_HEIGHT + 3, style.border());

        locateBoxes.clear();
        if (rows.isEmpty()) {
            graphics.drawString(font, "Nothing to report.", panelX + PADDING, textTop, style.dim(), style.shadow());
        }
        graphics.enableScissor(panelX, textTop, panelX + panelWidth, textTop + textHeight);
        int y = textTop - (int) scroll;
        int locateWidth = font.width("[Locate]");
        for (Row row : rows) {
            int lineY = y;
            for (FormattedCharSequence part : row.text()) {
                graphics.drawString(font, part, panelX + PADDING, lineY, style.text(), style.shadow());
                lineY += LINE_HEIGHT;
            }
            if (row.line().pos().isPresent()) {
                int left = panelX + panelWidth - PADDING - 6 - locateWidth;
                Box box = new Box(left, y - 1, left + locateWidth, y + LINE_HEIGHT - 1, row.line().pos().get(),
                        row.line().label().isEmpty() ? "Marked place" : row.line().label());
                boolean hover = mouseX >= box.left && mouseX < box.right && mouseY >= Math.max(box.top, textTop)
                        && mouseY < Math.min(box.bottom, textTop + textHeight);
                graphics.drawString(font, "[Locate]", left, y, hover ? style.locateHover() : style.locate(), style.shadow());
                locateBoxes.add(box);
            }
            if (row.line().bar() >= 0) {
                int barTop = y + row.text().size() * LINE_HEIGHT + 1;
                int filled = BAR_WIDTH * row.line().bar() / 100;
                graphics.fill(panelX + PADDING, barTop, panelX + PADDING + BAR_WIDTH, barTop + BAR_HEIGHT, style.barBack());
                graphics.fill(panelX + PADDING, barTop, panelX + PADDING + filled, barTop + BAR_HEIGHT,
                        barColor(row.line()));
            }
            y += row.height();
        }
        graphics.disableScissor();

        int max = contentHeight - textHeight;
        if (max > 0) {
            int barHeight = Math.max(12, textHeight * textHeight / contentHeight);
            int barY = textTop + (int) ((textHeight - barHeight) * (scroll / max));
            graphics.fill(panelX + panelWidth - 5, barY, panelX + panelWidth - 3, barY + barHeight, style.scrollBar());
        }
    }

    // A full bar is green, a low one red: the line's own colour when it is a warning, else by how full it is
    private int barColor(GoheiReport.Line line) {
        if (line.level() == GoheiReport.BAD) {
            return style.barLow();
        }
        if (line.level() == GoheiReport.WARN) {
            return style.barMid();
        }
        return line.bar() < 25 ? style.barLow() : line.bar() < 50 ? style.barMid() : style.barFull();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseY >= textTop && mouseY < textTop + textHeight) {
            for (Box box : locateBoxes) {
                if (mouseX >= box.left && mouseX < box.right && mouseY >= box.top && mouseY < box.bottom) {
                    onClose();
                    LocateMarkers.add(box.pos, box.label);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.clamp(scroll - scrollY * LINE_HEIGHT * 2, 0.0, Math.max(0, contentHeight - textHeight));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
