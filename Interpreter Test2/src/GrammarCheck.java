import java.nio.file.Path;

/**
 * Command line: checks that grammar/DSL.ebnf is LL(1).
 * Usage: java GrammarCheck [path/to/DSL.ebnf] [--sets]
 * Prints the summary; with --sets also the FIRST and FOLLOW set of every rule.
 * Exits with code 1 when the grammar has conflicts.
 */
public class GrammarCheck {
    public static void main(String[] args) throws Exception {
        Path file = GrammarAnalyzer.locateGrammar();
        boolean sets = false;
        for (String a : args) {
            if (a.equals("--sets")) sets = true;
            else file = Path.of(a);
        }
        GrammarAnalyzer g = GrammarAnalyzer.analyzeFile(file);
        System.out.println("Grammar file: " + file);
        System.out.print(g.summary().replace(GrammarAnalyzer.EPSILON, "(empty)"));
        if (sets) {
            System.out.println();
            System.out.printf("%-16s %-8s %-60s %s%n", "Rule", "Nullable", "FIRST", "FOLLOW");
            for (String nt : g.ruleNames()) {
                System.out.printf("%-16s %-8s %-60s %s%n", nt, g.isNullable(nt) ? "yes" : "",
                        String.join(" ", g.first(nt)).replace(GrammarAnalyzer.EPSILON, "(empty)"),
                        String.join(" ", g.follow(nt)));
            }
        }
        if (!g.isLL1()) {
            System.exit(1);
        }
    }
}
