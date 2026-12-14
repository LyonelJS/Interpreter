import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * LL(1) recursive-descent parser: one method per rule in {@code grammar/DSL.ebnf}.
 * Each method looks only at the current token ({@code curr}) to choose what to do.
 *
 * <p>Besides syntax, the parser does the semantic checks that a context-free grammar
 * cannot express, using a symbol table (a stack of scopes, one per function or class):
 * calls to undefined functions, wrong argument counts, duplicate definitions,
 * {@code return} outside a function, and invalid class members.
 *
 * <p>Errors do not stop the parser. A syntax error is recorded, the parser skips to the
 * end of the line (panic-mode recovery) and continues, so one run reports every error.
 */
public class GrammarParser {
    private static final int MAX_ERRORS = 50;

    private final List<Token> tokens;
    private int pos;
    private Token curr;

    /** Errors found so far (lexical errors passed in, plus syntax and semantic errors). */
    protected final List<CompileError.Problem> errors = new ArrayList<>();

    /** Symbol table: one scope per function or class body, innermost last. */
    private final List<Map<String, Symbol>> scopes = new ArrayList<>();
    private int functionDepth = 0;

    private enum SymbolType { VARIABLE, FUNCTION, CLASS }

    private static final class Symbol {
        final SymbolType type;
        final int minArgs;
        final int maxArgs;

        Symbol(SymbolType type, int minArgs, int maxArgs) {
            this.type = type;
            this.minArgs = minArgs;
            this.maxArgs = maxArgs;
        }
    }

    /** Thrown on a syntax error; caught by {@link #statementList()} to recover. */
    private static final class SyntaxError extends RuntimeException {
        SyntaxError() {
            super(null, null, false, false);
        }
    }

    /** Thrown when there are too many errors to keep going. */
    private static final class TooManyErrors extends RuntimeException {
        TooManyErrors() {
            super(null, null, false, false);
        }
    }

    public GrammarParser(List<Token> tokens) {
        this.tokens = tokens;
        this.pos = 0;
        this.curr = tokens.get(0);
        scopes.add(new HashMap<>());
        Map<String, Symbol> globals = scopes.get(0);
        globals.put("input", new Symbol(SymbolType.FUNCTION, 0, 1));
        globals.put("range", new Symbol(SymbolType.FUNCTION, 1, 3));
        globals.put("int", new Symbol(SymbolType.FUNCTION, 1, 1));
        globals.put("float", new Symbol(SymbolType.FUNCTION, 1, 1));
    }

    // ------------------------------------------------------------------ helpers

    private void advance() {
        if (pos < tokens.size() - 1) {
            pos++;
        }
        curr = tokens.get(pos);
    }

    private boolean check(TokenType type) {
        return curr.type == type;
    }

    private boolean match(TokenType type) {
        if (curr.type == type) {
            advance();
            return true;
        }
        return false;
    }

    private Token expect(TokenType type, String what) {
        if (curr.type != type) {
            throw syntaxError(curr, "Expected " + what + " but found " + describe(curr) + ".");
        }
        Token t = curr;
        advance();
        return t;
    }

    private SyntaxError syntaxError(Token at, String message) {
        report(at.line, message);
        return new SyntaxError();
    }

    private void report(int line, String message) {
        for (CompileError.Problem p : errors) {
            if (p.line() == line) {
                return; // one error per line: later ones are usually caused by the first
            }
        }
        errors.add(new CompileError.Problem(line, message));
        if (errors.size() >= MAX_ERRORS) {
            throw new TooManyErrors();
        }
    }

    /** Words for a token in an error message. */
    static String describe(Token t) {
        return switch (t.type) {
            case NEWLINE -> "the end of the line";
            case EOF -> "the end of the file";
            case INDENT -> "an indented line";
            case DEDENT -> "the end of the block";
            case STRING -> "the text \"" + (t.value.length() > 20 ? t.value.substring(0, 20) + "…" : t.value) + "\"";
            case IDENTIFIER -> "the name '" + t.value + "'";
            case NUMBER -> "the number " + t.value;
            default -> "'" + t.value + "'";
        };
    }

    private Symbol lookup(String name) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            Symbol s = scopes.get(i).get(name);
            if (s != null) {
                return s;
            }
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

    // ------------------------------------------------------------------ pass 1: declarations

    /**
     * First pass over one statement list: finds every {@code def} and {@code class} in it
     * (and in nested if/while/for blocks, but not inside other functions or classes) and
     * declares their names, so they can be called before the line that defines them.
     * Two definitions with the same name in the same list are reported as an error.
     */
    private void predeclare() {
        Set<String> seenHere = new HashSet<>();
        int i = pos;
        int depth = 0;
        while (i < tokens.size()) {
            Token t = tokens.get(i);
            if (t.type == TokenType.EOF) {
                break;
            }
            if (t.type == TokenType.INDENT) {
                depth++;
            } else if (t.type == TokenType.DEDENT) {
                if (depth == 0) {
                    break;
                }
                depth--;
            } else if ((t.type == TokenType.DEF || t.type == TokenType.CLASS)
                    && i + 1 < tokens.size() && tokens.get(i + 1).type == TokenType.IDENTIFIER) {
                Token name = tokens.get(i + 1);
                if (depth == 0 && !seenHere.add(name.value)) {
                    report(name.line, "'" + name.value + "' is already defined in this block.");
                }
                if (t.type == TokenType.DEF) {
                    int params = countParameters(i + 2);
                    currentScope().put(name.value, new Symbol(SymbolType.FUNCTION, params, params));
                } else {
                    currentScope().put(name.value, new Symbol(SymbolType.CLASS, -1, -1));
                }
                i = skipDefinition(i);
                continue;
            }
            i++;
        }
    }

    /** Counts the parameters after a function name: {@code ( a , b )} gives 2; -1 if malformed. */
    private int countParameters(int i) {
        if (i >= tokens.size() || tokens.get(i).type != TokenType.LPAREN) {
            return -1;
        }
        int count = 0;
        for (i = i + 1; i < tokens.size(); i++) {
            TokenType type = tokens.get(i).type;
            if (type == TokenType.RPAREN) {
                return count;
            }
            if (type == TokenType.IDENTIFIER) {
                count++;
            } else if (type != TokenType.COMMA) {
                return -1;
            }
        }
        return -1;
    }

    /** Index just after a def/class header and its indented body. */
    private int skipDefinition(int i) {
        while (i < tokens.size() && tokens.get(i).type != TokenType.NEWLINE
                && tokens.get(i).type != TokenType.EOF) {
            i++;
        }
        if (i < tokens.size() && tokens.get(i).type == TokenType.NEWLINE) {
            i++;
        }
        if (i < tokens.size() && tokens.get(i).type == TokenType.INDENT) {
            int depth = 0;
            for (; i < tokens.size(); i++) {
                TokenType type = tokens.get(i).type;
                if (type == TokenType.INDENT) {
                    depth++;
                } else if (type == TokenType.DEDENT) {
                    depth--;
                    if (depth == 0) {
                        return i + 1;
                    }
                } else if (type == TokenType.EOF) {
                    return i;
                }
            }
        }
        return i;
    }

    // ------------------------------------------------------------------ program and blocks

    /** program = statement_list, EOF ; */
    public ASTNode program() {
        List<ASTNode> statements;
        try {
            statements = statementList();
            if (!check(TokenType.EOF)) {
                report(curr.line, "Unexpected " + describe(curr) + ".");
            }
        } catch (TooManyErrors e) {
            statements = List.of();
        }
        if (!errors.isEmpty()) {
            throw new CompileError(errors);
        }
        return new BlockNode(statements, 1);
    }

    /**
     * statement_list = { NEWLINE | statement } ;
     * Stops at DEDENT or EOF. Recovers from syntax errors (panic mode).
     */
    protected List<ASTNode> statementList() {
        predeclare();
        List<ASTNode> statements = new ArrayList<>();
        while (!check(TokenType.DEDENT) && !check(TokenType.EOF)) {
            if (match(TokenType.NEWLINE)) {
                continue;
            }
            int savedScopes = scopes.size();
            int savedFunctionDepth = functionDepth;
            try {
                ASTNode statement = statement();
                if (statement != null) {
                    statements.add(statement);
                }
            } catch (SyntaxError e) {
                while (scopes.size() > savedScopes) {
                    scopes.remove(scopes.size() - 1);
                }
                functionDepth = savedFunctionDepth;
                synchronize();
            }
        }
        return statements;
    }

    /**
     * Panic-mode recovery: skip to the end of the current line. If an indented block
     * follows (the body of a broken if/while/def header), parse it anyway so the errors
     * inside it are reported too, then throw its tree away.
     */
    private void synchronize() {
        while (!check(TokenType.NEWLINE) && !check(TokenType.DEDENT)
                && !check(TokenType.EOF) && !check(TokenType.INDENT)) {
            advance();
        }
        match(TokenType.NEWLINE);
        if (match(TokenType.INDENT)) {
            statementList();
            match(TokenType.DEDENT);
        }
    }

    /** block = NEWLINE, INDENT, statement_list, DEDENT ; */
    private BlockNode block(String after) {
        int line = curr.line;
        if (!check(TokenType.NEWLINE)) {
            throw syntaxError(curr, "Expected the end of the line after " + after + " but found " + describe(curr) + ".");
        }
        advance();
        if (!check(TokenType.INDENT)) {
            throw syntaxError(curr, "Expected an indented block after " + after + ".");
        }
        advance();
        List<ASTNode> statements = statementList();
        expect(TokenType.DEDENT, "the end of the block");
        return new BlockNode(statements, line);
    }

    // ------------------------------------------------------------------ statements

    /**
     * statement = simple_stmt, NEWLINE | compound_stmt ;
     * The current token alone decides which rule applies (its FIRST sets are disjoint).
     */
    private ASTNode statement() {
        switch (curr.type) {
            case IF: return ifStmt();
            case WHILE: return whileStmt();
            case FOR: return forStmt();
            case DEF: return funcDef();
            case CLASS: return classDef();
            case ELSE:
            case ELSEIF:
                throw syntaxError(curr, describe(curr) + " without a matching 'if'.");
            case INDENT:
                throw syntaxError(curr, "Unexpected indentation: this line is indented but no block was started.");
            default:
                ASTNode simple = simpleStmt();
                if (!check(TokenType.NEWLINE)) {
                    throw syntaxError(curr, "Expected the end of the line but found " + describe(curr) + ".");
                }
                advance();
                return simple;
        }
    }

    /** simple_stmt = print_stmt | return_stmt | expr_or_assign ; */
    private ASTNode simpleStmt() {
        if (check(TokenType.PRINT)) {
            return printStmt();
        }
        if (check(TokenType.RETURN)) {
            return returnStmt();
        }
        return exprOrAssign();
    }

    /** print_stmt = "print", expression ; */
    private ASTNode printStmt() {
        advance();
        return new PrintNode(expression());
    }

    /** return_stmt = "return", [ expression ] ; */
    private ASTNode returnStmt() {
        Token keyword = curr;
        advance();
        if (functionDepth == 0) {
            report(keyword.line, "'return' can only be used inside a function.");
        }
        ASTNode value = check(TokenType.NEWLINE) ? null : expression();
        return new ReturnNode(value, keyword.line);
    }

    /**
     * expr_or_assign = expression, [ assign_op, expression ] ;
     * Left factoring: an assignment and an expression both start with an expression,
     * so we parse that first and only then look for an assignment operator.
     */
    private ASTNode exprOrAssign() {
        ASTNode target = expression();
        if (!isAssignOp(curr.type)) {
            return target;
        }
        Token op = curr;
        advance();
        ASTNode value = expression();
        if (op.type != TokenType.EQUALS) {
            Token binary = switch (op.type) {
                case PLUS_EQUAL -> new Token(TokenType.PLUS, "+", op.line);
                case MINUS_EQUAL -> new Token(TokenType.MINUS, "-", op.line);
                case MULTIPLY_EQUAL -> new Token(TokenType.MULTIPLY, "*", op.line);
                default -> new Token(TokenType.DIVIDE, "/", op.line);
            };
            value = new BinaryOpNode(target, binary, value);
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

    private static boolean isAssignOp(TokenType type) {
        return type == TokenType.EQUALS || type == TokenType.PLUS_EQUAL || type == TokenType.MINUS_EQUAL
                || type == TokenType.MULTIPLY_EQUAL || type == TokenType.DIVIDE_EQUAL;
    }

    /** if_stmt = "if", expression, block, [ else_part ] ; */
    private ASTNode ifStmt() {
        advance();
        ASTNode condition = expression();
        BlockNode then = block("the if condition");
        ASTNode otherwise = elsePart();
        return new IfNode(condition, then, otherwise);
    }

    /** else_part = ELSE_IF, expression, block, [ else_part ] | "else", block ; */
    private ASTNode elsePart() {
        if (check(TokenType.ELSEIF)) {
            advance();
            ASTNode condition = expression();
            BlockNode then = block("the else if condition");
            return new IfNode(condition, then, elsePart());
        }
        if (check(TokenType.ELSE)) {
            advance();
            return block("'else'");
        }
        return null;
    }

    /** while_stmt = "while", expression, block ; */
    private ASTNode whileStmt() {
        advance();
        ASTNode condition = expression();
        return new WhileNode(condition, block("the while condition"));
    }

    /**
     * for_stmt = "for", IDENTIFIER, for_rest ;
     * for_rest = "in", expression, block | "=", expression, ",", expression, block ;
     */
    private ASTNode forStmt() {
        advance();
        Token loopVar = expect(TokenType.IDENTIFIER, "a loop variable name after 'for'");
        declareVariable(loopVar.value);
        if (match(TokenType.IN)) {
            ASTNode list = expression();
            return new ForEachNode(loopVar, list, block("the for header"));
        }
        if (match(TokenType.EQUALS)) {
            ASTNode start = expression();
            expect(TokenType.COMMA, "',' between the start and end values");
            ASTNode end = expression();
            return new ForNode(loopVar, start, end, block("the for header"));
        }
        throw syntaxError(curr, "Expected 'in' or '=' after the loop variable but found " + describe(curr) + ".");
    }

    /** func_def = ( "def" | "function" ), IDENTIFIER, "(", [ param_list ], ")", block ; */
    private ASTNode funcDef() {
        advance();
        Token name = expect(TokenType.IDENTIFIER, "a function name");
        expect(TokenType.LPAREN, "'(' after the function name");
        List<Token> parameters = new ArrayList<>();
        if (!check(TokenType.RPAREN)) {
            paramList(parameters);
        }
        expect(TokenType.RPAREN, "')' after the parameters");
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
            body = block("the function header");
        } finally {
            functionDepth--;
            scopes.remove(scopes.size() - 1);
        }
        return new FunctionDefinitionNode(name, parameters, body);
    }

    /** param_list = IDENTIFIER, [ ",", [ param_list ] ] ; (a trailing comma is allowed) */
    private void paramList(List<Token> parameters) {
        parameters.add(expect(TokenType.IDENTIFIER, "a parameter name"));
        if (match(TokenType.COMMA) && check(TokenType.IDENTIFIER)) {
            paramList(parameters);
        }
    }

    /** class_def = "class", IDENTIFIER, block ; members are checked here (methods and fields only). */
    private ASTNode classDef() {
        advance();
        Token name = expect(TokenType.IDENTIFIER, "a class name");
        currentScope().put(name.value, new Symbol(SymbolType.CLASS, -1, -1));
        scopes.add(new HashMap<>());
        BlockNode body;
        try {
            body = block("the class name");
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

    /** expression = or_expr ; */
    private ASTNode expression() {
        return orExpr();
    }

    /** or_expr = and_expr, { "or", and_expr } ; */
    private ASTNode orExpr() {
        ASTNode node = andExpr();
        while (check(TokenType.OR)) {
            Token op = curr;
            advance();
            node = new BinaryOpNode(node, op, andExpr());
        }
        return node;
    }

    /** and_expr = equality, { "and", equality } ; */
    private ASTNode andExpr() {
        ASTNode node = equality();
        while (check(TokenType.AND)) {
            Token op = curr;
            advance();
            node = new BinaryOpNode(node, op, equality());
        }
        return node;
    }

    /** equality = comparison, { ( "==" | "!=" ), comparison } ; */
    private ASTNode equality() {
        ASTNode node = comparison();
        while (check(TokenType.EQUAL_EQUAL) || check(TokenType.NOTEQUAL)) {
            Token op = curr;
            advance();
            node = new BinaryOpNode(node, op, comparison());
        }
        return node;
    }

    /** comparison = term, { ( ">" | ">=" | "<" | "<=" | "in" ), term } ; */
    private ASTNode comparison() {
        ASTNode node = term();
        while (check(TokenType.GREATER) || check(TokenType.GREATER_EQUAL) || check(TokenType.LESS)
                || check(TokenType.LESS_EQUAL) || check(TokenType.IN)) {
            Token op = curr;
            advance();
            node = new BinaryOpNode(node, op, term());
        }
        return node;
    }

    /** term = factor, { ( "+" | "-" ), factor } ; */
    private ASTNode term() {
        ASTNode node = factor();
        while (check(TokenType.PLUS) || check(TokenType.MINUS)) {
            Token op = curr;
            advance();
            node = new BinaryOpNode(node, op, factor());
        }
        return node;
    }

    /** factor = unary, { ( "*" | "/" | "%" ), unary } ; */
    private ASTNode factor() {
        ASTNode node = unary();
        while (check(TokenType.MULTIPLY) || check(TokenType.DIVIDE) || check(TokenType.MODULO)) {
            Token op = curr;
            advance();
            node = new BinaryOpNode(node, op, unary());
        }
        return node;
    }

    /** unary = ( "+" | "-" | "not" ), unary | postfix ; */
    private ASTNode unary() {
        if (check(TokenType.PLUS) || check(TokenType.MINUS) || check(TokenType.NOT)) {
            Token op = curr;
            advance();
            return new UnaryOpNode(op, unary());
        }
        return postfix();
    }

    /**
     * postfix = primary, { suffix } ;
     * suffix  = ".", IDENTIFIER, [ arguments ] | "[", subscript, "]" ;
     */
    private ASTNode postfix() {
        ASTNode node = primary();
        while (true) {
            if (check(TokenType.DOT)) {
                advance();
                Token name = expect(TokenType.IDENTIFIER, "a field or method name after '.'");
                if (check(TokenType.LPAREN)) {
                    node = new MethodCallNode(node, name, arguments());
                } else {
                    node = new FieldAccessNode(node, name);
                }
            } else if (check(TokenType.LBRACKET)) {
                advance();
                node = subscript(node);
                expect(TokenType.RBRACKET, "']'");
            } else {
                return node;
            }
        }
    }

    /**
     * subscript  = expression, [ slice_tail ] | slice_tail ;
     * slice_tail = ":", [ expression ], [ ":", [ expression ] ] ;
     */
    private ASTNode subscript(ASTNode target) {
        ASTNode start = null;
        if (!check(TokenType.COLON)) {
            start = expression();
            if (!check(TokenType.COLON)) {
                return new IndexNode(target, start);
            }
        }
        advance(); // ':'
        ASTNode end = null;
        ASTNode step = null;
        if (!check(TokenType.COLON) && !check(TokenType.RBRACKET)) {
            end = expression();
        }
        if (match(TokenType.COLON) && !check(TokenType.RBRACKET)) {
            step = expression();
        }
        return new SliceNode(target, start, end, step);
    }

    /**
     * primary = NUMBER | STRING | "true" | "false" | IDENTIFIER, [ arguments ]
     *         | "(", expression, ")" | list_literal ;
     */
    private ASTNode primary() {
        Token t = curr;
        switch (t.type) {
            case NUMBER:
                advance();
                return new NumberNode(t);
            case STRING:
                advance();
                return new StringNode(t);
            case TRUE:
            case FALSE:
                advance();
                return new BooleanNode(t);
            case IDENTIFIER:
                advance();
                if (check(TokenType.LPAREN)) {
                    return callOrNew(t);
                }
                return new IdentifierNode(t);
            case LPAREN:
                advance();
                ASTNode inner = expression();
                expect(TokenType.RPAREN, "')' to close '('");
                return inner;
            case LBRACKET:
                return listLiteral();
            default:
                throw syntaxError(t, "Expected a value or expression but found " + describe(t) + ".");
        }
    }

    /**
     * IDENTIFIER followed by arguments: a function call, or a new object when the name is a class.
     * The symbol table decides, and checks that the name exists and the argument count fits.
     */
    private ASTNode callOrNew(Token name) {
        List<ASTNode> args = arguments();
        Symbol symbol = lookup(name.value);
        if (symbol == null) {
            String hint = closestName(name.value);
            report(name.line, "Function '" + name.value + "' is not defined."
                    + (hint != null ? " Did you mean '" + hint + "'?" : ""));
        } else if (symbol.type == SymbolType.CLASS) {
            return new ObjectCreationNode(name, args);
        } else if (symbol.type == SymbolType.FUNCTION && symbol.minArgs >= 0
                && (args.size() < symbol.minArgs || args.size() > symbol.maxArgs)) {
            String expected = symbol.minArgs == symbol.maxArgs
                    ? String.valueOf(symbol.minArgs)
                    : symbol.minArgs + " to " + symbol.maxArgs;
            report(name.line, "'" + name.value + "' expects " + expected + " argument"
                    + (symbol.maxArgs == 1 ? "" : "s") + " but got " + args.size() + ".");
        }
        return new FunctionCallNode(name, args);
    }

    /**
     * arguments = "(", [ arg_list ], ")" ;
     * arg_list  = expression, [ ",", [ arg_list ] ] ;   (a trailing comma is allowed)
     */
    private List<ASTNode> arguments() {
        expect(TokenType.LPAREN, "'('");
        List<ASTNode> args = new ArrayList<>();
        while (!check(TokenType.RPAREN)) {
            args.add(expression());
            if (!match(TokenType.COMMA)) {
                break;
            }
        }
        expect(TokenType.RPAREN, "')' to close the argument list");
        return args;
    }

    /** list_literal = "[", [ expression, { ",", expression } ], "]" ; */
    private ASTNode listLiteral() {
        Token open = expect(TokenType.LBRACKET, "'['");
        List<ASTNode> elements = new ArrayList<>();
        if (!check(TokenType.RBRACKET)) {
            elements.add(expression());
            while (match(TokenType.COMMA)) {
                elements.add(expression());
            }
        }
        expect(TokenType.RBRACKET, "']' to close the list");
        ListNode list = new ListNode(elements);
        list.line = open.line;
        return list;
    }

    /** The defined name closest in spelling (edit distance at most 2), for "did you mean". */
    private String closestName(String name) {
        String best = null;
        int bestDistance = 3;
        for (Map<String, Symbol> scope : scopes) {
            for (Map.Entry<String, Symbol> e : scope.entrySet()) {
                if (e.getValue().type == SymbolType.VARIABLE) {
                    continue;
                }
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
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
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
}
