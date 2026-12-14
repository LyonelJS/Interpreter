import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Speed test (empirical complexity check).
 *
 * <p>Part 1 times the lexer and the parser on generated programs from 1,000 to 100,000 lines.
 * If both are linear, O(n), the time per token stays about the same as the input grows.
 *
 * <p>Part 2 runs a few compute-heavy programs on both engines (tree-walking interpreter
 * and bytecode VM) and compares their times.
 *
 * <p>Usage: java Benchmark [--quick] [--csv results.csv]
 */
public class Benchmark {

    private static final int[] SIZES = {1_000, 2_000, 5_000, 10_000, 20_000, 50_000, 100_000};

    /** About 25 lines of realistic code; {@code k} keeps every name unique. */
    private static String block(int k) {
        return """
                // block K
                def f_K(a, b)
                    total = 0
                    for i = 1, 10
                        if i % 2 == 0 and a > 0
                            total += a * i
                        else
                            total -= b
                    return total

                class Counter_K
                    value = 0
                    def init(start)
                        value = start
                    def grow(n)
                        value = value + n
                        return value

                items_K = [1, 2, 3, 4, 5, "six", [7, 8]]
                counter_K = Counter_K(K)
                result_K = f_K(K, 2) + counter_K.grow(3)
                while result_K > 100 or result_K < -100
                    result_K = result_K / 2
                if 3 in items_K[1:4]
                    print "block K: " + result_K
                """.replace("K", Integer.toString(k));
    }

    /** A valid program of about {@code lines} lines. */
    public static String generateProgram(int lines) {
        StringBuilder sb = new StringBuilder();
        int k = 0;
        int count = 0;
        while (count < lines) {
            String b = block(k++);
            sb.append(b);
            count += b.split("\n", -1).length - 1;
        }
        return sb.toString();
    }

    /** Fastest run: the one least disturbed by garbage collection and other programs. */
    private static double best(double[] values) {
        double[] copy = values.clone();
        Arrays.sort(copy);
        return copy[0];
    }

    public static void main(String[] args) throws Exception {
        boolean quick = false;
        Path csv = null;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--quick")) quick = true;
            if (args[i].equals("--csv") && i + 1 < args.length) csv = Path.of(args[++i]);
        }
        Main.headless = true;
        int runs = quick ? 3 : 9;
        List<String> csvLines = new ArrayList<>();
        csvLines.add("lines,tokens,lex_ms,parse_ms,total_ms,ns_per_token");

        System.out.println("Part 1: lexer and parser time vs. program size (fastest of " + runs + " runs)");
        System.out.println();
        // Warm up the JIT compiler so the first sizes are not measured cold.
        String warm = generateProgram(20_000);
        for (int i = 0; i < (quick ? 3 : 8); i++) {
            new Parser(new Lexer(warm)).parse();
        }
        System.out.printf("%10s %10s %10s %10s %10s %14s%n", "lines", "tokens", "lex ms", "parse ms", "total ms", "ns per token");
        for (int size : SIZES) {
            String program = generateProgram(size);
            int lines = program.split("\n", -1).length - 1;
            double[] lex = new double[runs];
            double[] parse = new double[runs];
            int tokenCount = 0;
            for (int r = 0; r < runs; r++) {
                System.gc();
                long t0 = System.nanoTime();
                Lexer lexer = new Lexer(program);
                List<Token> tokens = lexer.tokenize();
                long t1 = System.nanoTime();
                new Parser(tokens).parse();
                long t2 = System.nanoTime();
                lex[r] = (t1 - t0) / 1e6;
                parse[r] = (t2 - t1) / 1e6;
                tokenCount = tokens.size();
            }
            double lexMs = best(lex);
            double parseMs = best(parse);
            double total = lexMs + parseMs;
            double nsPerToken = total * 1e6 / tokenCount;
            System.out.printf("%10d %10d %10.2f %10.2f %10.2f %14.1f%n", lines, tokenCount, lexMs, parseMs, total, nsPerToken);
            csvLines.add(String.format(java.util.Locale.ROOT, "%d,%d,%.3f,%.3f,%.3f,%.1f",
                    lines, tokenCount, lexMs, parseMs, total, nsPerToken));
        }

        System.out.println();
        System.out.println("Part 2: tree-walking interpreter vs. bytecode VM (fastest of " + runs + " runs)");
        System.out.println();
        String[][] programs = {
                {"fib(22), recursive calls", """
                        def fib(n)
                            if n < 2
                                return n
                            return fib(n - 1) + fib(n - 2)
                        print fib(22)
                        """},
                {"loop, 300k additions", """
                        total = 0
                        i = 0
                        while i < 300000
                            total += i % 7
                            i += 1
                        print total
                        """},
                {"lists, 50k appends + reads", """
                        values = []
                        for i = 1, 50000
                            values.append(i * 2)
                        sum = 0
                        for v in values
                            if v % 3 == 0
                                sum += v
                        print sum
                        """},
                {"objects, 50k method calls", """
                        class Acc
                            total = 0
                            def add(n)
                                total = total + n
                        a = Acc()
                        for i = 1, 50000
                            a.add(i)
                        print a.total
                        """},
        };
        csvLines.add("");
        csvLines.add("program,interpreter_ms,vm_ms,speedup");
        System.out.printf("%-30s %16s %12s %10s%n", "program", "interpreter ms", "VM ms", "speed-up");
        for (String[] p : programs) {
            ASTNode ast = Parser.parseSource(p[1]);
            double[] interp = new double[runs];
            double[] vm = new double[runs];
            PrintStream out = System.out;
            try {
                System.setOut(new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
                for (int w = 0; w < (quick ? 2 : 6); w++) {
                    new Interpreter().run(ast);
                    new VM().run(ast);
                }
                for (int r = 0; r < runs; r++) {
                    System.gc();
                    long t0 = System.nanoTime();
                    new Interpreter().run(ast);
                    long t1 = System.nanoTime();
                    new VM().run(ast);
                    long t2 = System.nanoTime();
                    interp[r] = (t1 - t0) / 1e6;
                    vm[r] = (t2 - t1) / 1e6;
                }
            } finally {
                System.setOut(out);
            }
            double i = best(interp);
            double v = best(vm);
            System.out.printf("%-30s %16.1f %12.1f %9.2fx%n", p[0], i, v, i / v);
            csvLines.add(String.format(java.util.Locale.ROOT, "%s,%.2f,%.2f,%.2f", p[0], i, v, i / v));
        }
        if (csv != null) {
            Files.write(csv, csvLines, StandardCharsets.UTF_8);
            System.out.println();
            System.out.println("Saved " + csv);
        }
    }
}
