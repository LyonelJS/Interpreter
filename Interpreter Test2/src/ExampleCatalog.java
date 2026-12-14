import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** The sample programs in {@code examples/}: grouped, titled and described from their first comment lines. */
public final class ExampleCatalog {
    private ExampleCatalog() {}

    public static final String[] GROUP_ORDER = {
            "Course handout", "Language features", "Algorithms", "Error handling", "Other"};

    /** One sample program. */
    public record Example(String file, String group, String title, String description, String code, boolean needsInput) {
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
        try (Stream<Path> paths = Files.list(dir)) {
            for (Path p : paths.filter(p -> p.toString().endsWith(".dsl")).sorted().toList()) {
                try {
                    result.add(describe(p));
                } catch (IOException ignored) {
                    // an unreadable file is simply left out of the list
                }
            }
        } catch (IOException ignored) {
            // no list: the dialog says no examples were found
        }
        return result;
    }

    private static Example describe(Path p) throws IOException {
        String file = p.getFileName().toString();
        String code = Files.readString(p, StandardCharsets.UTF_8).replace("\r\n", "\n");
        boolean needsInput = code.contains("input(");
        String base = file.substring(0, file.length() - ".dsl".length());

        if (HANDOUT.containsKey(file)) {
            String[] info = HANDOUT.get(file);
            return new Example(file, "Course handout", info[0], info[1], code, needsInput);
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
        return new Example(file, group, titleCase(name), firstComment(code, file), code, needsInput);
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
