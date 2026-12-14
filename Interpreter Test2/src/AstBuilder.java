import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The semantic actions of the grammar-driven parser: turns a parse tree into the AST that
 * the interpreter and the VM run, and does the symbol-table checks (undefined functions,
 * argument counts, duplicate definitions, 'return' outside a function, class members).
 *
 * <p>The grammar decides the syntax; this class decides what each rule <em>means</em>, keyed
 * by rule name (like the actions in a yacc or ANTLR grammar). Children are found by kind
 * (an expression, a block, a name), not by position, and keywords and punctuation are
 * ignored. So the grammar can rename keywords, add or remove punctuation (for example a
 * ':' after an if condition) or reorder parts without any change here. A new rule with a
 * single sub-rule passes its value through; a rule with new meaning needs a case here.
 *
 * <p>The helper rules the analyzer makes for [ ], { } and ( ) are spliced into their parent,
 * so each case sees the children exactly as they are written in the EBNF rule.
 */
public final class AstBuilder {
    private final GrammarAnalyzer g;
    private final List<CompileError.Problem> errors;

    private final List<Map<String, Symbol>> scopes = new ArrayList<>();
    private int functionDepth = 0;

    private enum SymbolType { VARIABLE, FUNCTION, CLASS }

    private record Symbol(SymbolType type, int minArgs, int maxArgs) {}

    private static final Set<String> BINARY_RULES =
            Set.of("or_expr", "and_expr", "equality", "comparison", "term", "factor");

    /** Rules whose parts are read as if they were written in the rule that uses them. */
    private static final Set<String> INLINE_RULES = Set.of("for_rest", "slice_tail", "assign_op");

    AstBuilder(GrammarAnalyzer g, List<CompileError.Problem> errors) {
        this.g = g;
        this.errors = errors;
        Map<String, Symbol> globals = new HashMap<>();
        globals.put("input", new Symbol(SymbolType.FUNCTION, 0, 1));
        globals.put("range", new Symbol(SymbolType.FUNCTION, 1, 3));
        globals.put("int", new Symbol(SymbolType.FUNCTION, 1, 1));
        globals.put("float", new Symbol(SymbolType.FUNCTION, 1, 1));
        scopes.add(globals);
    }

    public ASTNode build(GrammarDrivenParser.ParseNode tree) {
        try {
            return node(tree);
        } catch (MissingMeaning e) {
            report(0, e.getMessage());
            return new BlockNode(List.of(), 1);
        }
    }

    // ------------------------------------------------------------------ parse tree helpers

    private boolean isHelper(GrammarDrivenParser.ParseNode n) {
        return !n.isLeaf() && g.helperOrigin(n.symbol) != null;
    }

    /** The children of a node as written in its EBNF rule: helper rules spliced in. */
    private List<GrammarDrivenParser.ParseNode> items(GrammarDrivenParser.ParseNode n, Set<String> inline) {
        List<GrammarDrivenParser.ParseNode> out = new ArrayList<>();
        for (GrammarDrivenParser.ParseNode c : n.children) {
            if (isHelper(c) || (!c.isLeaf() && inline.contains(c.symbol))) {
                out.addAll(items(c, inline));
            } else {
                out.add(c);
            }
        }
        return out;
    }

    private List<GrammarDrivenParser.ParseNode> items(GrammarDrivenParser.ParseNode n) {
        return items(n, INLINE_RULES);
    }

    private static List<GrammarDrivenParser.ParseNode> rules(List<GrammarDrivenParser.ParseNode> items) {
        List<GrammarDrivenParser.ParseNode> out = new ArrayList<>();
        for (GrammarDrivenParser.ParseNode c : items) {
            if (!c.isLeaf()) out.add(c);
        }
        return out;
    }

    private static GrammarDrivenParser.ParseNode find(List<GrammarDrivenParser.ParseNode> items, String symbol) {
        for (GrammarDrivenParser.ParseNode c : items) {
            if (c.symbol.equals(symbol)) return c;
        }
        return null;
    }

    /** Sub-rules that are expressions (not blocks, else parts or parameter lists). */
    private static List<GrammarDrivenParser.ParseNode> expressions(List<GrammarDrivenParser.ParseNode> items) {
        List<GrammarDrivenParser.ParseNode> out = new ArrayList<>();
        for (GrammarDrivenParser.ParseNode c : items) {
            if (!c.isLeaf() && !Set.of("block", "else_part", "param_list", "arguments", "statement_list").contains(c.symbol)) {
                out.add(c);
            }
        }
        return out;
    }

    private static Token firstToken(GrammarDrivenParser.ParseNode n) {
        if (n.isLeaf()) return n.token;
        for (GrammarDrivenParser.ParseNode c : n.children) {
            Token t = firstToken(c);
            if (t != null) return t;
        }
        return null;
    }

    private static Token leaf(List<GrammarDrivenParser.ParseNode> items, String terminal) {
        for (GrammarDrivenParser.ParseNode c : items) {
            if (c.isLeaf() && c.symbol.equals(terminal)) return c.token;
        }
        return null;
    }

    private static final class MissingMeaning extends RuntimeException {
        MissingMeaning(String message) {
            super(message, null, false, false);
        }
    }

    // ------------------------------------------------------------------ one node

    private ASTNode node(GrammarDrivenParser.ParseNode n) {
        List<GrammarDrivenParser.ParseNode> items = items(n);
        if (BINARY_RULES.contains(n.symbol)) {
            return binary(n.symbol, items);
        }
        switch (n.symbol) {
            case "program": {
                GrammarDrivenParser.ParseNode list = find(items, "statement_list");
                return new BlockNode(list == null ? List.of() : statements(list), 1);
            }
            case "block":
                return block(n);
            case "print_stmt":
                return new PrintNode(node(expressions(items).get(0)));
            case "return_stmt": {
                Token keyword = firstToken(n);
                if (functionDepth == 0) {
                    report(keyword.line, "'return' can only be used inside a function.");
                }
                List<GrammarDrivenParser.ParseNode> values = expressions(items);
                return new ReturnNode(values.isEmpty() ? null : node(values.get(0)), keyword.line);
            }
            case "expr_or_assign":
                return exprOrAssign(items);
            case "if_stmt":
            case "else_part":
                return ifOrElse(items);
            case "while_stmt":
                return new WhileNode(node(expressions(items).get(0)), block(find(items, "block")));
            case "for_stmt":
                return forStmt(items);
            case "func_def":
                return funcDef(items);
            case "class_def":
                return classDef(items);
            case "unary":
                if (items.get(0).isLeaf()) {
                    Token op = operator(items.get(0).token, "unary");
                    return new UnaryOpNode(op, node(rules(items).get(0)));
                }
                return node(rules(items).get(0));
            case "postfix":
                return postfix(items);
            case "primary":
                return primary(items);
            case "list_literal": {
                List<ASTNode> elements = new ArrayList<>();
                for (GrammarDrivenParser.ParseNode c : expressions(items)) {
                    elements.add(node(c));
                }
                ListNode list = new ListNode(elements);
                list.line = firstToken(n).line;
                return list;
            }
            default: {
                // A rule that only wraps another (statement, expression, simple_stmt, ...).
                List<GrammarDrivenParser.ParseNode> sub = rules(items);
                if (sub.size() == 1) {
                    return node(sub.get(0));
                }
                throw new MissingMeaning("The grammar rule '" + n.symbol + "' has no meaning yet: add a case for it in AstBuilder.");
            }
        }
    }

    private List<ASTNode> statements(GrammarDrivenParser.ParseNode list) {
        predeclare(list);
        List<ASTNode> out = new ArrayList<>();
        for (GrammarDrivenParser.ParseNode c : rules(items(list))) {
            if (!c.complete) {
                continue; // a statement with a syntax error, already reported
            }
            ASTNode s = node(c);
            if (s != null) out.add(s);
        }
        return out;
    }

    private BlockNode block(GrammarDrivenParser.ParseNode n) {
        List<GrammarDrivenParser.ParseNode> items = items(n);
        GrammarDrivenParser.ParseNode list = find(items, "statement_list");
        return new BlockNode(list == null ? List.of() : statements(list), firstToken(n).line);
    }

    // ------------------------------------------------------------------ statements

    private ASTNode exprOrAssign(List<GrammarDrivenParser.ParseNode> items) {
        List<GrammarDrivenParser.ParseNode> exprs = expressions(items);
        ASTNode target = node(exprs.get(0));
        Token op = null;
        for (GrammarDrivenParser.ParseNode c : items) {
            if (c.isLeaf()) op = c.token;
        }
        if (op == null || exprs.size() < 2) {
            return target;
        }
        ASTNode value = node(exprs.get(1));
        if (!op.value.equals("=")) {
            String symbol = op.value.substring(0, 1);
            TokenType type = switch (symbol) {
                case "+" -> TokenType.PLUS;
                case "-" -> TokenType.MINUS;
                case "*" -> TokenType.MULTIPLY;
                default -> TokenType.DIVIDE;
            };
            value = new BinaryOpNode(target, new Token(type, symbol, op.line), value);
        }
        if (target instanceof IdentifierNode id) {
            declareVariable(id.identifier.value);
            return new AssignmentNode(value, id.identifier);
        }
        if (target instanceof IndexNode) {
            return new IndexAssignmentNode(target, value);
        }
        if (target instanceof FieldAccessNode field) {
            return new FieldAssignmentNode(field.target, field.fieldName, value);
        }
        report(op.line, "Can't assign to this: the left side of '" + op.value
                + "' must be a variable, a list element or a field.");
        return target;
    }

    /** if_stmt, and else_part: with a condition it is another if, without one it is the else block. */
    private ASTNode ifOrElse(List<GrammarDrivenParser.ParseNode> items) {
        List<GrammarDrivenParser.ParseNode> exprs = expressions(items);
        GrammarDrivenParser.ParseNode body = find(items, "block");
        if (exprs.isEmpty()) {
            return block(body);
        }
        ASTNode condition = node(exprs.get(0));
        BlockNode then = block(body);
        GrammarDrivenParser.ParseNode elsePart = find(items, "else_part");
        return new IfNode(condition, then, elsePart == null ? null : node(elsePart));
    }

    /** for x in list ... (one expression) or for x = start, end ... (two). */
    private ASTNode forStmt(List<GrammarDrivenParser.ParseNode> items) {
        Token loopVar = leaf(items, "IDENTIFIER");
        declareVariable(loopVar.value);
        List<GrammarDrivenParser.ParseNode> exprs = expressions(items);
        if (exprs.size() == 1) {
            ASTNode list = node(exprs.get(0));
            return new ForEachNode(loopVar, list, block(find(items, "block")));
        }
        ASTNode start = node(exprs.get(0));
        ASTNode end = node(exprs.get(1));
        return new ForNode(loopVar, start, end, block(find(items, "block")));
    }

    private ASTNode funcDef(List<GrammarDrivenParser.ParseNode> items) {
        Token name = leaf(items, "IDENTIFIER");
        List<Token> parameters = new ArrayList<>();
        GrammarDrivenParser.ParseNode params = find(items, "param_list");
        if (params != null) {
            collectNames(params, parameters);
        }
        currentScope().put(name.value, new Symbol(SymbolType.FUNCTION, parameters.size(), parameters.size()));
        Map<String, Symbol> functionScope = new HashMap<>();
        for (Token p : parameters) {
            if (functionScope.put(p.value, new Symbol(SymbolType.VARIABLE, -1, -1)) != null) {
                report(p.line, "Parameter '" + p.value + "' appears twice in '" + name.value + "'.");
            }
        }
        scopes.add(functionScope);
        functionDepth++;
        BlockNode body;
        try {
            body = block(find(items, "block"));
        } finally {
            functionDepth--;
            scopes.remove(scopes.size() - 1);
        }
        return new FunctionDefinitionNode(name, parameters, body);
    }

    private static void collectNames(GrammarDrivenParser.ParseNode n, List<Token> out) {
        if (n.isLeaf()) {
            if (n.symbol.equals("IDENTIFIER")) out.add(n.token);
            return;
        }
        for (GrammarDrivenParser.ParseNode c : n.children) {
            collectNames(c, out);
        }
    }

    private ASTNode classDef(List<GrammarDrivenParser.ParseNode> items) {
        Token name = leaf(items, "IDENTIFIER");
        currentScope().put(name.value, new Symbol(SymbolType.CLASS, -1, -1));
        scopes.add(new HashMap<>());
        BlockNode body;
        try {
            body = block(find(items, "block"));
        } finally {
            scopes.remove(scopes.size() - 1);
        }
        for (ASTNode member : body.statements) {
            if (!(member instanceof FunctionDefinitionNode) && !(member instanceof AssignmentNode)) {
                report(member.line, "A class body can only contain methods (def) and fields (name = value).");
            }
        }
        return new ClassDefinitionNode(name, body.statements);
    }

    // ------------------------------------------------------------------ expressions

    /** operand { operator operand }, folded to the left. */
    private ASTNode binary(String rule, List<GrammarDrivenParser.ParseNode> items) {
        ASTNode result = null;
        Token op = null;
        for (GrammarDrivenParser.ParseNode c : items) {
            if (c.isLeaf()) {
                op = operator(c.token, rule);
            } else if (result == null) {
                result = node(c);
            } else {
                result = new BinaryOpNode(result, op, node(c));
            }
        }
        return result;
    }

    /**
     * The operator a token stands for. A symbol means itself; a word the grammar chose
     * (say "dan" for "and") takes the meaning of the word operator of its rule.
     */
    private static Token operator(Token t, String rule) {
        if (t.type != TokenType.IDENTIFIER) {
            return t;
        }
        return switch (rule) {
            case "or_expr" -> new Token(TokenType.OR, "or", t.line);
            case "and_expr" -> new Token(TokenType.AND, "and", t.line);
            case "comparison" -> new Token(TokenType.IN, "in", t.line);
            case "unary" -> new Token(TokenType.NOT, "not", t.line);
            default -> t;
        };
    }

    private ASTNode postfix(List<GrammarDrivenParser.ParseNode> items) {
        List<GrammarDrivenParser.ParseNode> parts = rules(items);
        ASTNode result = node(parts.get(0));
        for (int i = 1; i < parts.size(); i++) {
            List<GrammarDrivenParser.ParseNode> suffix = items(parts.get(i));
            Token name = leaf(suffix, "IDENTIFIER");
            if (name != null) {
                GrammarDrivenParser.ParseNode args = find(suffix, "arguments");
                result = args != null
                        ? new MethodCallNode(result, name, arguments(args))
                        : new FieldAccessNode(result, name);
            } else {
                result = subscript(result, find(suffix, "subscript"));
            }
        }
        return result;
    }

    /** expression → index; with ':' → slice [start : end : step]. */
    private ASTNode subscript(ASTNode target, GrammarDrivenParser.ParseNode n) {
        ASTNode[] parts = new ASTNode[3];
        int slot = 0;
        boolean slice = false;
        for (GrammarDrivenParser.ParseNode c : items(n)) {
            if (c.isLeaf()) {
                slice = true;
                slot++;
            } else if (slot < 3) {
                parts[slot] = node(c);
            }
        }
        if (!slice) {
            return new IndexNode(target, parts[0]);
        }
        return new SliceNode(target, parts[0], parts[1], parts[2]);
    }

    private ASTNode primary(List<GrammarDrivenParser.ParseNode> items) {
        GrammarDrivenParser.ParseNode first = items.get(0);
        if (!first.isLeaf()) {
            return node(first); // list_literal
        }
        Token t = first.token;
        switch (first.symbol) {
            case "NUMBER":
                return new NumberNode(t);
            case "STRING":
                return new StringNode(t);
            case "IDENTIFIER": {
                GrammarDrivenParser.ParseNode args = find(items, "arguments");
                return args == null ? new IdentifierNode(t) : callOrNew(t, arguments(args));
            }
            default:
                List<GrammarDrivenParser.ParseNode> inner = rules(items);
                if (!inner.isEmpty()) {
                    return node(inner.get(0)); // ( expression )
                }
                // A keyword on its own is a boolean: the first one in the rule means true.
                boolean value = first.symbol.equals(booleanWords().get(0));
                return new BooleanNode(new Token(value ? TokenType.TRUE : TokenType.FALSE,
                        String.valueOf(value), t.line));
        }
    }

    private List<String> booleans;

    /** The keyword literals of the primary rule, in the order they are written ("true", "false"). */
    private List<String> booleanWords() {
        if (booleans == null) {
            booleans = new ArrayList<>();
            for (GrammarAnalyzer.Production p : g.productions()) {
                if (p.head().equals("primary") && p.body().size() == 1 && p.body().get(0).startsWith("\"")) {
                    booleans.add(p.body().get(0));
                }
            }
            if (booleans.isEmpty()) booleans.add("\"true\"");
        }
        return booleans;
    }

    private List<ASTNode> arguments(GrammarDrivenParser.ParseNode n) {
        List<ASTNode> args = new ArrayList<>();
        collectArguments(n, args);
        return args;
    }

    private void collectArguments(GrammarDrivenParser.ParseNode n, List<ASTNode> out) {
        for (GrammarDrivenParser.ParseNode c : items(n)) {
            if (c.isLeaf()) continue;
            if (c.symbol.equals("arg_list")) {
                collectArguments(c, out);
            } else {
                out.add(node(c));
            }
        }
    }

    // ------------------------------------------------------------------ symbol table

    private Symbol lookup(String name) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            Symbol s = scopes.get(i).get(name);
            if (s != null) return s;
        }
        return null;
    }

    private Map<String, Symbol> currentScope() {
        return scopes.get(scopes.size() - 1);
    }

    private void declareVariable(String name) {
        if (lookup(name) == null) {
            currentScope().put(name, new Symbol(SymbolType.VARIABLE, -1, -1));
        }
    }

    /**
     * Declares every def and class of a statement list before its statements are built, so
     * a function can be called above the line that defines it. Looks into the blocks of
     * if/while/for, but not into other functions or classes.
     */
    private void predeclare(GrammarDrivenParser.ParseNode list) {
        predeclare(list, new HashSet<>(), 0);
    }

    private void predeclare(GrammarDrivenParser.ParseNode n, Set<String> seenHere, int depth) {
        for (GrammarDrivenParser.ParseNode c : n.children) {
            if (c.isLeaf()) continue;
            if (c.symbol.equals("func_def") || c.symbol.equals("class_def")) {
                List<GrammarDrivenParser.ParseNode> items = items(c);
                Token name = leaf(items, "IDENTIFIER");
                if (name == null) continue;
                if (depth == 0 && !seenHere.add(name.value)) {
                    report(name.line, "'" + name.value + "' is already defined in this block.");
                }
                if (c.symbol.equals("func_def")) {
                    int params = -1;
                    if (c.complete) {
                        List<Token> names = new ArrayList<>();
                        GrammarDrivenParser.ParseNode p = find(items, "param_list");
                        if (p != null) collectNames(p, names);
                        params = names.size();
                    }
                    currentScope().put(name.value, new Symbol(SymbolType.FUNCTION, params, params));
                } else {
                    currentScope().put(name.value, new Symbol(SymbolType.CLASS, -1, -1));
                }
            } else {
                predeclare(c, seenHere, c.symbol.equals("block") ? depth + 1 : depth);
            }
        }
    }

    private ASTNode callOrNew(Token name, List<ASTNode> args) {
        Symbol symbol = lookup(name.value);
        if (symbol == null) {
            String hint = closestName(name.value);
            report(name.line, "Function '" + name.value + "' is not defined."
                    + (hint != null ? " Did you mean '" + hint + "'?" : ""));
        } else if (symbol.type() == SymbolType.CLASS) {
            return new ObjectCreationNode(name, args);
        } else if (symbol.type() == SymbolType.FUNCTION && symbol.minArgs() >= 0
                && (args.size() < symbol.minArgs() || args.size() > symbol.maxArgs())) {
            String expected = symbol.minArgs() == symbol.maxArgs()
                    ? String.valueOf(symbol.minArgs())
                    : symbol.minArgs() + " to " + symbol.maxArgs();
            report(name.line, "'" + name.value + "' expects " + expected + " argument"
                    + (symbol.maxArgs() == 1 ? "" : "s") + " but got " + args.size() + ".");
        }
        return new FunctionCallNode(name, args);
    }

    private String closestName(String name) {
        String best = null;
        int bestDistance = 3;
        for (Map<String, Symbol> scope : scopes) {
            for (Map.Entry<String, Symbol> e : scope.entrySet()) {
                if (e.getValue().type() == SymbolType.VARIABLE) continue;
                int d = editDistance(name, e.getKey());
                if (d < bestDistance) {
                    bestDistance = d;
                    best = e.getKey();
                }
            }
        }
        return best;
    }

    private static int editDistance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = cur;
            cur = tmp;
        }
        return prev[b.length()];
    }

    private void report(int line, String message) {
        for (CompileError.Problem p : errors) {
            if (p.line() == line) return;
        }
        if (errors.size() < 50) {
            errors.add(new CompileError.Problem(line, message));
        }
    }
}
