package com.lones.skinmodles;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

public final class SkinManager {
    public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("lonesskinmodles");
    public static final Path SKIN_DIR = DIR.resolve("skins");
    private static final Path CFG = DIR.resolve("selected.txt");
    private static final String[] BUILTIN = {"spiderman", "batman", "superman", "ironman", "hulk"};

    private static final Map<String, Identifier> TEXTURES = new HashMap<>();
    private static String selected = null;

    private SkinManager() {}

    public static void init() {
        try {
            Files.createDirectories(SKIN_DIR);
            for (String name : BUILTIN) {
                Path target = SKIN_DIR.resolve(name + ".png");
                if (Files.exists(target)) continue;
                try (InputStream in = SkinManager.class.getResourceAsStream(
                        "/assets/" + LonesSkinModles.MOD_ID + "/skins/" + name + ".png")) {
                    if (in != null) Files.copy(in, target);
                }
            }
            if (Files.exists(CFG)) {
                String s = Files.readString(CFG).trim();
                if (!s.isEmpty() && Files.exists(SKIN_DIR.resolve(s + ".png"))) selected = s;
            }
        } catch (IOException e) {
            System.err.println("[LonesSkinModles] init failed: " + e);
        }
    }

    public static List<String> list() {
        List<String> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(SKIN_DIR)) {
            s.map(p -> p.getFileName().toString())
             .filter(n -> n.toLowerCase(Locale.ROOT).endsWith(".png"))
             .map(n -> n.substring(0, n.length() - 4))
             .sorted(String.CASE_INSENSITIVE_ORDER)
             .forEach(out::add);
        } catch (IOException ignored) {}
        return out;
    }

    public static String selected() { return selected; }

    public static void select(String name) {
        selected = name;
        try { Files.writeString(CFG, name == null ? "" : name); } catch (IOException ignored) {}
    }

    /** Copies a PNG into the skins folder. Returns false if it isn't a valid 64x64 skin. */
    public static boolean importFile(Path source) {
        if (!source.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) return false;
        try (InputStream in = Files.newInputStream(source)) {
            NativeImage img = NativeImage.read(in);
            boolean ok = img.getWidth() == 64 && img.getHeight() == 64;
            img.close();
            if (!ok) return false;
            Files.copy(source, SKIN_DIR.resolve(source.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            reloadTextures();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Called from the mixin. Returns null to keep the player's real skin. */
    public static SkinTextures current(SkinTextures original) {
        if (selected == null) return null;
        Identifier id = textureFor(selected);
        if (id == null) return null;
        PlayerSkinType model = selected.toLowerCase(Locale.ROOT).endsWith("_slim")
                ? PlayerSkinType.SLIM : PlayerSkinType.WIDE;
        // If this line fails to compile on your exact 1.21.11 mappings, this is the ONE place to adjust.
        return new SkinTextures(new AssetInfo.TextureAssetInfo(id), original.cape(), original.elytra(), model, true);
    }

    private static Identifier textureFor(String name) {
        Identifier cached = TEXTURES.get(name);
        if (cached != null) return cached;
        Path file = SKIN_DIR.resolve(name + ".png");
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage img = NativeImage.read(in);
            if (img.getWidth() != 64 || img.getHeight() != 64) { img.close(); return null; }
            String safe = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_") + "_" + Integer.toHexString(name.hashCode());
            Identifier id = Identifier.of(LonesSkinModles.MOD_ID, "skin/" + safe);
            MinecraftClient.getInstance().getTextureManager()
                    .registerTexture(id, new NativeImageBackedTexture(() -> "lones_skin_" + safe, img));
            TEXTURES.put(name, id);
            return id;
        } catch (IOException e) {
            return null;
        }
    }

    public static void reloadTextures() {
        for (Identifier id : TEXTURES.values()) MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
        TEXTURES.clear();
    }
}
