import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The sample programs in {@code examples/}: grouped, titled and described from their first comment lines.
 * A subfolder such as {@code examples/indonesian/} holds the same programs written for another grammar
 * ({@code grammar/variants/indonesian.ebnf}); its files are named {@code <program>-indonesian.dsl} and
 * are listed in their own group, "Indonesian grammar".
 */
public final class ExampleCatalog {
    private ExampleCatalog() {}

    public static final String[] GROUP_ORDER = {
            "Course handout", "Language features", "Algorithms", "Error handling", "Other"};

    /** One sample program. */
    /**
     * One sample program. {@code file} is relative to {@code examples/}; {@code grammar} is the name of the
     * grammar variant it is written for (the subfolder name), or null for the standard grammar.
     */
    public record Example(String file, String group, String title, String description, String code,
                          boolean needsInput, String grammar) {
        @Override
        public String toString() {
            return title;
        }
    }

    /** Descriptions for the course handout programs, which have no comment of their own. */
    static final Map<String, String[]> HANDOUT = new LinkedHashMap<>();
    static {
        HANDOUT.put("lists.dsl", new String[]{"Lists and arithmetic",
                "Arithmetic, list slicing, append / remove / size / pop, changing an element, and a nested list (matrix)."});
        HANDOUT.put("loops.dsl", new String[]{"Loops",
                "for x in list, the counted for i = 1, 5, and a while loop that reads a list by index."});
        HANDOUT.put("accumulator.dsl", new String[]{"Accumulator class",
                "A class with init and methods, used in a while loop until it reaches its limit."});
        HANDOUT.put("grocery.dsl", new String[]{"Grocery list app",
                "An interactive menu with input(): add, show and remove items. Type your answers in the console."});
        HANDOUT.put("membership.dsl", new String[]{"The in operator",
                "Checking whether a value is in a list, inside if, while and print."});
        HANDOUT.put("strings.dsl", new String[]{"Escape sequences",
                "Text with \\n (new line), \\t (tab) and \\\" (a quote inside text)."});
    }

    // ------------------------------------------------------------------ reading the folder

    public static List<Example> read(Path dir) {
        List<Example> result = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            return result;
        }
        result.addAll(readFolder(dir, null));
        try (Stream<Path> dirs = Files.list(dir)) {
            for (Path sub : dirs.filter(Files::isDirectory).sorted().toList()) {
                result.addAll(readFolder(sub, sub.getFileName().toString()));
            }
        } catch (IOException ignored) {
            // no subfolders: only the standard examples are listed
        }
        return result;
    }

    /** The groups in display order: the standard ones first, then one group per grammar variant. */
    public static List<String> groups(List<Example> examples) {
        List<String> order = new ArrayList<>(List.of(GROUP_ORDER));
        for (Example e : examples) {
            if (!order.contains(e.group())) {
                order.add(e.group());
            }
        }
        return order;
    }

    private static List<Example> readFolder(Path folder, String grammar) {
        List<Example> result = new ArrayList<>();
        try (Stream<Path> paths = Files.list(folder)) {
            for (Path p : paths.filter(p -> p.toString().endsWith(".dsl")).sorted().toList()) {
                try {
                    result.add(describe(p, grammar));
                } catch (IOException ignored) {
                    // an unreadable file is simply left out of the list
                }
            }
        } catch (IOException ignored) {
            // no list: the dialog says no examples were found
        }
        if (grammar != null) {
            // same order as the standard list: handout, features, algorithms, errors, other
            result.sort(java.util.Comparator.comparingInt(ExampleCatalog::rank));
        }
        return result;
    }

    private static int rank(Example e) {
        String name = e.file().substring(e.file().indexOf('/') + 1);
        name = name.replace("-" + e.grammar() + ".dsl", ".dsl");
        if (HANDOUT.containsKey(name)) return 0;
        if (name.startsWith("demo-")) return 1;
        if (name.startsWith("algo-")) return 2;
        if (name.startsWith("error-")) return 3;
        return 4;
    }

    private static Example describe(Path p, String grammar) throws IOException {
        String file = p.getFileName().toString();
        String code = Files.readString(p, StandardCharsets.UTF_8).replace("\r\n", "\n");
        boolean needsInput = code.contains("input(");
        String base = file.substring(0, file.length() - ".dsl".length());
        if (grammar != null) {
            // examples/indonesian/demo-basics-indonesian.dsl: same title as demo-basics.dsl, own group
            String suffix = "-" + grammar;
            String plain = base.endsWith(suffix) ? base.substring(0, base.length() - suffix.length()) : base;
            Example original = describeStandard(plain + ".dsl", plain, code, needsInput);
            return new Example(grammar + "/" + file, Character.toUpperCase(grammar.charAt(0)) + grammar.substring(1) + " grammar", original.title(),
                    firstComment(code, file), code, needsInput, grammar);
        }
        return describeStandard(file, base, code, needsInput);
    }

    private static Example describeStandard(String file, String base, String code, boolean needsInput) {
        if (HANDOUT.containsKey(file)) {
            String[] info = HANDOUT.get(file);
            return new Example(file, "Course handout", info[0], info[1], code, needsInput, null);
        }
        String group;
        String name;
        if (base.startsWith("demo-")) {
            group = "Language features";
            name = base.substring(5);
        } else if (base.startsWith("algo-")) {
            group = "Algorithms";
            name = base.substring(5);
        } else if (base.startsWith("error-")) {
            group = "Error handling";
            name = base.substring(6) + " errors";
        } else {
            group = "Other";
            name = base.replace("manual_", "");
        }
        return new Example(file, group, titleCase(name), firstComment(code, file), code, needsInput, null);
    }

    /** The comment lines at the top of the file, without "name.dsl - ". */
    private static String firstComment(String code, String file) {
        StringBuilder sb = new StringBuilder();
        for (String line : code.split("\n")) {
            String t = line.trim();
            if (!t.startsWith("//")) {
                break;
            }
            t = t.substring(2).trim();
            if (t.startsWith(file)) {
                t = t.substring(file.length()).replaceFirst("^\\s*[-–—:]\\s*", "");
            }
            if (!t.isEmpty()) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(t);
            }
        }
        String text = sb.toString();
        if (text.isEmpty()) {
            return "A sample program.";
        }
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String titleCase(String name) {
        String[] words = name.replace('_', ' ').replace('-', ' ').split(" ");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }
}
