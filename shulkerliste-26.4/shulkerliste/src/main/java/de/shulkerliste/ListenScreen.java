package de.shulkerliste;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ListenScreen extends Screen {
    private int seite;

    public ListenScreen() {
        super(Component.literal("Shulker-Liste"));
    }

    @Override
    protected void init() {
        String welt = ShulkerListe.welt(minecraft);
        var meine = ShulkerListe.LISTE.stream().filter(e -> e.welt.equals(welt)).toList();
        int proSeite = Math.max(1, (height - 70) / 22);
        int seiten = Math.max(1, (meine.size() + proSeite - 1) / proSeite);
        seite = Math.min(seite, seiten - 1);
        int x = width / 2 - 155;

        knopf(meine.isEmpty() ? "Noch keine Shulker hingestellt" : "Meine Shulker (Klick = Eintrag löschen)", x, 10, 310, () -> {});
        int y = 36;
        for (var e : meine.stream().skip((long) seite * proSeite).limit(proSeite).toList()) {
            String ort = e.x + " / " + e.y + " / " + e.z + " (" + e.dimension.replace("minecraft:", "") + ")";
            knopf(e.name + ": " + (e.steht ? "" : "mitgenommen, war bei ") + ort, x, y, 310, () -> {
                ShulkerListe.LISTE.remove(e);
                ShulkerListe.speichern();
                rebuildWidgets();
            });
            y += 22;
        }
        if (seiten > 1) {
            knopf("Seite " + (seite + 1) + "/" + seiten + " >", x, height - 26, 150, () -> {
                seite = (seite + 1) % seiten;
                rebuildWidgets();
            });
        }
        knopf("Schließen", x + 160, height - 26, 150, this::onClose);
    }

    private void knopf(String text, int x, int y, int breite, Runnable aktion) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> aktion.run()).bounds(x, y, breite, 20).build());
    }
}
