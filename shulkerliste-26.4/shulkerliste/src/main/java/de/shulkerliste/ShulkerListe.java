package de.shulkerliste;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.*;
import java.util.*;

public class ShulkerListe implements ClientModInitializer {
    public static class Eintrag {
        String name, welt, dimension;
        int x, y, z;
        boolean steht;
    }
    private record Warten(BlockPos pos, String name, boolean benannt, int bis) {}

    static final List<Eintrag> LISTE = new ArrayList<>();
    private final List<Warten> warten = new ArrayList<>();
    private static final Path DATEI = FabricLoader.getInstance().getConfigDir().resolve("shulkerliste.json");
    private int tick;

    @Override
    public void onInitializeClient() {
        laden();
        KeyMapping.Category kategorie = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("shulkerliste", "main"));
        KeyMapping taste = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.shulkerliste.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_U, kategorie));

        // Beim Rechtsklick mit einer Shulker merken, wo sie landen könnte
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            var stack = player.getItemInHand(hand);
            if (level.isClientSide() && stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock) {
                var eigen = stack.get(DataComponents.CUSTOM_NAME);
                String name = eigen != null ? eigen.getString() : item.getBlock().getName().getString();
                for (BlockPos p : List.of(hit.getBlockPos(), hit.getBlockPos().relative(hit.getDirection()))) {
                    if (!(level.getBlockState(p).getBlock() instanceof ShulkerBoxBlock)) {
                        warten.add(new Warten(p.immutable(), name, eigen != null, tick + 10));
                    }
                }
            }
            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (taste.consumeClick()) client.gui.setScreen(new ListenScreen());
            if (client.level == null) {
                warten.clear();
                return;
            }
            tick++;
            String welt = welt(client);
            String dim = client.level.dimension().identifier().toString();
            boolean geaendert = false;

            for (Iterator<Warten> it = warten.iterator(); it.hasNext(); ) {
                Warten w = it.next();
                if (client.level.getBlockState(w.pos()).getBlock() instanceof ShulkerBoxBlock) {
                    eintragen(w, welt, dim);
                    it.remove();
                    geaendert = true;
                } else if (tick > w.bis()) it.remove();
            }

            // Abgebaute Shulker erkennen (nur in geladenen Chunks)
            if (tick % 10 == 0) {
                for (Eintrag e : LISTE) {
                    if (!e.steht || !e.welt.equals(welt) || !e.dimension.equals(dim)) continue;
                    if (!client.level.getChunkSource().hasChunk(e.x >> 4, e.z >> 4)) continue;
                    if (!(client.level.getBlockState(new BlockPos(e.x, e.y, e.z)).getBlock() instanceof ShulkerBoxBlock)) {
                        e.steht = false;
                        geaendert = true;
                    }
                }
            }
            if (geaendert) speichern();
        });
    }

    private void eintragen(Warten w, String welt, String dim) {
        // Benannte Shulker: gleicher Name. Unbenannte: nur eine abgebaute gleicher Farbe.
        Eintrag ziel = LISTE.stream()
                .filter(e -> e.welt.equals(welt) && e.name.equals(w.name()) && (w.benannt() || !e.steht))
                .findFirst().orElse(null);
        if (ziel == null) {
            ziel = new Eintrag();
            LISTE.add(ziel);
        }
        ziel.name = w.name();
        ziel.welt = welt;
        ziel.dimension = dim;
        ziel.x = w.pos().getX();
        ziel.y = w.pos().getY();
        ziel.z = w.pos().getZ();
        ziel.steht = true;
    }

    static String welt(Minecraft client) {
        if (client.hasSingleplayerServer()) {
            return client.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
        }
        var server = client.getCurrentServer();
        return server != null ? server.ip : "unbekannt";
    }

    private static void laden() {
        try {
            if (Files.exists(DATEI)) {
                List<Eintrag> alt = new Gson().fromJson(Files.readString(DATEI), new TypeToken<List<Eintrag>>() {}.getType());
                if (alt != null) LISTE.addAll(alt);
            }
        } catch (Exception e) {
            System.err.println("Shulker-Liste konnte nicht geladen werden: " + e);
        }
    }

    static void speichern() {
        try {
            Files.writeString(DATEI, new Gson().toJson(LISTE));
        } catch (Exception e) {
            System.err.println("Shulker-Liste konnte nicht gespeichert werden: " + e);
        }
    }
}
