import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class RunTests {
    private static Path resolveExamplesDir() {
        Path cwd = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path direct = cwd.resolve("examples");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path parent = cwd.getParent();
        if (parent != null && Files.isDirectory(parent.resolve("examples"))) {
            return parent.resolve("examples").normalize();
        }
        return direct;
    }

    private static final Path EXAMPLES = resolveExamplesDir();

    record Result(String name, boolean pass, String detail) {}

    public static void main(String[] args) throws Exception {
        Main.headless = true;
        if (!Files.isDirectory(EXAMPLES)) {
            System.err.println("Missing directory: " + EXAMPLES);
            System.exit(1);
        }
        List<Result> results = new ArrayList<>();
        try (Stream<Path> paths = Files.list(EXAMPLES)) {
            paths.filter(p -> p.toString().endsWith(".dsl"))
                    .filter(p -> !p.getFileName().toString().startsWith("manual_"))
                    .sorted()
                    .forEach(p -> {
                        for (HeadlessRun.Engine engine : HeadlessRun.Engine.values()) {
                            results.add(runOne(p, engine));
                        }
                    });
        }
        // The grammar file itself must stay LL(1).
        try {
            GrammarAnalyzer grammar = GrammarAnalyzer.analyzeFile(GrammarAnalyzer.locateGrammar());
            results.add(new Result(String.format("%-28s %s", "grammar/DSL.ebnf", "[LL(1) check]"),
                    grammar.isLL1(), grammar.summary()));
        } catch (Exception e) {
            results.add(new Result("grammar/DSL.ebnf [LL(1) check]", false, e.toString()));
        }
        int passed = 0;
        for (Result r : results) {
            if (r.pass()) {
                passed++;
                System.out.println("PASS " + r.name());
            } else {
                System.out.println("FAIL " + r.name());
                System.out.println(r.detail());
            }
        }
        System.out.println(passed + "/" + results.size() + " tests passed");
        if (passed != results.size()) {
            System.exit(1);
        }
    }

    private static Result runOne(Path dslFile, HeadlessRun.Engine engine) {
        String name = String.format("%-28s %s", dslFile.getFileName(),
                engine == HeadlessRun.Engine.VM ? "[bytecode VM]" : "[interpreter]");
        try {
            Path expectedFile = Path.of(dslFile.toString().replace(".dsl", ".expected"));
            if (!Files.exists(expectedFile)) {
                return new Result(name, false, "Missing expected file: " + expectedFile);
            }
            String expected = Files.readString(expectedFile).replace("\r\n", "\n").trim();
            String code = Files.readString(dslFile);

            Path stdinFile = Path.of(dslFile.toString().replace(".dsl", ".stdin"));
            byte[] stdinBytes = Files.exists(stdinFile)
                    ? Files.readAllBytes(stdinFile)
                    : new byte[0];

            PrintStream oldOut = System.out;
            java.io.InputStream oldIn = System.in;
            ByteArrayOutputStream capture = new ByteArrayOutputStream();
            try {
                System.setOut(new PrintStream(capture, true, StandardCharsets.UTF_8));
                System.setIn(new ByteArrayInputStream(stdinBytes));
                try {
                    HeadlessRun.runSource(code, engine);
                } catch (CompileError | ExecutionCancelled e) {
                    throw e;
                } catch (RuntimeException e) {
                    // Runtime errors are part of the expected output for error-* tests.
                    System.out.println(e.getMessage());
                }
            } catch (CompileError e) {
                // Programs with mistakes: the expected output is the error list.
                System.out.println(e.getMessage());
            } finally {
                System.setOut(oldOut);
                System.setIn(oldIn);
            }
            String actual = capture.toString(StandardCharsets.UTF_8).replace("\r\n", "\n").trim();
            if (actual.equals(expected)) {
                return new Result(name, true, "");
            }
            return new Result(name, false, "Expected:\n" + expected + "\n---\nActual:\n" + actual);
        } catch (Exception ex) {
            return new Result(name, false, ex.toString());
        }
    }
}
