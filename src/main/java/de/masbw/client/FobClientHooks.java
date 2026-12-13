package de.masbw.client;

import de.masbw.fob.FobPayloads;
import de.masbw.fob.VehicleWorkshop;

/** Pakete der Basis auf der Client-Seite. */
public final class FobClientHooks {
    private FobClientHooks() {}

    public static void menu(FobPayloads.Menu p) {
        FobScreen.open(p.table(), p.data());
    }

    public static void preview(FobPayloads.Preview p) {
        de.masbw.client.ui.BuildPreviewScreen.received(p);
    }

    public static void workshop(VehicleWorkshop.Open p) {
        WorkshopScreen.open(p.pos(), p.data());
    }
}
