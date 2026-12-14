import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A table-driven LL(1) parser whose syntax is not written in Java: it is read from
 * {@code grammar/DSL.ebnf} every time the file changes.
 *
 * <ol>
 *   <li>{@link GrammarAnalyzer} turns the EBNF into BNF and builds the LL(1) parse table.
 *       A grammar that is not LL(1) is refused, with the conflict.</li>
 *   <li>The lexer's tokens are matched to the grammar's terminals. Any quoted word in the
 *       grammar ({@code "print"}, {@code "jika"}, ...) is a keyword; a word the lexer knows
 *       as a keyword but the grammar does not use is an ordinary name.</li>
 *   <li>The textbook LL(1) driver: a stack of grammar symbols, starting with the start symbol.
 *       A terminal on top must match the current token. A non-terminal on top is replaced by
 *       the production in table cell [non-terminal, current token]; an empty cell is a syntax
 *       error. The result is a parse tree (concrete syntax tree).</li>
 *   <li>Panic-mode recovery: after an error, skip to the end of the line, pop the stack back
 *       to the nearest statement list and carry on, so every error is reported in one run.</li>
 *   <li>{@link AstBuilder} turns the parse tree into the same AST the hand-written parser makes
 *       (the semantic actions and symbol-table checks).</li>
 * </ol>
 */
public final class GrammarDrivenParser {

    /** One node of the parse tree: a grammar symbol and, for a terminal, its token. */
    public static final class ParseNode {
        public final String symbol;
        public final Token token;
        public final List<ParseNode> children = new ArrayList<>();
        /** False if a syntax error stopped this node before all its symbols were read. */
        public boolean complete;

        ParseNode(String symbol, Token token) {
            this.symbol = symbol;
            this.token = token;
            this.complete = token != null;
        }

        public boolean isLeaf() {
            return token != null;
        }

        @Override
        public String toString() {
            return isLeaf() ? symbol + " '" + token.value + "'" : symbol;
        }
    }

    /** A stack entry: a symbol still to be read and where its node goes, or the end of a node. */
    private record Entry(String symbol, ParseNode parent, ParseNode closes) {
        static Entry symbol(String symbol, ParseNode parent) {
            return new Entry(symbol, parent, null);
        }

        static Entry end(ParseNode node) {
            return new Entry(null, null, node);
        }
    }

    // ------------------------------------------------------------------ the grammar file

    /** The grammar to use; null means grammar/DSL.ebnf found from the working folder. */
    private static volatile Path grammarFile;

    private static Path cachedPath;
    private static long cachedStamp;
    private static GrammarAnalyzer cached;

    public static void setGrammarFile(Path file) {
        grammarFile = file;
    }

    public static Path grammarFile() {
        Path f = grammarFile;
        return f != null ? f : GrammarAnalyzer.locateGrammar();
    }

    /** The analysed grammar, read again whenever the file has changed. */
    public static synchronized GrammarAnalyzer grammar() {
        Path file = grammarFile().toAbsolutePath().normalize();
        try {
            long stamp = Files.getLastModifiedTime(file).toMillis() ^ Files.size(file);
            if (cached == null || !file.equals(cachedPath) || stamp != cachedStamp) {
                GrammarAnalyzer g = GrammarAnalyzer.analyzeFile(file);
                cached = g;
                cachedPath = file;
                cachedStamp = stamp;
            }
        } catch (IOException e) {
            throw grammarProblem("Could not read the grammar file " + file + ": " + e.getMessage());
        } catch (IllegalArgumentException e) {
            cached = null;
            throw grammarProblem("The grammar file " + file.getFileName() + " has a mistake: " + e.getMessage());
        }
        if (!cached.leftRecursive().isEmpty()) {
            throw grammarProblem("The grammar file is left recursive (" + String.join(", ", cached.leftRecursive())
                    + "), so an LL(1) parser cannot use it.");
        }
        if (!cached.conflicts().isEmpty()) {
            throw grammarProblem("The grammar file is not LL(1), so the parse table is ambiguous. "
                    + cached.conflicts().get(0) + (cached.conflicts().size() > 1
                    ? " (and " + (cached.conflicts().size() - 1) + " more)" : ""));
        }
        return cached;
    }

    private static CompileError grammarProblem(String message) {
        return new CompileError(List.of(new CompileError.Problem(0, message)));
    }

    /** Source text to AST, using the grammar file. */
    public static ASTNode parseSource(String code) {
        GrammarAnalyzer g = grammar();
        Lexer lexer = new Lexer(code);
        List<Token> tokens = lexer.tokenize();
        GrammarDrivenParser parser = new GrammarDrivenParser(g, tokens);
        parser.errors.addAll(lexer.errors);
        ParseNode tree = parser.parse();
        AstBuilder builder = new AstBuilder(g, parser.errors);
        ASTNode ast = builder.build(tree);
        if (!parser.errors.isEmpty()) {
            throw new CompileError(parser.errors);
        }
        return ast;
    }

    /** Source text to parse tree only (for showing it); syntax errors are thrown. */
    public static ParseNode parseTree(String code) {
        GrammarAnalyzer g = grammar();
        Lexer lexer = new Lexer(code);
        GrammarDrivenParser parser = new GrammarDrivenParser(g, lexer.tokenize());
        parser.errors.addAll(lexer.errors);
        ParseNode tree = parser.parse();
        if (!parser.errors.isEmpty()) {
            throw new CompileError(parser.errors);
        }
        return tree;
    }

    /** The parse tree as indented text; helper rules are shown in [brackets]. */
    public static String printTree(ParseNode root) {
        StringBuilder sb = new StringBuilder();
        GrammarAnalyzer g = grammar();
        printTree(g, root, "", true, true, sb);
        return sb.toString();
    }

    private static void printTree(GrammarAnalyzer g, ParseNode n, String prefix, boolean last, boolean root, StringBuilder sb) {
        sb.append(prefix).append(root ? "" : last ? "└─ " : "├─ ");
        if (n.isLeaf()) {
            boolean layout = Set.of("NEWLINE", "INDENT", "DEDENT", "EOF").contains(n.symbol);
            sb.append(n.symbol.startsWith("\"") || layout ? n.symbol : n.symbol + " '" + n.token.value + "'");
        } else {
            sb.append(g.helperOrigin(n.symbol) != null ? "[" + n.symbol + "]" : n.symbol);
            if (n.children.isEmpty()) sb.append("  → ε");
        }
        sb.append('\n');
        String childPrefix = root ? "" : prefix + (last ? "   " : "│  ");
        for (int i = 0; i < n.children.size(); i++) {
            printTree(g, n.children.get(i), childPrefix, i == n.children.size() - 1, false, sb);
        }
    }

    // ------------------------------------------------------------------ the parser

    private static final int MAX_ERRORS = 50;

    private final GrammarAnalyzer g;
    private final List<Token> tokens;
    private final List<String> terminalOf;     // the grammar terminal each token is read as
    private final Set<String> recoveryPoints;  // statement-list symbols to recover at
    final List<CompileError.Problem> errors = new ArrayList<>();
    private final Deque<Entry> stack = new ArrayDeque<>();
    private int pos;
    private boolean atEnd;
    private int lastErrorPos = -1;

    GrammarDrivenParser(GrammarAnalyzer g, List<Token> lexed) {
        this.g = g;
        this.tokens = adaptTokens(g, lexed);
        this.terminalOf = new ArrayList<>();
        for (Token t : tokens) {
            terminalOf.add(terminal(g, t));
        }
        // Where to restart after an error: a list of statements, i.e. a symbol that can be
        // empty and can start with a line break (statement_list and its repetition helper).
        recoveryPoints = new LinkedHashSet<>();
        for (String nt : g.nonterminals()) {
            if (g.isNullable(nt) && g.first(nt).contains("NEWLINE")) {
                recoveryPoints.add(nt);
            }
        }
    }

    /**
     * Lexer tokens, adjusted to this grammar: a keyword the grammar does not use becomes a
     * name, and "else if" is split in two when the grammar has no ELSE_IF token.
     */
    private static List<Token> adaptTokens(GrammarAnalyzer g, List<Token> lexed) {
        Set<String> terms = g.terminals();
        List<Token> out = new ArrayList<>(lexed.size());
        for (Token t : lexed) {
            if (t.type == TokenType.ELSEIF && !terms.contains("ELSE_IF")) {
                out.add(new Token(TokenType.ELSE, "else", t.line));
                out.add(new Token(TokenType.IF, "if", t.line));
            } else if (isKeyword(t.type) && !terms.contains(quoted(t.value))) {
                out.add(new Token(TokenType.IDENTIFIER, t.value, t.line));
            } else {
                out.add(t);
            }
        }
        return out;
    }

    /** The grammar terminal a token is read as. */
    static String terminal(GrammarAnalyzer g, Token t) {
        return switch (t.type) {
            case NUMBER -> "NUMBER";
            case STRING -> "STRING";
            case NEWLINE -> "NEWLINE";
            case INDENT -> "INDENT";
            case DEDENT -> "DEDENT";
            case EOF -> "EOF";
            case ELSEIF -> "ELSE_IF";
            case IDENTIFIER -> g.terminals().contains(quoted(t.value)) ? quoted(t.value) : "IDENTIFIER";
            default -> quoted(t.value);
        };
    }

    /** Token types the lexer gives to words like 'print' or 'and'. */
    private static boolean isKeyword(TokenType t) {
        return switch (t) {
            case IF, ELSE, AND, OR, PRINT, DEF, CLASS, NOT, RETURN, TRUE, FALSE, FOR, WHILE, IN -> true;
            default -> false;
        };
    }

    static String quoted(String s) {
        return "\"" + s + "\"";
    }

    static boolean isWord(String s) {
        if (s == null || s.isEmpty() || !(Character.isLetter(s.charAt(0)) || s.charAt(0) == '_')) {
            return false;
        }
        for (int i = 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_') {
                return false;
            }
        }
        return true;
    }

    private Token current() {
        return tokens.get(pos);
    }

    private String lookahead() {
        return atEnd ? GrammarAnalyzer.END : terminalOf.get(pos);
    }

    private void advance() {
        if (pos < tokens.size() - 1) {
            pos++;
        } else {
            atEnd = true;
        }
    }

    ParseNode parse() {
        ParseNode root = new ParseNode("(root)", null);
        stack.push(Entry.symbol(g.startSymbol(), root));
        try {
            while (!stack.isEmpty()) {
                Entry e = stack.pop();
                if (e.closes() != null) {
                    e.closes().complete = true;
                    continue;
                }
                String symbol = e.symbol();
                String a = lookahead();
                if (isTerminal(symbol)) {
                    if (symbol.equals(a)) {
                        e.parent().children.add(new ParseNode(symbol, current()));
                        advance();
                    } else {
                        stack.push(e);
                        String closing = switch (symbol) {
                            case "\")\"" -> " to close '('";
                            case "\"]\"" -> " to close '['";
                            default -> "";
                        };
                        recover("Expected " + describeTerminal(symbol) + closing + " but found " + describe() + ".");
                    }
                    continue;
                }
                List<GrammarAnalyzer.Production> cell = g.cell(symbol, a);
                if (cell.isEmpty()) {
                    stack.push(e);
                    recover(expectedMessage(symbol));
                    continue;
                }
                ParseNode node = new ParseNode(symbol, null);
                e.parent().children.add(node);
                stack.push(Entry.end(node));
                List<String> body = cell.get(0).body();
                for (int i = body.size() - 1; i >= 0; i--) {
                    stack.push(Entry.symbol(body.get(i), node));
                }
            }
            if (!atEnd && current().type != TokenType.EOF) {
                report(current().line, "Unexpected " + describe() + ".");
            }
        } catch (TooManyErrors stop) {
            // enough errors for one run
        }
        return root.children.isEmpty() ? root : root.children.get(0);
    }

    private boolean isTerminal(String symbol) {
        return g.terminals().contains(symbol) || symbol.equals(GrammarAnalyzer.END);
    }

    /**
     * Panic mode: report, skip to the end of the line, and pop the stack back to the nearest
     * statement list. If an indented block follows the broken line, parse it too (so its
     * errors are reported) into a node that is thrown away.
     */
    private void recover(String message) {
        report(atEnd ? tokens.get(tokens.size() - 1).line : current().line, message);
        if (pos == lastErrorPos) {
            // No progress since the last error: drop one token so the parser cannot loop.
            if (atEnd || current().type == TokenType.EOF) {
                stack.clear();
                return;
            }
            advance();
        }
        lastErrorPos = pos;
        while (!atEnd && !isOneOf(current().type, TokenType.NEWLINE, TokenType.DEDENT, TokenType.EOF, TokenType.INDENT)) {
            advance();
        }
        while (!stack.isEmpty()) {
            Entry top = stack.peek();
            if (top.closes() == null && recoveryPoints.contains(top.symbol())) {
                break;
            }
            stack.pop(); // nodes closed here stay incomplete
        }
        if (stack.isEmpty()) {
            return;
        }
        String listSymbol = stack.peek().symbol();
        if (!atEnd && current().type == TokenType.NEWLINE) {
            advance();
        }
        if (!atEnd && current().type == TokenType.INDENT) {
            advance();
            ParseNode discarded = new ParseNode("(skipped block)", null);
            stack.push(Entry.symbol("DEDENT", discarded));
            stack.push(Entry.symbol(listSymbol, discarded));
        }
        lastErrorPos = pos;
    }

    private static boolean isOneOf(TokenType t, TokenType... types) {
        for (TokenType x : types) {
            if (t == x) return true;
        }
        return false;
    }

    private String expectedMessage(String nonterminal) {
        Set<String> expected = new LinkedHashSet<>();
        for (String col : g.tableColumns()) {
            if (!g.cell(nonterminal, col).isEmpty()) {
                expected.add(col);
            }
        }
        String rule = g.helperOrigin(nonterminal) != null ? g.helperOrigin(nonterminal) : nonterminal;
        String what;
        if (recoveryPoints.contains(nonterminal) || rule.equals("statement") || rule.equals("statement_list")) {
            Token t = current();
            if (t.type == TokenType.INDENT) {
                return "Unexpected indentation: this line is indented but no block was started.";
            }
            if (g.nonterminals().contains("else_part") && g.first("else_part").contains(lookahead())) {
                return describe() + " without a matching 'if'.";
            }
            what = "a statement";
        } else if (expected.size() <= 3) {
            List<String> names = new ArrayList<>();
            for (String s : expected) names.add(describeTerminal(s));
            what = names.size() == 1 ? names.get(0)
                    : String.join(", ", names.subList(0, names.size() - 1)) + " or " + names.get(names.size() - 1);
        } else if (Set.of("expression", "or_expr", "and_expr", "equality", "comparison", "term", "factor",
                "unary", "postfix", "primary", "subscript").contains(rule)) {
            what = "a value or expression";
        } else {
            String words = rule.replace('_', ' ');
            what = ("aeiou".indexOf(Character.toLowerCase(words.charAt(0))) >= 0 ? "an " : "a ") + words;
        }
        return "Expected " + what + " but found " + describe() + ".";
    }

    private static String describeTerminal(String terminal) {
        return switch (terminal) {
            case "NEWLINE" -> "the end of the line";
            case "INDENT" -> "an indented block";
            case "DEDENT" -> "the end of the block";
            case "EOF", GrammarAnalyzer.END -> "the end of the file";
            case "IDENTIFIER" -> "a name";
            case "NUMBER" -> "a number";
            case "STRING" -> "a string";
            case "ELSE_IF" -> "'else if'";
            default -> terminal.startsWith("\"") ? "'" + terminal.substring(1, terminal.length() - 1) + "'" : terminal;
        };
    }

    private String describe() {
        return atEnd ? "the end of the file" : GrammarParser.describe(current());
    }

    private static final class TooManyErrors extends RuntimeException {
        TooManyErrors() {
            super(null, null, false, false);
        }
    }

    void report(int line, String message) {
        for (CompileError.Problem p : errors) {
            if (p.line() == line) {
                return; // one error per line
            }
        }
        errors.add(new CompileError.Problem(line, message));
        if (errors.size() >= MAX_ERRORS) {
            throw new TooManyErrors();
        }
    }
}
