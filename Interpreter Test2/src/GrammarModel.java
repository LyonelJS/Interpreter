import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Parses {@code grammar/DSL.ebnf} and derives structural rules for:
 * <ul>
 *   <li>Which statement headers require automatic indentation ({@code newline, indent}).</li>
 *   <li>Which operators and tokens are valid next based on the grammar rules.</li>
 * </ul>
 */
public final class GrammarModel {

    public sealed interface Node permits Seq, Alt, Opt, Rep, Term, NonTerm {}

    public record Seq(List<Node> items) implements Node {}
    public record Alt(List<Node> options) implements Node {}
    public record Opt(Node inner) implements Node {}
    public record Rep(Node inner) implements Node {}
    public record Term(String literal) implements Node {}
    public record NonTerm(String name) implements Node {}

    private static final String FALLBACK_EBNF = """
            program        = { newline }, { statement, { newline } } ;
            statement      = print_stmt | if_stmt | while_stmt | for_stmt | func_def
                           | class_def | return_stmt | assign_stmt | expr_stmt ;
            print_stmt     = "print", expression ;
            if_stmt        = "if", expression, newline, indent, block_body, dedent, [ else_chain ] ;
            else_chain     = ( "else" "if", expression, newline, indent, block_body, dedent, [ else_chain ] )
                           | ( "else", newline, indent, block_body, dedent ) ;
            while_stmt     = "while", expression, newline, indent, block_body, dedent ;
            for_stmt       = "for", identifier, ( "in", expression | "=", expression, ",", expression ),
                             newline, indent, block_body, dedent ;
            func_def       = "def", identifier, "(", [ param_list ], ")", newline, indent, block_body, dedent ;
            param_list     = identifier, { ",", identifier } ;
            class_def      = "class", identifier, newline, indent, { class_member, { newline } }, dedent ;
            class_member   = func_def | statement ;
            return_stmt    = "return", expression ;
            assign_stmt    = lvalue, ( "=" | "+=" | "-=" | "*=" | "/=" ), expression ;
            lvalue         = identifier | index_expr | field_expr ;
            expr_stmt      = expression ;
            expression     = logic_or ;
            logic_or       = logic_and, { "or", logic_and } ;
            logic_and      = equality, { "and", equality } ;
            equality       = comparison, { ( "==" | "!=" ), comparison } ;
            comparison     = term, { ( ">" | ">=" | "<" | "<=" | "in" ), term } ;
            term           = factor, { ( "+" | "-" ), factor } ;
            factor         = unary, { ( "*" | "/" | "%" ), unary } ;
            unary          = ( "+" | "-" | "not" ), unary | postfix ;
            postfix        = primary, { postfix_suffix } ;
            postfix_suffix = ".", identifier, [ call_args ] | "[", slice_or_index, "]" ;
            primary        = number | string | boolean | identifier ( call_args | class_ctor )?
                           | "(", expression, ")" | list_literal ;
            list_literal   = "[", [ expression, { ",", expression } ], "]" ;
            call_args      = "(", [ expression, { ",", expression } ], ")" ;
            class_ctor     = call_args ;
            slice_or_index = ":", [ expression ], [ ":", [ expression ] ]
                           | expression, [ ":", [ expression ], [ ":", [ expression ] ] ] ;
            block_body     = { statement, { newline } } ;
            newline        = NEWLINE ;
            indent         = INDENT ;
            dedent         = DEDENT ;
            """;

    private static volatile GrammarModel cachedInstance;

    private final Map<String, Node> rules;
    private final Set<String> blockHeaderStarters;
    private final List<String> equalityOperators;
    private final List<String> comparisonOperators;
    private final List<String> logicOperators;
    private final List<String> arithmeticOperators;
    private final List<String> assignmentOperators;
    private final List<String> statementKeywords;
    private final Path loadedFromPath;

    private GrammarModel(Map<String, Node> rules, Path loadedFromPath) {
        this.rules = Collections.unmodifiableMap(rules);
        this.loadedFromPath = loadedFromPath;
        this.blockHeaderStarters = Collections.unmodifiableSet(deriveBlockHeaderStarters(rules));
        this.equalityOperators = extractRuleTerminals(rules.get("equality"), List.of("==", "!="));
        this.comparisonOperators = extractRuleTerminals(rules.get("comparison"), List.of(">", ">=", "<", "<=", "in"));
        this.logicOperators = mergeDistinct(
                extractRuleTerminals(firstRule(rules, "logic_and", "and_expr"), List.of("and")),
                extractRuleTerminals(firstRule(rules, "logic_or", "or_expr"), List.of("or"))
        );
        this.arithmeticOperators = mergeDistinct(
                extractRuleTerminals(rules.get("term"), List.of("+", "-")),
                extractRuleTerminals(rules.get("factor"), List.of("*", "/", "%"))
        );
        this.assignmentOperators = extractRuleTerminals(firstRule(rules, "assign_stmt", "assign_op"), List.of("=", "+=", "-=", "*=", "/="));
        this.statementKeywords = deriveStatementKeywords(rules);
    }

    /** The first of these rule names that the grammar defines (rule names changed between grammar versions). */
    private static Node firstRule(Map<String, Node> rules, String... names) {
        for (String name : names) {
            Node n = rules.get(name);
            if (n != null) {
                return n;
            }
        }
        return null;
    }

    public static GrammarModel getDefault() {
        GrammarModel inst = cachedInstance;
        if (inst == null) {
            inst = loadDefault();
            cachedInstance = inst;
        }
        return inst;
    }

    public static GrammarModel loadDefault() {
        Path path = resolveGrammarPath();
        if (path != null && Files.isRegularFile(path)) {
            try {
                String content = Files.readString(path, StandardCharsets.UTF_8);
                return parse(content, path);
            } catch (IOException ignored) {
            }
        }
        return parse(FALLBACK_EBNF, null);
    }

    public static GrammarModel parse(String ebnfSource, Path sourcePath) {
        EbnfParser parser = new EbnfParser(ebnfSource);
        Map<String, Node> parsed = parser.parseAll();
        return new GrammarModel(parsed, sourcePath);
    }

    public Path loadedFromPath() {
        return loadedFromPath;
    }

    public Map<String, Node> rules() {
        return rules;
    }

    public Set<String> blockHeaderStarters() {
        return blockHeaderStarters;
    }

    public List<String> equalityOperators() {
        return equalityOperators;
    }

    public List<String> comparisonOperators() {
        return comparisonOperators;
    }

    public List<String> logicOperators() {
        return logicOperators;
    }

    public List<String> arithmeticOperators() {
        return arithmeticOperators;
    }

    public List<String> assignmentOperators() {
        return assignmentOperators;
    }

    public List<String> statementKeywords() {
        return statementKeywords;
    }

    /**
     * Returns {@code true} if the given source line (with comments stripped) matches a
     * grammar construct whose production requires {@code newline, indent}.
     */
    public boolean lineRequiresIndent(String rawLine) {
        if (rawLine == null) {
            return false;
        }
        String trimmed = stripLineComment(rawLine).trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        List<String> words = leadWords(trimmed, 2);
        if (words.isEmpty()) {
            return false;
        }
        String first = words.get(0);
        // Lexer treats "function" as an alias for "def" and "elseif" as "else if".
        if ("function".equals(first)) {
            first = "def";
        } else if ("elseif".equals(first)) {
            first = "else if";
        }
        if (words.size() >= 2 && "else".equals(first) && "if".equals(words.get(1))) {
            return blockHeaderStarters.contains("else if") || blockHeaderStarters.contains("else");
        }
        return blockHeaderStarters.contains(first);
    }

    private static String stripLineComment(String line) {
        boolean inString = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && inString && i + 1 < line.length()) {
                i++;
                continue;
            }
            if (c == '"') {
                inString = !inString;
            } else if (!inString && c == '/' && i + 1 < line.length() && line.charAt(i + 1) == '/') {
                return line.substring(0, i);
            }
        }
        return line;
    }

    private static List<String> leadWords(String trimmed, int max) {
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < trimmed.length() && out.size() < max) {
            while (i < trimmed.length() && Character.isWhitespace(trimmed.charAt(i))) {
                i++;
            }
            if (i >= trimmed.length()) {
                break;
            }
            char c = trimmed.charAt(i);
            if (Character.isLetter(c) || c == '_') {
                int j = i + 1;
                while (j < trimmed.length() && (Character.isLetterOrDigit(trimmed.charAt(j)) || trimmed.charAt(j) == '_')) {
                    j++;
                }
                out.add(trimmed.substring(i, j));
                i = j;
            } else {
                break;
            }
        }
        return out;
    }

    private static Path resolveGrammarPath() {
        Path cwd = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        List<Path> candidates = List.of(
                cwd.resolve("grammar").resolve("DSL.ebnf"),
                cwd.resolve("Interpreter Test2").resolve("grammar").resolve("DSL.ebnf"),
                cwd.getParent() != null ? cwd.getParent().resolve("grammar").resolve("DSL.ebnf") : cwd,
                cwd.resolve("Interpreter").resolve("Interpreter Test2").resolve("grammar").resolve("DSL.ebnf")
        );
        for (Path p : candidates) {
            if (Files.isRegularFile(p)) {
                return p.normalize();
            }
        }
        return null;
    }

    private static Set<String> deriveBlockHeaderStarters(Map<String, Node> rules) {
        Set<String> starters = new LinkedHashSet<>();
        for (Map.Entry<String, Node> entry : rules.entrySet()) {
            collectIndentBranches(entry.getValue(), starters);
        }
        if (starters.isEmpty()) {
            starters.addAll(List.of("if", "else if", "else", "while", "for", "def", "class"));
        }
        return starters;
    }

    private static void collectIndentBranches(Node node, Set<String> out) {
        if (node instanceof Alt alt) {
            for (Node opt : alt.options()) {
                collectIndentBranches(opt, out);
            }
            return;
        }
        if (node instanceof Seq seq) {
            if (containsNewlineThenIndent(seq.items())) {
                String starter = extractLeadingKeywordSequence(seq.items());
                if (starter != null) {
                    out.add(starter);
                }
            }
            for (Node item : seq.items()) {
                if (item instanceof Alt || item instanceof Opt || item instanceof Rep) {
                    collectIndentBranches(item, out);
                }
            }
            return;
        }
        if (node instanceof Opt opt) {
            collectIndentBranches(opt.inner(), out);
        } else if (node instanceof Rep rep) {
            collectIndentBranches(rep.inner(), out);
        }
    }

    private static boolean containsNewlineThenIndent(List<Node> items) {
        for (int i = 0; i + 1 < items.size(); i++) {
            if (isRuleRef(items.get(i), "newline", "NEWLINE")
                    && isRuleRef(items.get(i + 1), "indent", "INDENT")) {
                return true;
            }
        }
        return false;
    }

    private static boolean isRuleRef(Node n, String a, String b) {
        return n instanceof NonTerm nt && (nt.name().equals(a) || nt.name().equals(b));
    }

    private static String extractLeadingKeywordSequence(List<Node> items) {
        List<String> keywords = new ArrayList<>();
        for (Node item : items) {
            if (item instanceof Term t && isKeywordText(t.literal())) {
                keywords.add(t.literal());
            } else {
                break;
            }
        }
        if (keywords.isEmpty()) {
            return null;
        }
        return String.join(" ", keywords);
    }

    private static boolean isKeywordText(String s) {
        if (s.isEmpty()) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isLetter(s.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static List<String> deriveStatementKeywords(Map<String, Node> rules) {
        Set<String> out = new LinkedHashSet<>();
        Node stmt = rules.get("statement");
        if (stmt != null) {
            collectStatementKeywords(rules, stmt, new HashSet<>(), out);
        }
        for (String name : List.of("else_chain", "else_part")) {
            Node elseRule = rules.get(name);
            if (elseRule != null) {
                collectLeadingKeywords(elseRule, out);
            }
        }
        if (!out.isEmpty() && rules.containsKey("else_part")) {
            out.add("else if"); // written as the ELSE_IF token in the grammar
        }
        return List.copyOf(out);
    }

    /**
     * Keywords that can start a statement: follows rule references (statement -> simple_stmt ->
     * print_stmt ...) and keyword groups such as ( "def" | "function" ).
     */
    private static void collectStatementKeywords(Map<String, Node> rules, Node node, Set<String> visited, Set<String> out) {
        if (node instanceof Alt alt) {
            for (Node opt : alt.options()) {
                collectStatementKeywords(rules, opt, visited, out);
            }
        } else if (node instanceof NonTerm nt) {
            if (nt.name().equals("expression")) {
                return; // keywords inside expressions (not, true, false) do not start statements
            }
            Node target = rules.get(nt.name());
            if (target != null && visited.add(nt.name())) {
                collectStatementKeywords(rules, target, visited, out);
            }
        } else if (node instanceof Term t) {
            if (isKeywordText(t.literal())) {
                out.add(t.literal());
            }
        } else if (node instanceof Seq seq && !seq.items().isEmpty()) {
            String kw = extractLeadingKeywordSequence(seq.items());
            if (kw != null) {
                out.add(kw);
            } else {
                Node first = seq.items().get(0);
                if (first instanceof NonTerm || first instanceof Alt) {
                    collectStatementKeywords(rules, first, visited, out);
                }
            }
        }
    }

    private static void collectLeadingKeywords(Node node, Set<String> out) {
        if (node instanceof Alt alt) {
            for (Node opt : alt.options()) {
                collectLeadingKeywords(opt, out);
            }
        } else if (node instanceof Seq seq && !seq.items().isEmpty()) {
            String kw = extractLeadingKeywordSequence(seq.items());
            if (kw != null) {
                out.add(kw);
            }
        }
    }

    private static List<String> collectNonTermRefs(Node node) {
        List<String> refs = new ArrayList<>();
        if (node instanceof NonTerm nt) {
            refs.add(nt.name());
        } else if (node instanceof Seq seq) {
            for (Node n : seq.items()) {
                refs.addAll(collectNonTermRefs(n));
            }
        } else if (node instanceof Alt alt) {
            for (Node n : alt.options()) {
                refs.addAll(collectNonTermRefs(n));
            }
        } else if (node instanceof Opt opt) {
            refs.addAll(collectNonTermRefs(opt.inner()));
        } else if (node instanceof Rep rep) {
            refs.addAll(collectNonTermRefs(rep.inner()));
        }
        return refs;
    }

    private static List<String> extractRuleTerminals(Node ruleNode, List<String> fallback) {
        if (ruleNode == null) {
            return fallback;
        }
        LinkedHashSet<String> found = new LinkedHashSet<>();
        collectTerminals(ruleNode, found);
        if (found.isEmpty()) {
            return fallback;
        }
        return List.copyOf(found);
    }

    private static void collectTerminals(Node node, Set<String> out) {
        if (node instanceof Term t) {
            out.add(t.literal());
        } else if (node instanceof Seq s) {
            for (Node n : s.items()) {
                collectTerminals(n, out);
            }
        } else if (node instanceof Alt a) {
            for (Node n : a.options()) {
                collectTerminals(n, out);
            }
        } else if (node instanceof Opt o) {
            collectTerminals(o.inner(), out);
        } else if (node instanceof Rep r) {
            collectTerminals(r.inner(), out);
        }
    }

    @SafeVarargs
    private static List<String> mergeDistinct(List<String>... lists) {
        LinkedHashSet<String> merged = new LinkedHashSet<>();
        for (List<String> l : lists) {
            merged.addAll(l);
        }
        return List.copyOf(merged);
    }

    private static final class EbnfParser {
        private enum TokKind { IDENT, STRING, EQ, SEMI, PIPE, COMMA, LPAREN, RPAREN, LBRACK, RBRACK, LBRACE, RBRACE, QMARK, EOF }
        private record EbnfTok(TokKind kind, String value) {}

        private final List<EbnfTok> tokens;
        private int pos = 0;

        EbnfParser(String src) {
            this.tokens = tokenize(src);
        }

        private static List<EbnfTok> tokenize(String src) {
            List<EbnfTok> list = new ArrayList<>();
            int i = 0;
            int n = src.length();
            while (i < n) {
                char c = src.charAt(i);
                if (Character.isWhitespace(c)) {
                    i++;
                    continue;
                }
                if (c == '(' && i + 1 < n && src.charAt(i + 1) == '*') {
                    int end = src.indexOf("*)", i + 2);
                    i = (end < 0) ? n : end + 2;
                    continue;
                }
                if (c == '"') {
                    int j = i + 1;
                    StringBuilder sb = new StringBuilder();
                    while (j < n && src.charAt(j) != '"') {
                        if (src.charAt(j) == '\\' && j + 1 < n) {
                            j++;
                        }
                        sb.append(src.charAt(j));
                        j++;
                    }
                    i = (j < n) ? j + 1 : n;
                    list.add(new EbnfTok(TokKind.STRING, sb.toString()));
                    continue;
                }
                if (Character.isLetter(c) || c == '_') {
                    int j = i + 1;
                    while (j < n && (Character.isLetterOrDigit(src.charAt(j)) || src.charAt(j) == '_')) {
                        j++;
                    }
                    list.add(new EbnfTok(TokKind.IDENT, src.substring(i, j)));
                    i = j;
                    continue;
                }
                TokKind kind = switch (c) {
                    case '=' -> TokKind.EQ;
                    case ';' -> TokKind.SEMI;
                    case '|' -> TokKind.PIPE;
                    case ',' -> TokKind.COMMA;
                    case '(' -> TokKind.LPAREN;
                    case ')' -> TokKind.RPAREN;
                    case '[' -> TokKind.LBRACK;
                    case ']' -> TokKind.RBRACK;
                    case '{' -> TokKind.LBRACE;
                    case '}' -> TokKind.RBRACE;
                    case '?' -> TokKind.QMARK;
                    default -> null;
                };
                if (kind != null) {
                    list.add(new EbnfTok(kind, String.valueOf(c)));
                }
                i++;
            }
            list.add(new EbnfTok(TokKind.EOF, ""));
            return list;
        }

        private EbnfTok peek() {
            return tokens.get(Math.min(pos, tokens.size() - 1));
        }

        private EbnfTok advance() {
            EbnfTok tok = peek();
            if (pos < tokens.size() - 1) {
                pos++;
            }
            return tok;
        }

        Map<String, Node> parseAll() {
            Map<String, Node> rules = new LinkedHashMap<>();
            while (peek().kind() != TokKind.EOF) {
                if (peek().kind() != TokKind.IDENT) {
                    advance();
                    continue;
                }
                String name = advance().value();
                if (peek().kind() != TokKind.EQ) {
                    continue;
                }
                advance(); // '='
                Node rhs = parseAlt();
                if (peek().kind() == TokKind.SEMI) {
                    advance();
                }
                rules.put(name, rhs);
            }
            return rules;
        }

        private Node parseAlt() {
            List<Node> options = new ArrayList<>();
            options.add(parseSeq());
            while (peek().kind() == TokKind.PIPE) {
                advance();
                options.add(parseSeq());
            }
            return options.size() == 1 ? options.get(0) : new Alt(options);
        }

        private Node parseSeq() {
            List<Node> items = new ArrayList<>();
            while (true) {
                if (peek().kind() == TokKind.COMMA) {
                    advance();
                    continue;
                }
                if (!startsAtom(peek().kind())) {
                    break;
                }
                items.add(parsePostfix());
            }
            return items.size() == 1 ? items.get(0) : new Seq(items);
        }

        private static boolean startsAtom(TokKind k) {
            return k == TokKind.IDENT || k == TokKind.STRING
                    || k == TokKind.LPAREN || k == TokKind.LBRACK || k == TokKind.LBRACE;
        }

        private Node parsePostfix() {
            Node base = parseAtom();
            while (peek().kind() == TokKind.QMARK) {
                advance();
                base = new Opt(base);
            }
            return base;
        }

        private Node parseAtom() {
            EbnfTok tok = peek();
            switch (tok.kind()) {
                case STRING -> {
                    advance();
                    return new Term(tok.value());
                }
                case IDENT -> {
                    advance();
                    return new NonTerm(tok.value());
                }
                case LPAREN -> {
                    advance();
                    Node inner = parseAlt();
                    if (peek().kind() == TokKind.RPAREN) {
                        advance();
                    }
                    return inner;
                }
                case LBRACK -> {
                    advance();
                    Node inner = parseAlt();
                    if (peek().kind() == TokKind.RBRACK) {
                        advance();
                    }
                    return new Opt(inner);
                }
                case LBRACE -> {
                    advance();
                    Node inner = parseAlt();
                    if (peek().kind() == TokKind.RBRACE) {
                        advance();
                    }
                    return new Rep(inner);
                }
                default -> {
                    advance();
                    return new Seq(List.of());
                }
            }
        }
    }
}
