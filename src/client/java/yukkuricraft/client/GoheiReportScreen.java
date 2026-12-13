package yukkuricraft.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import yukkuricraft.network.GoheiActionPayload;
import yukkuricraft.network.GoheiReport;

import java.util.ArrayList;
import java.util.List;

// The window the gohei opens. By default a compact summary (the key lines, plus anything that is a warning or a
// problem); the Full button shows every line, in tabs. Lines that are about a place have a [Locate] link, bars show
// hunger and stash, and the buttons below follow the Yukkuri, show its paths or change what the paths show.
public class GoheiReportScreen extends Screen {
    private static final int PANEL_WIDTH = 330;
    private static final int PADDING = 8;
    private static final int LINE_HEIGHT = 10;
    private static final int GAP = 3;
    private static final int BAR_WIDTH = 120;
    private static final int BAR_HEIGHT = 5;
    private static final int TAB_HEIGHT = 16;
    private static final int FOOTER = 32;
    private static final int PANEL_COLOR = 0xD0101018;
    private static final int BORDER_COLOR = 0xFFB08040;
    private static final int LABEL_COLOR = 0xFFFFAA00;
    private static final int[] LEVEL_COLORS = {0xFFFFFFFF, 0xFFFFFF55, 0xFFFF5555, 0xFF55FF55}; // normal, warn, bad, good

    // Kept between windows (they are reopened when a button changes something), so the choice sticks
    private static boolean compactView = true;
    private static int lastTab;

    private record Row(GoheiReport.Line line, List<FormattedCharSequence> text, int height) {
    }

    private record Box(int left, int top, int right, int bottom, BlockPos pos, String label) {
    }

    private final GoheiReport report;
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
    }

    private boolean showsTabs() {
        return !compactView && report.tabs().size() > 1;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(PANEL_WIDTH, width - 20);
        panelHeight = Math.max(80, height - FOOTER - 20);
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
        addButtons();
    }

    private void addButtons() {
        List<Button> buttons = new ArrayList<>();
        if (report.entityId() >= 0) {
            buttons.add(Button.builder(Component.literal("Follow"), button -> {
                onClose();
                ClientFollow.start(report.entityId());
            }).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Component.literal("See through its eyes. Sneak to stop."))).build());
            buttons.add(Button.builder(Component.literal("Paths"), button -> ClientPlayNetworking.send(
                    new GoheiActionPayload(GoheiActionPayload.TOGGLE_PATHS, report.entityId()))).tooltip(
                    net.minecraft.client.gui.components.Tooltip.create(
                            Component.literal("Show or hide its paths while you hold the gohei"))).build());
            buttons.add(Button.builder(Component.literal("Mode"), button -> ClientPlayNetworking.send(
                    new GoheiActionPayload(GoheiActionPayload.CYCLE_MODE, report.entityId()))).tooltip(
                    net.minecraft.client.gui.components.Tooltip.create(
                            Component.literal("Change what the path particles show"))).build());
        }
        buttons.add(Button.builder(Component.literal(compactView ? "Full" : "Compact"), button -> {
            compactView = !compactView;
            scroll = 0;
            rebuildWidgets();
        }).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(compactView
                ? "Show everything, in tabs" : "Show just the summary"))).build());
        buttons.add(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).build());

        int gap = 4;
        int buttonWidth = Math.min(64, (panelWidth - gap * (buttons.size() - 1)) / buttons.size());
        int total = buttonWidth * buttons.size() + gap * (buttons.size() - 1);
        int x = width / 2 - total / 2;
        for (Button button : buttons) {
            button.setX(x);
            button.setY(panelY + panelHeight + 6);
            button.setWidth(buttonWidth);
            addRenderableWidget(button);
            x += buttonWidth + gap;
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
        scroll = Math.min(scroll, Math.max(0, contentHeight - textHeight));
    }

    // Problems (yellow, red) are marked with "!" as well as colour; the label stays gold otherwise
    private static Component styled(GoheiReport.Line line) {
        int level = Math.max(0, Math.min(LEVEL_COLORS.length - 1, line.level()));
        boolean problem = level == GoheiReport.WARN || level == GoheiReport.BAD;
        int labelColor = problem ? LEVEL_COLORS[level] : LABEL_COLOR;
        MutableComponent text = Component.empty();
        String label = (problem ? "! " : "") + (line.label().isEmpty() ? "" : line.label() + ": ");
        if (!label.isEmpty()) {
            text.append(Component.literal(label).withStyle(Style.EMPTY.withColor(labelColor)));
        }
        return text.append(Component.literal(line.value()).withStyle(Style.EMPTY.withColor(LEVEL_COLORS[level])));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(panelX - 1, panelY - 1, panelX + panelWidth + 1, panelY + panelHeight + 1, BORDER_COLOR);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL_COLOR);
        graphics.drawCenteredString(font, title, width / 2, panelY + PADDING, 0xFFFFD27F);
        graphics.fill(panelX + PADDING, panelY + PADDING + LINE_HEIGHT + 2, panelX + panelWidth - PADDING,
                panelY + PADDING + LINE_HEIGHT + 3, BORDER_COLOR);

        locateBoxes.clear();
        if (rows.isEmpty()) {
            graphics.drawString(font, "Nothing to report.", panelX + PADDING, textTop, 0xFFAAAAAA);
        }
        graphics.enableScissor(panelX, textTop, panelX + panelWidth, textTop + textHeight);
        int y = textTop - (int) scroll;
        int locateWidth = font.width("[Locate]");
        for (Row row : rows) {
            int lineY = y;
            for (FormattedCharSequence part : row.text()) {
                graphics.drawString(font, part, panelX + PADDING, lineY, 0xFFFFFFFF);
                lineY += LINE_HEIGHT;
            }
            if (row.line().pos().isPresent()) {
                int left = panelX + panelWidth - PADDING - 6 - locateWidth;
                Box box = new Box(left, y - 1, left + locateWidth, y + LINE_HEIGHT - 1, row.line().pos().get(),
                        row.line().label().isEmpty() ? "Marked place" : row.line().label());
                boolean hover = mouseX >= box.left && mouseX < box.right && mouseY >= Math.max(box.top, textTop)
                        && mouseY < Math.min(box.bottom, textTop + textHeight);
                graphics.drawString(font, "[Locate]", left, y, hover ? 0xFFFFFF55 : 0xFF55FFFF);
                locateBoxes.add(box);
            }
            if (row.line().bar() >= 0) {
                int barTop = y + row.text().size() * LINE_HEIGHT + 1;
                int filled = BAR_WIDTH * row.line().bar() / 100;
                graphics.fill(panelX + PADDING, barTop, panelX + PADDING + BAR_WIDTH, barTop + BAR_HEIGHT, 0xFF303030);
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
            graphics.fill(panelX + panelWidth - 5, barY, panelX + panelWidth - 3, barY + barHeight, BORDER_COLOR);
        }
    }

    // A full bar is green, a low one red: the line's own colour when it is a warning, else by how full it is
    private static int barColor(GoheiReport.Line line) {
        if (line.level() == GoheiReport.BAD) {
            return 0xFFD04040;
        }
        if (line.level() == GoheiReport.WARN) {
            return 0xFFD0B040;
        }
        return line.bar() < 25 ? 0xFFD04040 : line.bar() < 50 ? 0xFFD0B040 : 0xFF50C050;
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
        scroll = Math.max(0, Math.min(Math.max(0, contentHeight - textHeight), scroll - scrollY * LINE_HEIGHT * 2));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
