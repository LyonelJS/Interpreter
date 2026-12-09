import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Recursive-descent parser — one method per rule in {@code grammar/DSL.ebnf}.
 * Rule names are listed in {@link GrammarRule}.
 */
public class GrammarParser {
    private final List<Token> tokens;
    private int pos;
    private Token curr;

    private final List<HashMap<String, Symbol>> scopes = new ArrayList<>();

    private static class Symbol {
        String name;
        SymbolType type;
        int paramCount;

        Symbol(String name, SymbolType type, int paramCount) {
            this.name = name;
            this.type = type;
            this.paramCount = paramCount;
        }
    }

    private enum SymbolType {
        VARIABLE,
        FUNCTION,
        CLASS
    }

    public GrammarParser(List<Token> tokens) {
        this.tokens = tokens;
        this.pos = 0;
        this.curr = tokens.get(pos);
        enterScope();
        defineBuiltInFunctions();
    }

    private void defineBuiltInFunctions() {
        scopes.getLast().put("input", new Symbol("input", SymbolType.FUNCTION, 1));
        scopes.getLast().put("range", new Symbol("range", SymbolType.FUNCTION, 2));
        scopes.getLast().put("int", new Symbol("int", SymbolType.FUNCTION, 1));
        scopes.getLast().put("float", new Symbol("float", SymbolType.FUNCTION, 1));

    }

    private void enterScope() {
        scopes.add(new HashMap<>());
    }

    private void exitScope() {
        scopes.removeLast();
    }

    private Symbol lookup(String name) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            if (scopes.get(i).containsKey(name)) {
                return scopes.get(i).get(name);
            }
        }
        return null;
    }
    private RuntimeException error(Token token, String message) {
        return new RuntimeException("Error at line " + token.line + ": " + message);
    }
    private void defineVariable(String name) {
        HashMap<String, Symbol> currentScope = scopes.getLast();
        if (currentScope.containsKey(name)) {
            throw error(curr, "Semantic error: Variable '" + name + "' is already defined in this scope.");
        }
        currentScope.put(name, new Symbol(name, SymbolType.VARIABLE, 0));
    }

    private void defineFunction(String name, int paramCount) {
        HashMap<String, Symbol> currentScope = scopes.getLast();
        if (currentScope.containsKey(name)) {
            throw error(curr, "Semantic error: Function '" + name + "' is already defined in this scope.");
        }
        currentScope.put(name, new Symbol(name, SymbolType.FUNCTION, paramCount));
    }

    private void defineClass(String name) {
        HashMap<String, Symbol> currentScope = scopes.getLast();
        if (currentScope.containsKey(name)) {
            throw error(curr, "Semantic error: Class '" + name + "' is already defined in this scope.");
        }
        currentScope.put(name, new Symbol(name, SymbolType.CLASS, 0));
    }

    private void advance() {
        pos++;
        if (pos < tokens.size()) {
            curr = tokens.get(pos);
        }
    }

    private boolean match(TokenType type) {
        if (curr.type == type) {
            advance();
            return true;
        }
        return false;
    }

    private void expect(TokenType type, String errorMessage) {
        if (curr.type != type) {
            throw error(curr, errorMessage + " Found: " + curr.value + " at line " + curr.line + ".");
        }
        advance();
    }

    private void skipNewlines() {
        while (curr.type == TokenType.NEWLINE) {
            advance();
        }
    }

    /** {@link GrammarRule#PROGRAM} */
    public ASTNode program() {
        skipNewlines();
        List<ASTNode> statements = new ArrayList<>();
        while (curr.type != TokenType.EOF) {
            ASTNode stmt = statement();
            if (stmt != null) {
                statements.add(stmt);
            }
            skipNewlines();
        }
        return new BlockNode(statements);
    }

    /** {@link GrammarRule#BLOCK_BODY} */
    protected ASTNode blockBody() {
        List<ASTNode> bodyStatements = new ArrayList<>();
        skipNewlines();
        while (curr.type != TokenType.DEDENT && curr.type != TokenType.EOF) {
            bodyStatements.add(statement());
            skipNewlines();
        }
        return new BlockNode(bodyStatements);
    }

    private ASTNode returnStmt() {
        advance();
        ASTNode expr = expression();
        return new ReturnNode(expr);
    }

    private ASTNode statement() {
        if (curr.type == TokenType.PRINT) {
            return printStmt();
        } else if (curr.type == TokenType.IF) {
            return ifStmt();
        } else if (curr.type == TokenType.WHILE) {
            return whileStmt();
        } else if (curr.type == TokenType.FOR) {
            return forStmt();
        } else if (curr.type == TokenType.DEF) {
            return funcDef();
        } else if (curr.type == TokenType.CLASS) {
            return classDef();
        } else if (curr.type == TokenType.RETURN) {
            return returnStmt();
        } else {
            ASTNode expr = expression();
            if (curr.type == TokenType.EQUALS ||
                    curr.type == TokenType.PLUS_EQUAL ||
                    curr.type == TokenType.MINUS_EQUAL ||
                    curr.type == TokenType.MULTIPLY_EQUAL ||
                    curr.type == TokenType.DIVIDE_EQUAL) {

                if (!(expr instanceof IdentifierNode || expr instanceof IndexNode || expr instanceof FieldAccessNode)) {
                    throw error(curr, "Invalid assignment target.");
                }

                Token op = curr;
                advance();

                ASTNode right = expression();

                if (op.type != TokenType.EQUALS) {
                    Token binaryOp;
                    if (op.type == TokenType.PLUS_EQUAL) {
                        binaryOp = new Token(TokenType.PLUS, "+");
                    } else if (op.type == TokenType.MINUS_EQUAL) {
                        binaryOp = new Token(TokenType.MINUS, "-");
                    } else if (op.type == TokenType.MULTIPLY_EQUAL) {
                        binaryOp = new Token(TokenType.MULTIPLY, "*");
                    } else if (op.type == TokenType.DIVIDE_EQUAL) {
                        binaryOp = new Token(TokenType.DIVIDE, "/");
                    } else {
                        throw error(curr, "Unknown compound assignment operator: " + op.type);
                    }
                    right = new BinaryOpNode(expr, binaryOp, right);
                }

                if (expr instanceof IdentifierNode) {
                    IdentifierNode idNode = (IdentifierNode) expr;
                    if (lookup(idNode.identifier.value) == null) {
                        defineVariable(idNode.identifier.value);
                    }
                    return new AssignmentNode(right, idNode.identifier);
                } else {
                    return new IndexAssignmentNode(expr, right);
                }
            }
            return expr;
        }
    }

    private ASTNode printStmt() {
        advance();
        ASTNode expr = expression();
        return new PrintNode(expr);
    }

    private ASTNode listLiteral() {
        expect(TokenType.LBRACKET, "Expected '[' to start a list");
        List<ASTNode> elements = new ArrayList<>();
        if (curr.type != TokenType.RBRACKET) {
            elements.add(expression());
            while (match(TokenType.COMMA)) {
                elements.add(expression());
            }
        }
        expect(TokenType.RBRACKET, "Expected ']' to close the list");
        return new ListNode(elements);
    }

    private ASTNode ifStmt() {
        expect(TokenType.IF, "Expected 'if'");

        ASTNode condition = expression();
        expect(TokenType.NEWLINE, "Expected newline after if condition");
        expect(TokenType.INDENT, "Expected indent after if condition");
        enterScope();
        List<ASTNode> thenStatements = new ArrayList<>();
        skipNewlines();
        while (curr.type != TokenType.DEDENT && curr.type != TokenType.EOF) {
            thenStatements.add(statement());
            skipNewlines();
        }
        expect(TokenType.DEDENT, "Expected dedent after if block");
        exitScope();
        ASTNode thenBlock = new BlockNode(thenStatements);
        ASTNode elseBlock = null;
        if (curr.type == TokenType.ELSEIF || curr.type == TokenType.ELSE) {
            elseBlock = elseChain();
        }
        return new IfNode(condition, thenBlock, elseBlock);
    }

    private ASTNode elseChain() {
        if (curr.type == TokenType.ELSEIF) {
            advance();
            ASTNode condition = expression();
            expect(TokenType.NEWLINE, "Expected newline after else if condition");
            expect(TokenType.INDENT, "Expected indent after else if condition");
            enterScope();
            List<ASTNode> elseifStatements = new ArrayList<>();
            skipNewlines();
            while (curr.type != TokenType.DEDENT && curr.type != TokenType.EOF) {
                elseifStatements.add(statement());
                skipNewlines();
            }
            expect(TokenType.DEDENT, "Expected dedent after else if block");
            exitScope();
            ASTNode elseifBlock = new BlockNode(elseifStatements);
            ASTNode subsequentElse = null;
            if (curr.type == TokenType.ELSEIF || curr.type == TokenType.ELSE) {
                subsequentElse = elseChain();
            }
            return new IfNode(condition, elseifBlock, subsequentElse);
        } else if (curr.type == TokenType.ELSE) {
            advance();
            expect(TokenType.NEWLINE, "Expected newline after else");
            expect(TokenType.INDENT, "Expected indent after else");
            enterScope();
            List<ASTNode> elseStatements = new ArrayList<>();
            skipNewlines();
            while (curr.type != TokenType.DEDENT && curr.type != TokenType.EOF) {
                elseStatements.add(statement());
                skipNewlines();
            }
            expect(TokenType.DEDENT, "Expected dedent after else block");
            exitScope();
            return new BlockNode(elseStatements);
        } else {
            return null;
        }
    }

    private ASTNode whileStmt() {
        advance();
        ASTNode condition = expression();
        expect(TokenType.NEWLINE, "Expected newline after while condition");
        expect(TokenType.INDENT, "Expected indent after while condition");
        enterScope();
        List<ASTNode> bodyStatements = new ArrayList<>();
        skipNewlines();
        while (curr.type != TokenType.DEDENT && curr.type != TokenType.EOF) {
            bodyStatements.add(statement());
            skipNewlines();
        }
        expect(TokenType.DEDENT, "Expected dedent after while block");
        exitScope();
        return new WhileNode(condition, new BlockNode(bodyStatements));
    }

    private ASTNode forStmt() {
        advance();
        expect(TokenType.IDENTIFIER, "Expected loop variable in for statement");
        Token loopVar = tokens.get(pos - 1);
        if (match(TokenType.IN)) {
            ASTNode listExpr = expression();
            expect(TokenType.NEWLINE, "Expected newline after for header");
            expect(TokenType.INDENT, "Expected indent after for header");
            enterScope();
            defineVariable(loopVar.value);
            List<ASTNode> bodyStatements = new ArrayList<>();
            skipNewlines();
            while (curr.type != TokenType.DEDENT && curr.type != TokenType.EOF) {
                bodyStatements.add(statement());
                skipNewlines();
            }
            expect(TokenType.DEDENT, "Expected dedent after for block");
            exitScope();
            return new ForEachNode(loopVar, listExpr, new BlockNode(bodyStatements));
        } else {
            expect(TokenType.EQUALS, "Expected '=' after loop variable in for statement");
            ASTNode start = expression();
            expect(TokenType.COMMA, "Expected ',' after start value in for statement");
            ASTNode end = expression();
            expect(TokenType.NEWLINE, "Expected newline after for header");
            expect(TokenType.INDENT, "Expected indent after for header");
            enterScope();
            defineVariable(loopVar.value);
            List<ASTNode> bodyStatements = new ArrayList<>();
            skipNewlines();
            while (curr.type != TokenType.DEDENT && curr.type != TokenType.EOF) {
                bodyStatements.add(statement());
                skipNewlines();
            }
            expect(TokenType.DEDENT, "Expected dedent after for block");
            exitScope();
            return new ForNode(loopVar, start, end, new BlockNode(bodyStatements));
        }
    }

    private ASTNode funcDef() {
        advance();
        expect(TokenType.IDENTIFIER, "Expected function name");
        Token functionName = tokens.get(pos - 1);
        expect(TokenType.LPAREN, "Expected '(' after function name");
        List<Token> parameters = new ArrayList<>();
        if (curr.type != TokenType.RPAREN) {
            expect(TokenType.IDENTIFIER, "Expected parameter name");
            parameters.add(tokens.get(pos - 1));
            while (match(TokenType.COMMA)) {
                if (curr.type == TokenType.RPAREN) break;
                expect(TokenType.IDENTIFIER, "Expected parameter name");
                parameters.add(tokens.get(pos - 1));
            }
        }
        expect(TokenType.RPAREN, "Expected ')' after parameters");
        defineFunction(functionName.value, parameters.size());
        expect(TokenType.NEWLINE, "Expected newline after function header");
        expect(TokenType.INDENT, "Expected indent in function body");
        enterScope();
        for (Token param : parameters) {
            defineVariable(param.value);
        }
        List<ASTNode> bodyStatements = new ArrayList<>();
        skipNewlines();
        while (curr.type != TokenType.DEDENT && curr.type != TokenType.EOF) {
            bodyStatements.add(statement());
            skipNewlines();
        }
        expect(TokenType.DEDENT, "Expected dedent after function body");
        exitScope();
        ASTNode body = new BlockNode(bodyStatements);
        return new FunctionDefinitionNode(functionName, parameters, body);
    }

    private ASTNode classDef() {
        advance();
        expect(TokenType.IDENTIFIER, "Expected class name");
        Token className = tokens.get(pos - 1);
        if (scopes.getLast().containsKey(className.value)) {
            throw error(curr, "Semantic error: Class '" + className.value + "' is already defined in this scope.");
        }
        defineClass(className.value);
        expect(TokenType.NEWLINE, "Expected newline after class name");
        expect(TokenType.INDENT, "Expected indent in class body");
        enterScope();
        List<ASTNode> members = new ArrayList<>();
        skipNewlines();
        while (curr.type != TokenType.DEDENT && curr.type != TokenType.EOF) {
            members.add(classMember());
            skipNewlines();
        }
        expect(TokenType.DEDENT, "Expected dedent after class body");
        exitScope();
        return new ClassDefinitionNode(className, members);
    }

    private ASTNode classMember() {
        if (curr.type == TokenType.DEF) {
            return funcDef();
        } else if (curr.type == TokenType.IDENTIFIER) {
            Token temp = curr;
            int tempPos = pos;
            advance();
            if (curr.type == TokenType.EQUALS) {
                pos = tempPos;
                curr = temp;
                return statement();
            } else {
                pos = tempPos;
                curr = temp;
                return statement();
            }
        } else {
            return statement();
        }
    }

    private ASTNode objectCreation(Token className) {
        expect(TokenType.LPAREN, "Expected '(' after class name in object instantiation");
        List<ASTNode> arguments = new ArrayList<>();
        if (curr.type != TokenType.RPAREN) {
            arguments.add(expression());
            while (curr.type == TokenType.COMMA) {
                advance();
                if (curr.type == TokenType.RPAREN) break;
                arguments.add(expression());
            }
        }
        expect(TokenType.RPAREN, "Expected ')' after arguments in object instantiation");
        return new ObjectCreationNode(className, arguments);
    }

    private ASTNode functionCall(Token nameToken) {
        expect(TokenType.LPAREN, "Expected '(' in function call");
        List<ASTNode> arguments = new ArrayList<>();
        if (curr.type != TokenType.RPAREN) {
            arguments.add(expression());
            while (curr.type == TokenType.COMMA) {
                advance();
                if (curr.type == TokenType.RPAREN) break;
                arguments.add(expression());
            }
        }
        expect(TokenType.RPAREN, "Expected ')' after arguments");
        return new FunctionCallNode(nameToken, arguments);
    }

    private ASTNode expression() {
        return logicOr();
    }

    private ASTNode logicOr() {
        ASTNode node = logicAnd();
        while (curr.type == TokenType.OR) {
            Token op = curr;
            advance();
            ASTNode right = logicAnd();
            node = new BinaryOpNode(node, op, right);
        }
        return node;
    }

    private ASTNode logicAnd() {
        ASTNode node = equality();
        while (curr.type == TokenType.AND) {
            Token op = curr;
            advance();
            ASTNode right = equality();
            node = new BinaryOpNode(node, op, right);
        }
        return node;
    }

    private ASTNode equality() {
        ASTNode node = comparison();
        while (curr.type == TokenType.EQUAL_EQUAL || curr.type == TokenType.NOTEQUAL) {
            Token op = curr;
            advance();
            ASTNode right = comparison();
            node = new BinaryOpNode(node, op, right);
        }
        return node;
    }

    private ASTNode comparison() {
        ASTNode node = term();
        while (curr.type == TokenType.GREATER || curr.type == TokenType.GREATER_EQUAL ||
                curr.type == TokenType.LESS || curr.type == TokenType.LESS_EQUAL ||
                curr.type == TokenType.IN) {
            Token op = curr;
            advance();
            ASTNode right = term();
            node = new BinaryOpNode(node, op, right);
        }
        return node;
    }

    private ASTNode term() {
        ASTNode node = factor();
        while (curr.type == TokenType.PLUS || curr.type == TokenType.MINUS) {
            Token op = curr;
            advance();
            ASTNode right = factor();
            node = new BinaryOpNode(node, op, right);
        }
        return node;
    }

    private ASTNode factor() {
        ASTNode node = unary();
        while (curr.type == TokenType.MULTIPLY || curr.type == TokenType.DIVIDE || curr.type == TokenType.MODULO) {
            Token op = curr;
            advance();
            ASTNode right = unary();
            node = new BinaryOpNode(node, op, right);
        }
        return node;
    }

    private ASTNode unary() {
        if (curr.type == TokenType.PLUS || curr.type == TokenType.MINUS || curr.type == TokenType.NOT) {
            Token op = curr;
            advance();
            ASTNode operand = unary();
            return new UnaryOpNode(op, operand);
        }
        return primary();
    }

    private ASTNode primary() {
        ASTNode node;
        if (curr.type == TokenType.NUMBER) {
            Token token = curr;
            advance();
            node = new NumberNode(token);
        } else if (curr.type == TokenType.STRING) {
            Token token = curr;
            advance();
            node = new StringNode(token);
        } else if (curr.type == TokenType.TRUE) {
            Token token = curr;
            advance();
            node = new BooleanNode(token);
        } else if (curr.type == TokenType.FALSE) {
            Token token = curr;
            advance();
            node = new BooleanNode(token);
        } else if (curr.type == TokenType.IDENTIFIER) {
            Token token = curr;
            advance();
            node = new IdentifierNode(token);
            if (curr.type == TokenType.LPAREN) {
                Symbol sym = lookup(token.value);
                if (sym == null) {
                    throw error(curr, "Semantic error: Identifier '" + token.value + "' is not defined");
                }
                if (sym.type == SymbolType.CLASS) {
                    node = objectCreation(token);
                } else {
                    node = functionCall(token);
                }
            }
            while (curr.type == TokenType.DOT) {
                advance();
                expect(TokenType.IDENTIFIER, "Expected field or method name after '.'");
                Token nextId = tokens.get(pos - 1);
                if (curr.type == TokenType.LPAREN) {
                    advance();
                    List<ASTNode> arguments = new ArrayList<>();
                    if (curr.type != TokenType.RPAREN) {
                        arguments.add(expression());
                        while (curr.type == TokenType.COMMA) {
                            advance();
                            if (curr.type == TokenType.RPAREN) break;
                            arguments.add(expression());
                        }
                    }
                    expect(TokenType.RPAREN, "Expected ')' after method arguments");
                    node = new MethodCallNode(node, nextId, arguments);
                } else {
                    node = new FieldAccessNode(node, nextId);
                }
            }
        } else if (curr.type == TokenType.LPAREN) {
            advance();
            node = expression();
            expect(TokenType.RPAREN, "Expected ')'");
        } else if (curr.type == TokenType.LBRACKET) {
            node = listLiteral();
        } else {
            throw error(curr, "Unexpected token: " + curr.value);
        }

        while (curr.type == TokenType.DOT || curr.type == TokenType.LBRACKET) {
            if (curr.type == TokenType.DOT) {
                advance();
                expect(TokenType.IDENTIFIER, "Expected field or method name after '.'");
                Token nextId = tokens.get(pos - 1);
                if (curr.type == TokenType.LPAREN) {
                    advance();
                    List<ASTNode> arguments = new ArrayList<>();
                    if (curr.type != TokenType.RPAREN) {
                        arguments.add(expression());
                        while (curr.type == TokenType.COMMA) {
                            advance();
                            if (curr.type == TokenType.RPAREN) break;
                            arguments.add(expression());
                        }
                    }
                    expect(TokenType.RPAREN, "Expected ')' after method arguments");
                    node = new MethodCallNode(node, nextId, arguments);
                } else {
                    node = new FieldAccessNode(node, nextId);
                }
            } else if (curr.type == TokenType.LBRACKET) {
                advance();
                if (curr.type == TokenType.COLON) {
                    advance();
                    ASTNode end = null;
                    if (curr.type != TokenType.RBRACKET) {
                        end = expression();
                    }
                    ASTNode step = null;
                    if (curr.type == TokenType.COLON) {
                        advance();
                        if (curr.type != TokenType.RBRACKET) {
                            step = expression();
                        }
                    }
                    expect(TokenType.RBRACKET, "Expected ']' after slice expression");
                    node = new SliceNode(node, null, end, step);
                } else {
                    ASTNode start = expression();
                    if (curr.type == TokenType.COLON) {
                        advance();
                        ASTNode end = null;
                        if (curr.type != TokenType.RBRACKET) {
                            end = expression();
                        }
                        ASTNode step = null;
                        if (curr.type == TokenType.COLON) {
                            advance();
                            if (curr.type != TokenType.RBRACKET) {
                                step = expression();
                            }
                        }
                        expect(TokenType.RBRACKET, "Expected ']' after slice expression");
                        node = new SliceNode(node, start, end, step);
                    } else {
                        expect(TokenType.RBRACKET, "Expected ']' after index expression");
                        node = new IndexNode(node, start);
                    }
                }
            }
        }
        return node;
    }
}
