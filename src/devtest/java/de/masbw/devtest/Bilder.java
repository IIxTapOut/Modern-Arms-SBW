package de.masbw.devtest;

import de.masbw.MaSbw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Bildschirmfotos der Menüs, ohne Welt: ./gradlew runClient -Pbilder (vorher runGameTestServer, der Test menuSnapshot
 * schreibt run-gametest/menu.dat). Öffnet nacheinander Bauen (mit jeder Kategorie), Lage, Aufträge und Kaserne in zwei
 * GUI-Größen, legt die Fotos in run/screenshots/menu-*.png und beendet das Spiel.
 */
@EventBusSubscriber(modid = MaSbw.MODID, value = Dist.CLIENT)
public final class Bilder {
    private Bilder() {}

    private record Shot(String name, int scale, Supplier<Screen> screen) {}

    private static List<Shot> shots;
    private static int step, wait;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        String src = System.getProperty("masbw.bilder");
        if (src == null || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (shots == null) {
            // beim ersten Start fragt Minecraft erst nach Bedienhilfen: überspringen
            if (mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.options.save();
                mc.setScreen(new TitleScreen());
                return;
            }
            if (!(mc.screen instanceof TitleScreen)) return;
            // auf Deutsch wie beim Besitzer (die Texte sind länger als die englischen)
            if (!"de_de".equals(mc.options.languageCode)) {
                mc.options.languageCode = "de_de";
                mc.getLanguageManager().setSelected("de_de");
                mc.options.save();
                mc.reloadResourcePacks();
                return;
            }
            if (mc.getOverlay() != null) return;
            shots = plan(new File(src));
            wait = 40;
            return;
        }
        if (mc.getOverlay() != null) return; // Ressourcen laden noch (Sprachwechsel)
        if (wait-- > 0) return;
        if (step >= shots.size() * 2) {
            MaSbw.LOG.info("Bilder fertig: {}", shots.size());
            mc.stop();
            return;
        }
        Shot s = shots.get(step / 2);
        if (step % 2 == 0) {
            mc.options.guiScale().set(s.scale());
            mc.resizeDisplay();
            mc.setScreen(s.screen().get());
            wait = 6;
        } else {
            Screenshot.grab(mc.gameDirectory, "menu-" + s.name() + "-gui" + s.scale() + ".png", mc.getMainRenderTarget(),
                    c -> MaSbw.LOG.info("Bild: {}", c.getString()));
            wait = 2;
        }
        step++;
    }

    private static List<Shot> plan(File f) {
        List<Shot> out = new ArrayList<>();
        CompoundTag data;
        try {
            data = NbtIo.readCompressed(f);
        } catch (Exception ex) {
            MaSbw.LOG.error("Keine Lagetisch-Daten in {}", f, ex);
            return out;
        }
        BlockPos table = BlockPos.ZERO;
        for (int scale : new int[]{3, 2}) {
            for (int cat = 0; cat < de.masbw.client.FobScreen.CATS.length; cat++) {
                int c = cat;
                out.add(new Shot("bauen-" + de.masbw.client.FobScreen.CATS[cat], scale, () -> {
                    de.masbw.client.FobScreen.lastTab = 0;
                    de.masbw.client.FobScreen.lastCat = c;
                    return new de.masbw.client.FobScreen(table, data, 0);
                }));
            }
            for (int tab : new int[]{1, 2, 4}) {
                int t = tab;
                out.add(new Shot("tab" + tab, scale, () -> {
                    de.masbw.client.FobScreen.lastTab = t;
                    return new de.masbw.client.FobScreen(table, data, 0);
                }));
            }
            for (String[] ws : new String[][]{{"ws_motor", "all"}, {"ws_motor", "tank"}, {"ws_hangar", "all"}})
                if (data.contains(ws[0])) out.add(new Shot(ws[0].substring(3) + "-" + ws[1], scale, () -> {
                    de.masbw.client.WorkshopScreen.lastGroup = ws[1];
                    return new de.masbw.client.WorkshopScreen(table, data.getCompound(ws[0]), 0, 0, 0);
                }));
            if (data.contains("ws_motor")) {
                // das Depot mit zwei eingelagerten Fahrzeugen und einer schon gebauten Bauliste
                CompoundTagHolder.make(data.getCompound("ws_motor"));
                out.add(new Shot("motor-depot", scale, () -> new de.masbw.client.WorkshopScreen(table, CompoundTagHolder.depot, 2, 0, 0)));
                out.add(new Shot("motor-gebaut", scale, () -> new de.masbw.client.WorkshopScreen(table, CompoundTagHolder.depot, 0, 0, 0)));
                out.add(new Shot("motor-fahrzeug", scale, () -> new de.masbw.client.WorkshopScreen(table, CompoundTagHolder.depot, 1, 0, 0)));
            }
            if (data.contains("radio"))
                out.add(new Shot("funk", scale, () -> new de.masbw.client.RadioScreen(table, data.getCompound("radio"))));
            for (de.masbw.settings.Settings.Tab st : de.masbw.settings.Settings.Tab.values())
                out.add(new Shot("einstellungen-" + st.name().toLowerCase(java.util.Locale.ROOT), scale, () -> {
                    de.masbw.client.SettingsScreen.firstTab = st;
                    return de.masbw.client.SettingsScreen.open(new TitleScreen());
                }));
            out.add(new Shot("silo", scale, () -> {
                net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
                t.putBoolean("found", true);
                t.putBoolean("loaded", false);
                t.putString("phase", "IDLE");
                t.putInt("door", 0);
                t.putInt("sx", 0);
                t.putInt("sz", 0);
                t.putInt("min", 200);
                t.putInt("max", 8000);
                t.putDouble("diesel", 4);
                t.putInt("mapX", 208);
                t.putInt("mapZ", 202);
                var sc = new de.masbw.client.SiloScreen(net.minecraft.core.BlockPos.ZERO, t);
                sc.aim(208, 202);
                return sc;
            }));
            out.add(new Shot("trupp", scale, () -> new de.masbw.client.TruppScreen(truppData())));
            out.add(new Shot("basiswahl", scale, () -> new de.masbw.client.LayoutScreen("klein")));
            out.add(new Shot("skills", scale, () -> {
                de.masbw.client.SkillScreen.sync(skillBook().save(), skillProgress());
                return new de.masbw.client.SkillScreen();
            }));
            out.add(new Shot("auftraege", scale, () -> new de.masbw.client.MissionScreen(table, data)));
            out.add(new Shot("personal", scale, () -> new de.masbw.client.PersonnelScreen(table, data)));
            out.add(new Shot("kaserne", scale, () -> new de.masbw.client.ClientHooks.BarracksScreen(table)));
        }
        return out;
    }

    /** Die Skills des Addons direkt aus den Dateien (der Fotoclient hat keinen Server, der sie schickt). */
    static de.masbw.skill.SkillDefs.Book skillBook() {
        java.util.Map<net.minecraft.resources.ResourceLocation, com.google.gson.JsonElement> files = new java.util.HashMap<>();
        for (String n : new String[]{"marksman", "survival", "leadership"})
            try (var in = Bilder.class.getClassLoader().getResourceAsStream("data/masbw/masbw_skills/" + n + ".json")) {
                files.put(de.masbw.MaSbw.id(n), com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        return de.masbw.skill.SkillDefs.parse(files);
    }

    /** Ein Spieler auf Stufe 12 mit ein paar gelernten Skills und zwei freien Punkten. */
    static net.minecraft.nbt.CompoundTag skillProgress() {
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putInt("xp", de.masbw.skill.Skills.totalFor(12) + 70);
        t.putInt("level", 12);
        t.putInt("points", 2);
        t.putInt("max", 30);
        t.putBoolean("on", true);
        t.putBoolean("freeReset", true);
        net.minecraft.nbt.CompoundTag r = new net.minecraft.nbt.CompoundTag();
        r.putInt("masbw:treffsicher", 5);
        r.putInt("masbw:zombiejaeger", 2);
        r.putInt("masbw:zaeh", 2);
        r.putInt("masbw:ausbilder", 1);
        t.put("ranks", r);
        return t;
    }

    /** Menüdaten für die Depot-Fotos, aus denen der echten Halle gemacht. */
    static final class CompoundTagHolder {
        static net.minecraft.nbt.CompoundTag depot;

        static void make(net.minecraft.nbt.CompoundTag ws) {
            depot = ws.copy();
            var build = depot.getList("build", 10);
            var dep = new net.minecraft.nbt.ListTag();
            for (int i = 0; i < Math.min(2, build.size()); i++) {
                var b = build.getCompound(i);
                b.putString("have", i == 0 ? "STORED" : "OUT");
                var e = new net.minecraft.nbt.CompoundTag();
                e.putString("type", b.getString("type"));
                e.putInt("idx", i);
                e.putFloat("health", b.getFloat("hull") * (i == 0 ? 0.62f : 1f));
                e.putFloat("max", b.getFloat("hull"));
                e.putInt("energy", b.getInt("energy") / 2);
                e.putInt("maxEnergy", b.getInt("energy"));
                e.putLong("when", 0);
                for (String k : new String[]{"len", "wid", "hgt", "rotor"}) e.putFloat(k, b.getFloat(k));
                var kits = new net.minecraft.nbt.ListTag();
                kits.add(net.minecraft.nbt.StringTag.valueOf("applique"));
                e.put("kits", kits);
                if (i == 0) dep.add(e);
            }
            depot.put("depot", dep);
            // der Reiter Fahrzeuge: ein Panzer auf seinem Platz mit allen Nachrüstsätzen (Zeilen dürfen nicht überlappen)
            if (!build.isEmpty()) {
                var v = new net.minecraft.nbt.CompoundTag();
                v.putString("where", "spot");
                v.putInt("eid", -1);
                v.putString("type", build.getCompound(0).getString("type"));
                v.putInt("bay", 1);
                v.putInt("kind", 1);
                v.putFloat("health", 450);
                var st = new net.minecraft.nbt.CompoundTag();
                st.putFloat("hull", 450);
                st.putFloat("armor", 1);
                st.putInt("energy", 20000000);
                st.putBoolean("decoy", true);
                v.put("stats", st);
                var kits = new net.minecraft.nbt.ListTag();
                Object[][] ks = {{"applique", false, new Object[]{"minecraft:iron_ingot", 24, "minecraft:iron_block", 3}},
                        {"era", false, new Object[]{"minecraft:iron_ingot", 16, "minecraft:tnt", 8, "minecraft:redstone", 8}},
                        {"smoke", true, new Object[]{"minecraft:iron_ingot", 8}},
                        {"field_repair", false, new Object[]{"minecraft:iron_ingot", 8, "minecraft:anvil", 1, "minecraft:redstone", 16}},
                        {"battery", false, new Object[]{"minecraft:redstone_block", 2, "minecraft:copper_ingot", 16}}};
                for (Object[] k : ks) {
                    var kt = new net.minecraft.nbt.CompoundTag();
                    kt.putString("id", (String) k[0]);
                    kt.putBoolean("has", (Boolean) k[1]);
                    var cost = new net.minecraft.nbt.ListTag();
                    Object[] c = (Object[]) k[2];
                    for (int j = 0; j < c.length; j += 2) {
                        var ct = new net.minecraft.nbt.CompoundTag();
                        var items = new net.minecraft.nbt.ListTag();
                        items.add(net.minecraft.nbt.StringTag.valueOf((String) c[j]));
                        ct.put("items", items);
                        ct.putInt("n", (Integer) c[j + 1]);
                        cost.add(ct);
                    }
                    kt.put("cost", cost);
                    kits.add(kt);
                }
                v.put("kits", kits);
                var veh = new net.minecraft.nbt.ListTag();
                veh.add(v);
                depot.put("veh", veh);
            }
        }
    }

    /** Ein Trupp für das Foto des Truppenmenüs. */
    static net.minecraft.nbt.CompoundTag truppData() {
        var t = new net.minecraft.nbt.CompoundTag();
        var l = new net.minecraft.nbt.ListTag();
        Object[][] men = {{"Feldwebel Krämer", 4, 0, 160, 31f, 36f, "FOLLOW", false, true, 3},
                {"Unteroffizier Brandt", 3, 2, 92, 22f, 32f, "RIDE", false, true, 12},
                {"Gefreiter Yilmaz", 1, 1, 18, 9f, 24f, "HOLD", true, true, 25},
                {"Soldat Weber", 0, 3, 4, 20f, 20f, "FOLLOW", false, false, 40}};
        for (Object[] m : men) {
            var e = new net.minecraft.nbt.CompoundTag();
            e.putString("id", java.util.UUID.nameUUIDFromBytes(((String) m[0]).getBytes()).toString());
            e.putString("name", net.minecraft.network.chat.Component.Serializer.toJson(net.minecraft.network.chat.Component.literal((String) m[0])));
            int rank = (int) m[1];
            e.putInt("rank", rank);
            e.putInt("role", (int) m[2]);
            e.putInt("xp", (int) m[3]);
            e.putInt("xpFrom", de.masbw.entity.SoldierEntity.RANK_XP[rank]);
            e.putInt("xpTo", rank + 1 < de.masbw.entity.SoldierEntity.RANK_XP.length ? de.masbw.entity.SoldierEntity.RANK_XP[rank + 1] : -1);
            e.putInt("kills", (int) m[3] / 3);
            e.putFloat("health", (float) m[4]);
            e.putFloat("max", (float) m[5]);
            e.putInt("armor", 12);
            e.put("weapon", new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CROSSBOW).save(new net.minecraft.nbt.CompoundTag()));
            e.putString("order", (String) m[6]);
            if ("RIDE".equals(m[6])) e.putString("vehicle", net.minecraft.network.chat.Component.Serializer.toJson(net.minecraft.network.chat.Component.literal("Bradley")));
            e.putBoolean("holdFire", (boolean) m[7]);
            e.putBoolean("inTrupp", (boolean) m[8]);
            e.putInt("dist", (int) m[9]);
            l.add(e);
        }
        t.put("soldiers", l);
        return t;
    }
}
