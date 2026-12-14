import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads the EBNF grammar ({@code grammar/DSL.ebnf}), converts it to plain BNF,
 * computes FIRST and FOLLOW sets, builds the LL(1) parse table and lists any conflicts.
 *
 * <p>EBNF to BNF: each {@code [ x ]} becomes a new rule {@code A -> x | ε},
 * each {@code { x }} becomes {@code A -> x A | ε} (right recursion, so no left recursion),
 * and each {@code ( a | b )} becomes {@code A -> a | b}.
 *
 * <p>A grammar is LL(1) when every cell of the table holds at most one production, that is,
 * for every rule A -> α | β: FIRST(α) and FIRST(β) do not overlap, and if β can be empty,
 * FIRST(α) and FOLLOW(A) do not overlap.
 */
public class GrammarAnalyzer {
    public static final String EPSILON = "ε";
    public static final String END = "$";

    /** One BNF production: {@code head -> body} (an empty body means ε). */
    public record Production(int number, String head, List<String> body, String origin) {
        public String bodyText() {
            return body.isEmpty() ? EPSILON : String.join(" ", body);
        }

        @Override
        public String toString() {
            return head + " -> " + bodyText();
        }
    }

    /** Two or more productions in one table cell. */
    public record Conflict(String nonterminal, String terminal, List<Production> productions) {
        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder("Conflict in " + nonterminal + " on " + terminal + ": ");
            for (int i = 0; i < productions.size(); i++) {
                if (i > 0) sb.append("  vs  ");
                sb.append("(").append(productions.get(i).number()).append(") ").append(productions.get(i));
            }
            return sb.toString();
        }
    }

    private final String source;
    private final List<String> ruleNames = new ArrayList<>();       // rules written in the EBNF, in order
    private final Map<String, List<List<String>>> rules = new LinkedHashMap<>();
    private final Set<String> terminals = new LinkedHashSet<>();
    private final List<Production> productions = new ArrayList<>();
    private final Map<String, String> helperOrigin = new LinkedHashMap<>();
    private final Set<String> nullable = new LinkedHashSet<>();
    private final Map<String, Set<String>> first = new LinkedHashMap<>();
    private final Map<String, Set<String>> follow = new LinkedHashMap<>();
    private final Map<String, Map<String, List<Production>>> table = new LinkedHashMap<>();
    private final List<Conflict> conflicts = new ArrayList<>();
    private final List<String> leftRecursive = new ArrayList<>();
    private String start;

    // ------------------------------------------------------------------ public API

    public static GrammarAnalyzer analyzeFile(Path file) throws IOException {
        return new GrammarAnalyzer(Files.readString(file, StandardCharsets.UTF_8));
    }

    /** Finds grammar/DSL.ebnf from the usual places the app is started from. */
    public static Path locateGrammar() {
        Path cwd = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        List<Path> candidates = List.of(
                cwd.resolve("grammar").resolve("DSL.ebnf"),
                cwd.resolve("Interpreter Test2").resolve("grammar").resolve("DSL.ebnf"),
                cwd.resolveSibling("grammar").resolve("DSL.ebnf"));
        for (Path p : candidates) {
            if (Files.isRegularFile(p)) {
                return p;
            }
        }
        return candidates.get(0);
    }

    public GrammarAnalyzer(String ebnf) {
        this.source = ebnf;
        new EbnfReader(ebnf).readAll();
        checkUndefined();
        buildProductions();
        computeNullable();
        computeFirst();
        computeFollow();
        buildTable();
        findLeftRecursion();
    }

    public String source() { return source; }
    public String startSymbol() { return start; }
    public List<String> ruleNames() { return ruleNames; }
    public List<String> nonterminals() { return new ArrayList<>(rules.keySet()); }
    public Set<String> terminals() { return terminals; }
    public List<Production> productions() { return productions; }
    public Set<String> first(String symbol) { return first.getOrDefault(symbol, Set.of()); }
    public Set<String> follow(String nonterminal) { return follow.getOrDefault(nonterminal, Set.of()); }
    public boolean isNullable(String nonterminal) { return nullable.contains(nonterminal); }
    public List<Conflict> conflicts() { return conflicts; }
    public List<String> leftRecursive() { return leftRecursive; }
    public boolean isLL1() { return conflicts.isEmpty() && leftRecursive.isEmpty(); }

    /** The rule a generated helper (like {@code term_rep1}) was made from, or null for a written rule. */
    public String helperOrigin(String nonterminal) { return helperOrigin.get(nonterminal); }

    /** Terminals a cell can be indexed by: every terminal plus end of input. */
    public List<String> tableColumns() {
        List<String> cols = new ArrayList<>(terminals);
        cols.add(END);
        return cols;
    }

    public List<Production> cell(String nonterminal, String terminal) {
        return table.getOrDefault(nonterminal, Map.of()).getOrDefault(terminal, List.of());
    }

    /** Number of table cells that hold a production. */
    public int filledCells() {
        int n = 0;
        for (Map<String, List<Production>> row : table.values()) {
            n += row.size();
        }
        return n;
    }

    /** A short report: sizes, the LL(1) verdict and any conflicts. */
    public String summary() {
        StringBuilder sb = new StringBuilder();
        sb.append("Grammar: ").append(ruleNames.size()).append(" EBNF rules -> ")
          .append(rules.size()).append(" BNF non-terminals (")
          .append(rules.size() - ruleNames.size()).append(" generated for [ ], { } and ( )), ")
          .append(terminals.size()).append(" terminals, ")
          .append(productions.size()).append(" productions.\n");
        sb.append("LL(1) table: ").append(rules.size()).append(" rows x ")
          .append(tableColumns().size()).append(" columns, ")
          .append(filledCells()).append(" filled cells.\n");
        if (!leftRecursive.isEmpty()) {
            sb.append("Left recursion in: ").append(String.join(", ", leftRecursive)).append('\n');
        }
        if (isLL1()) {
            sb.append("Result: the grammar is LL(1). Every table cell has at most one production,\n")
              .append("so one token of lookahead always decides which rule to use.\n");
        } else {
            sb.append("Result: NOT LL(1). ").append(conflicts.size()).append(" conflict(s):\n");
            for (Conflict c : conflicts) {
                sb.append("  ").append(c).append('\n');
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ reading EBNF

    private sealed interface Expr permits Sym, Seq, Alt, Opt, Rep {}
    private record Sym(String name, boolean terminal) implements Expr {}
    private record Seq(List<Expr> items) implements Expr {}
    private record Alt(List<Expr> options) implements Expr {}
    private record Opt(Expr inner) implements Expr {}
    private record Rep(Expr inner) implements Expr {}

    private final Map<String, Expr> definitions = new LinkedHashMap<>();

    /** A small recursive-descent reader for the EBNF notation itself. */
    private final class EbnfReader {
        private final List<String> toks = new ArrayList<>();
        private int p = 0;

        EbnfReader(String text) {
            int i = 0;
            while (i < text.length()) {
                char c = text.charAt(i);
                if (Character.isWhitespace(c)) {
                    i++;
                } else if (text.startsWith("(*", i)) {
                    int end = text.indexOf("*)", i + 2);
                    i = end < 0 ? text.length() : end + 2;
                } else if (c == '"' || c == '\'') {
                    int end = text.indexOf(c, i + 1);
                    if (end < 0) throw new IllegalArgumentException("Unclosed quote in grammar");
                    toks.add(text.substring(i, end + 1));
                    i = end + 1;
                } else if (Character.isLetter(c) || c == '_') {
                    int j = i;
                    while (j < text.length() && (Character.isLetterOrDigit(text.charAt(j)) || text.charAt(j) == '_')) j++;
                    toks.add(text.substring(i, j));
                    i = j;
                } else if ("=,;|[]{}()".indexOf(c) >= 0) {
                    toks.add(String.valueOf(c));
                    i++;
                } else {
                    throw new IllegalArgumentException("Unexpected character in grammar: " + c);
                }
            }
        }

        private String peek() { return p < toks.size() ? toks.get(p) : null; }
        private String next() { return toks.get(p++); }

        private void want(String s) {
            if (!s.equals(peek())) {
                throw new IllegalArgumentException("Grammar: expected '" + s + "' but found '" + peek() + "'");
            }
            p++;
        }

        void readAll() {
            while (peek() != null) {
                String name = next();
                want("=");
                Expr body = alternatives();
                want(";");
                if (definitions.containsKey(name)) {
                    throw new IllegalArgumentException("Grammar: rule '" + name + "' is defined twice");
                }
                definitions.put(name, body);
                ruleNames.add(name);
                if (start == null) start = name;
            }
        }

        private Expr alternatives() {
            List<Expr> options = new ArrayList<>();
            options.add(sequence());
            while ("|".equals(peek())) {
                p++;
                options.add(sequence());
            }
            return options.size() == 1 ? options.get(0) : new Alt(options);
        }

        private Expr sequence() {
            List<Expr> items = new ArrayList<>();
            items.add(item());
            while (",".equals(peek())) {
                p++;
                items.add(item());
            }
            return items.size() == 1 ? items.get(0) : new Seq(items);
        }

        private Expr item() {
            String t = next();
            switch (t) {
                case "[": { Expr e = alternatives(); want("]"); return new Opt(e); }
                case "{": { Expr e = alternatives(); want("}"); return new Rep(e); }
                case "(": { Expr e = alternatives(); want(")"); return e; }
                default:
                    if (t.startsWith("\"") || t.startsWith("'")) {
                        return new Sym("\"" + t.substring(1, t.length() - 1) + "\"", true);
                    }
                    boolean token = t.equals(t.toUpperCase());
                    return new Sym(t, token);
            }
        }
    }

    private void checkUndefined() {
        for (Expr e : definitions.values()) {
            checkUndefined(e);
        }
    }

    private void checkUndefined(Expr e) {
        switch (e) {
            case Sym s -> {
                if (!s.terminal() && !definitions.containsKey(s.name())) {
                    throw new IllegalArgumentException("Grammar: rule '" + s.name() + "' is used but never defined");
                }
            }
            case Seq s -> s.items().forEach(this::checkUndefined);
            case Alt a -> a.options().forEach(this::checkUndefined);
            case Opt o -> checkUndefined(o.inner());
            case Rep r -> checkUndefined(r.inner());
        }
    }

    // ------------------------------------------------------------------ EBNF → BNF

    private final Map<String, Integer> helperCounter = new LinkedHashMap<>();

    private void buildProductions() {
        for (String name : ruleNames) {
            rules.put(name, new ArrayList<>());
        }
        for (String name : ruleNames) {
            Expr body = definitions.get(name);
            List<Expr> options = body instanceof Alt a ? a.options() : List.of(body);
            for (Expr option : options) {
                rules.get(name).add(flatten(option, name));
            }
        }
        int n = 1;
        for (Map.Entry<String, List<List<String>>> e : rules.entrySet()) {
            for (List<String> body : e.getValue()) {
                productions.add(new Production(n++, e.getKey(), body, helperOrigin.get(e.getKey())));
            }
        }
    }

    /** Turns one sequence into a list of symbols, adding helper rules for [ ], { } and ( ). */
    private List<String> flatten(Expr e, String owner) {
        List<String> out = new ArrayList<>();
        List<Expr> items = e instanceof Seq s ? s.items() : List.of(e);
        for (Expr item : items) {
            switch (item) {
                case Sym s -> {
                    if (s.terminal()) terminals.add(s.name());
                    out.add(s.name());
                }
                case Opt o -> {
                    String h = helper(owner, "opt");
                    rules.put(h, new ArrayList<>());
                    for (Expr opt : options(o.inner())) rules.get(h).add(flatten(opt, owner));
                    rules.get(h).add(new ArrayList<>());
                    out.add(h);
                }
                case Rep r -> {
                    String h = helper(owner, "rep");
                    rules.put(h, new ArrayList<>());
                    for (Expr opt : options(r.inner())) {
                        List<String> body = flatten(opt, owner);
                        body.add(h);
                        rules.get(h).add(body);
                    }
                    rules.get(h).add(new ArrayList<>());
                    out.add(h);
                }
                case Alt a -> {
                    String h = helper(owner, "grp");
                    rules.put(h, new ArrayList<>());
                    for (Expr opt : a.options()) rules.get(h).add(flatten(opt, owner));
                    out.add(h);
                }
                case Seq s -> out.addAll(flatten(s, owner));
            }
        }
        return out;
    }

    private static List<Expr> options(Expr e) {
        return e instanceof Alt a ? a.options() : List.of(e);
    }

    private String helper(String owner, String kind) {
        int n = helperCounter.merge(owner + "_" + kind, 1, Integer::sum);
        String name = owner + "_" + kind + n;
        helperOrigin.put(name, owner);
        return name;
    }

    // ------------------------------------------------------------------ nullable, FIRST, FOLLOW

    private boolean isTerminal(String symbol) {
        return !rules.containsKey(symbol);
    }

    private void computeNullable() {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Production p : productions) {
                if (!nullable.contains(p.head()) && allNullable(p.body())) {
                    nullable.add(p.head());
                    changed = true;
                }
            }
        }
    }

    private boolean allNullable(List<String> symbols) {
        for (String s : symbols) {
            if (isTerminal(s) || !nullable.contains(s)) return false;
        }
        return true;
    }

    private void computeFirst() {
        for (String t : terminals) {
            first.put(t, new LinkedHashSet<>(List.of(t)));
        }
        for (String nt : rules.keySet()) {
            first.put(nt, new LinkedHashSet<>());
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Production p : productions) {
                Set<String> target = first.get(p.head());
                int before = target.size();
                target.addAll(firstOfSequence(p.body()));
                if (target.size() != before) changed = true;
            }
        }
    }

    /** FIRST of a sequence of symbols; contains ε if the whole sequence can be empty. */
    public Set<String> firstOfSequence(List<String> symbols) {
        Set<String> result = new LinkedHashSet<>();
        for (String s : symbols) {
            for (String f : first.getOrDefault(s, Set.of())) {
                if (!f.equals(EPSILON)) result.add(f);
            }
            if (isTerminal(s) || !nullable.contains(s)) {
                return result;
            }
        }
        result.add(EPSILON);
        return result;
    }

    private void computeFollow() {
        for (String nt : rules.keySet()) {
            follow.put(nt, new LinkedHashSet<>());
        }
        follow.get(start).add(END);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Production p : productions) {
                List<String> body = p.body();
                for (int i = 0; i < body.size(); i++) {
                    String b = body.get(i);
                    if (isTerminal(b)) continue;
                    Set<String> target = follow.get(b);
                    int before = target.size();
                    Set<String> rest = firstOfSequence(body.subList(i + 1, body.size()));
                    for (String f : rest) {
                        if (!f.equals(EPSILON)) target.add(f);
                    }
                    if (rest.contains(EPSILON)) {
                        target.addAll(follow.get(p.head()));
                    }
                    if (target.size() != before) changed = true;
                }
            }
        }
    }

    // ------------------------------------------------------------------ LL(1) table

    private void buildTable() {
        for (String nt : rules.keySet()) {
            table.put(nt, new LinkedHashMap<>());
        }
        for (Production p : productions) {
            Set<String> firstSet = firstOfSequence(p.body());
            for (String t : firstSet) {
                if (!t.equals(EPSILON)) addToCell(p, t);
            }
            if (firstSet.contains(EPSILON)) {
                for (String t : follow.get(p.head())) addToCell(p, t);
            }
        }
        for (Map.Entry<String, Map<String, List<Production>>> row : table.entrySet()) {
            for (Map.Entry<String, List<Production>> cell : row.getValue().entrySet()) {
                if (cell.getValue().size() > 1) {
                    conflicts.add(new Conflict(row.getKey(), cell.getKey(), cell.getValue()));
                }
            }
        }
    }

    private void addToCell(Production p, String terminal) {
        List<Production> cell = table.get(p.head()).computeIfAbsent(terminal, k -> new ArrayList<>());
        if (!cell.contains(p)) cell.add(p);
    }

    /** A non-terminal that can derive itself as its first symbol would loop forever top-down. */
    private void findLeftRecursion() {
        for (String nt : rules.keySet()) {
            if (canStartWith(nt, nt, new LinkedHashSet<>())) {
                leftRecursive.add(nt);
            }
        }
    }

    private boolean canStartWith(String from, String target, Set<String> visited) {
        if (!visited.add(from)) return false;
        for (List<String> body : rules.get(from)) {
            for (String s : body) {
                if (isTerminal(s)) break;
                if (s.equals(target)) return true;
                if (canStartWith(s, target, visited)) return true;
                if (!nullable.contains(s)) break;
            }
        }
        return false;
    }
}
