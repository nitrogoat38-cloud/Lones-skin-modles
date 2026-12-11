package com.lones.skinmodles;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.List;

public class SkinScreen extends Screen {
    private static final int PER_PAGE = 8; // 2 columns x 4 rows
    private final Screen parent;
    private int page = 0;
    private Text status = Text.empty();

    public SkinScreen(Screen parent) {
        super(Text.translatable("lonesskinmodles.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        List<String> skins = SkinManager.list();
        int pages = Math.max(1, (skins.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);

        int bw = 150, bh = 20, gap = 4;
        int left = width / 2 - bw - gap / 2;
        int top = 36;

        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= skins.size()) break;
            String name = skins.get(idx);
            boolean active = name.equals(SkinManager.selected());
            int x = left + (i % 2) * (bw + gap);
            int y = top + (i / 2) * (bh + gap);
            addDrawableChild(ButtonWidget.builder(Text.literal((active ? "\u2714 " : "") + name), b -> {
                SkinManager.select(name);
                clearAndInit();
            }).dimensions(x, y, bw, bh).build());
        }

        int navY = top + 4 * (bh + gap) + 2;
        addDrawableChild(ButtonWidget.builder(Text.translatable("lonesskinmodles.prev"), b -> { page--; clearAndInit(); })
                .dimensions(left, navY, 70, bh).build()).active = page > 0;
        addDrawableChild(ButtonWidget.builder(Text.translatable("lonesskinmodles.next"), b -> { page++; clearAndInit(); })
                .dimensions(left + 2 * bw + gap - 70, navY, 70, bh).build()).active = page < pages - 1;

        int row2 = navY + bh + 10;
        addDrawableChild(ButtonWidget.builder(Text.translatable("lonesskinmodles.upload"), b -> pickFiles())
                .dimensions(left, row2, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("lonesskinmodles.folder"),
                b -> Util.getOperatingSystem().open(SkinManager.SKIN_DIR.toFile()))
                .dimensions(left + bw + gap, row2, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("lonesskinmodles.reset"), b -> {
            SkinManager.select(null);
            clearAndInit();
        }).dimensions(left, row2 + bh + gap, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("lonesskinmodles.done"), b -> close())
                .dimensions(left + bw + gap, row2 + bh + gap, bw, bh).build());
    }

    private void pickFiles() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            filters.put(stack.UTF8("*.png")).flip();
            String result = TinyFileDialogs.tinyfd_openFileDialog("Choose skin PNG(s)", "", filters, "PNG skins", true);
            if (result == null) return;
            importAll(java.util.Arrays.stream(result.split("\\|")).map(Path::of).toList());
        }
    }

    @Override
    public void onFilesDropped(List<Path> paths) {
        importAll(paths);
    }

    private void importAll(List<Path> paths) {
        int ok = 0;
        for (Path p : paths) {
            if (SkinManager.importFile(p)) {
                ok++;
                String n = p.getFileName().toString();
                SkinManager.select(n.substring(0, n.length() - 4));
            }
        }
        status = ok > 0 ? Text.literal("Added " + ok + " skin(s)") : Text.translatable("lonesskinmodles.bad");
        clearAndInit();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable("lonesskinmodles.hint"), width / 2, height - 30, 0xAAAAAA);
        context.drawCenteredTextWithShadow(textRenderer, status, width / 2, height - 18, 0x55FF55);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
