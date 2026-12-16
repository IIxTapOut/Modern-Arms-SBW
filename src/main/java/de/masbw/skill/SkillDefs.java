package de.masbw.skill;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.masbw.MaSbw;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Die Äste und Skills, aus Datenpaketen gelesen ({@code data/<namespace>/masbw_skills/*.json}). Eine Datei ist entweder ein
 * Ast mit seinen Skills ({@code "name"}, {@code "icon"}, {@code "color"}, {@code "order"}, {@code "skills": [...]}) oder
 * erweitert einen vorhandenen Ast ({@code "tree": "masbw:survival"}, {@code "skills": [...]}). So lassen sich Skills
 * und ganze Äste jederzeit dazulegen, auch in einer Welt, in der schon gelevelt wird: Der Fortschritt eines Spielers
 * speichert nur Skill-Namen und Ränge.
 *
 * <p>Ein Skill: {@code id}, {@code name}, {@code description} (Übersetzungsschlüssel oder Klartext), {@code icon}
 * (Gegenstand), {@code row}/{@code col} (Platz im Ast, Zeile 0 oben), {@code max} (Ränge), {@code cost} (Punkte je
 * Rang), {@code level} (ab Stufe), {@code requires} (Skills mit mindestens Rang 1) und {@code effects}: je
 * {@code {"stat": "gun_damage", "per_rank": 0.03, "show": "percent"}} oder
 * {@code {"attribute": "minecraft:generic.max_health", "per_rank": 2, "operation": "add", "show": "hearts"}}.
 */
public final class SkillDefs extends SimpleJsonResourceReloadListener {
    public static final String FOLDER = "masbw_skills";

    public record Effect(String stat, String attribute, String operation, double perRank, String show) {
        public double at(int rank) {
            return perRank * rank;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("stat", stat);
            t.putString("attr", attribute);
            t.putString("op", operation);
            t.putDouble("per", perRank);
            t.putString("show", show);
            return t;
        }

        static Effect load(CompoundTag t) {
            return new Effect(t.getString("stat"), t.getString("attr"), t.getString("op"), t.getDouble("per"), t.getString("show"));
        }
    }

    public record Skill(String id, String tree, String name, String description, String icon, int row, int col, int max,
                       int cost, int level, List<String> requires, List<Effect> effects) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("id", id);
            t.putString("tree", tree);
            t.putString("name", name);
            t.putString("desc", description);
            t.putString("icon", icon);
            t.putInt("row", row);
            t.putInt("col", col);
            t.putInt("max", max);
            t.putInt("cost", cost);
            t.putInt("level", level);
            ListTag req = new ListTag();
            for (String r : requires) req.add(StringTag.valueOf(r));
            t.put("req", req);
            ListTag ef = new ListTag();
            for (Effect e : effects) ef.add(e.save());
            t.put("eff", ef);
            return t;
        }

        static Skill load(CompoundTag t) {
            List<String> req = new ArrayList<>();
            for (Tag x : t.getList("req", Tag.TAG_STRING)) req.add(x.getAsString());
            List<Effect> ef = new ArrayList<>();
            for (Tag x : t.getList("eff", Tag.TAG_COMPOUND)) ef.add(Effect.load((CompoundTag) x));
            return new Skill(t.getString("id"), t.getString("tree"), t.getString("name"), t.getString("desc"), t.getString("icon"),
                    t.getInt("row"), t.getInt("col"), t.getInt("max"), t.getInt("cost"), t.getInt("level"), req, ef);
        }
    }

    public record Tree(String id, String name, String icon, int color, int order) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("id", id);
            t.putString("name", name);
            t.putString("icon", icon);
            t.putInt("color", color);
            t.putInt("order", order);
            return t;
        }

        static Tree load(CompoundTag t) {
            return new Tree(t.getString("id"), t.getString("name"), t.getString("icon"), t.getInt("color"), t.getInt("order"));
        }
    }

    /** Ein vollständiger Satz: Äste in ihrer Reihenfolge, Skills nach Namen. */
    public record Book(List<Tree> trees, Map<String, Skill> skills) {
        public static final Book EMPTY = new Book(List.of(), Map.of());

        public List<Skill> of(String tree) {
            List<Skill> out = new ArrayList<>();
            for (Skill s : skills.values()) if (s.tree().equals(tree)) out.add(s);
            return out;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            ListTag tr = new ListTag();
            for (Tree x : trees) tr.add(x.save());
            t.put("trees", tr);
            ListTag sk = new ListTag();
            for (Skill s : skills.values()) sk.add(s.save());
            t.put("skills", sk);
            return t;
        }

        public static Book load(CompoundTag t) {
            List<Tree> trees = new ArrayList<>();
            for (Tag x : t.getList("trees", Tag.TAG_COMPOUND)) trees.add(Tree.load((CompoundTag) x));
            Map<String, Skill> skills = new LinkedHashMap<>();
            for (Tag x : t.getList("skills", Tag.TAG_COMPOUND)) {
                Skill s = Skill.load((CompoundTag) x);
                skills.put(s.id(), s);
            }
            return new Book(trees, skills);
        }
    }

    /** Der Satz des Servers (nach jedem Laden der Datenpakete). */
    private static volatile Book book = Book.EMPTY;

    public static Book book() {
        return book;
    }

    public SkillDefs() {
        super(new com.google.gson.Gson(), FOLDER);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller pf) {
        book = parse(files);
        MaSbw.LOG.info("Skills geladen: {} Äste, {} Skills", book.trees().size(), book.skills().size());
        Skills.afterReload();
    }

    /** Liest alle Dateien: erst die Äste, dann die Erweiterungen. Fehlerhafte Einträge werden übersprungen und gemeldet. */
    public static Book parse(Map<ResourceLocation, JsonElement> files) {
        Map<String, Tree> trees = new LinkedHashMap<>();
        Map<String, Skill> skills = new LinkedHashMap<>();
        List<Map.Entry<ResourceLocation, JsonElement>> order = new ArrayList<>(files.entrySet());
        order.sort(Comparator.comparing(en -> en.getKey().toString()));
        for (int pass = 0; pass < 2; pass++) {
            for (var en : order) {
                try {
                    JsonObject o = en.getValue().getAsJsonObject();
                    boolean extension = o.has("tree");
                    if ((pass == 0) == extension) continue;
                    String tree;
                    if (extension) {
                        tree = GsonHelper.getAsString(o, "tree");
                    } else {
                        tree = en.getKey().toString();
                        trees.put(tree, new Tree(tree, GsonHelper.getAsString(o, "name", tree), GsonHelper.getAsString(o, "icon", "minecraft:book"),
                                color(GsonHelper.getAsString(o, "color", "#C8A040")), GsonHelper.getAsInt(o, "order", 100)));
                    }
                    if (!trees.containsKey(tree)) {
                        MaSbw.LOG.warn("Skills {}: Ast {} gibt es nicht", en.getKey(), tree);
                        continue;
                    }
                    for (JsonElement el : GsonHelper.getAsJsonArray(o, "skills", new JsonArray())) {
                        Skill s = skill(el.getAsJsonObject(), tree, en.getKey().getNamespace());
                        skills.put(s.id(), s);
                    }
                } catch (Exception ex) {
                    MaSbw.LOG.warn("Skills {}: {}", en.getKey(), ex.toString());
                }
            }
        }
        List<Tree> list = new ArrayList<>(trees.values());
        list.sort(Comparator.comparingInt(Tree::order).thenComparing(Tree::id));
        return new Book(Collections.unmodifiableList(list), Collections.unmodifiableMap(skills));
    }

    private static Skill skill(JsonObject o, String tree, String ns) {
        String id = GsonHelper.getAsString(o, "id");
        if (!id.contains(":")) id = ns + ":" + id;
        List<String> req = new ArrayList<>();
        for (JsonElement r : GsonHelper.getAsJsonArray(o, "requires", new JsonArray())) {
            String x = r.getAsString();
            req.add(x.contains(":") ? x : ns + ":" + x);
        }
        List<Effect> ef = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(o, "effects", new JsonArray())) {
            JsonObject eo = e.getAsJsonObject();
            ef.add(new Effect(GsonHelper.getAsString(eo, "stat", ""), GsonHelper.getAsString(eo, "attribute", ""),
                    GsonHelper.getAsString(eo, "operation", "add"), GsonHelper.getAsDouble(eo, "per_rank", 0),
                    GsonHelper.getAsString(eo, "show", "flat")));
        }
        return new Skill(id, tree, GsonHelper.getAsString(o, "name", id), GsonHelper.getAsString(o, "description", ""),
                GsonHelper.getAsString(o, "icon", "minecraft:book"), GsonHelper.getAsInt(o, "row", 0), GsonHelper.getAsInt(o, "col", 0),
                Math.max(1, GsonHelper.getAsInt(o, "max", 1)), Math.max(1, GsonHelper.getAsInt(o, "cost", 1)),
                GsonHelper.getAsInt(o, "level", 0), req, ef);
    }

    private static int color(String s) {
        try {
            return Integer.parseInt(s.replace("#", ""), 16);
        } catch (NumberFormatException e) {
            return 0xC8A040;
        }
    }
}
