import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

public class Lexer {
    String input;
    int pos;
    char curr;
    int line = 1;
    Stack<Integer> indentStack = new Stack<>();
    int listNesting = 0;
    /** Lexical errors found while scanning; the scanner records them and keeps going. */
    public final List<CompileError.Problem> errors = new ArrayList<>();

    private void lexError(int atLine, String message) {
        errors.add(new CompileError.Problem(atLine, message));
    }

    private static final Map<String, TokenType> KEYWORDS = new HashMap<>();
    static {
        KEYWORDS.put("print", TokenType.PRINT);
        KEYWORDS.put("if", TokenType.IF);
        KEYWORDS.put("else", TokenType.ELSE);
        KEYWORDS.put("function", TokenType.DEF);
        KEYWORDS.put("class", TokenType.CLASS);
        KEYWORDS.put("and", TokenType.AND);
        KEYWORDS.put("or", TokenType.OR);
        KEYWORDS.put("not", TokenType.NOT);
        KEYWORDS.put("return", TokenType.RETURN);
        KEYWORDS.put("def", TokenType.DEF);
        KEYWORDS.put("true", TokenType.TRUE);
        KEYWORDS.put("false", TokenType.FALSE);
        KEYWORDS.put("for", TokenType.FOR);
        KEYWORDS.put("while", TokenType.WHILE);
        KEYWORDS.put("in", TokenType.IN);
    }
    public Lexer(String input) {
        this.input = input.replace("\r\n", "\n").replace("\r", "\n");
        this.pos = 0;
        this.curr = this.input.length() > 0 ? this.input.charAt(pos) : '\0';
        indentStack.push(0);
    }

    public void advance() {
        if (curr == '\n') {
            line++;
        }
        pos++;
        curr = pos < input.length() ? input.charAt(pos) : '\0';
    }

    public void skipWhitespace() {
        while (curr == ' ' || curr == '\t') {
            advance();
        }
    }

    private void handleIndentation(List<Token> tokens) {
        int spaces = 0;
        while (curr == ' ' || curr == '\t') {
            spaces += (curr == ' ') ? 1 : 4;
            advance();
        }
        if (curr == '\n' || curr == '\0' || (curr == '/' && peek() == '/')) {
            return; // blank or comment-only line: indentation does not count
        }
        int prevIndent = indentStack.peek();
        if (spaces > prevIndent) {
            indentStack.push(spaces);
            tokens.add(new Token(TokenType.INDENT, "INDENT", line, spaces));
        } else {
            while (!indentStack.isEmpty() && spaces < indentStack.peek()) {
                int poppedIndent = indentStack.pop();
                tokens.add(new Token(TokenType.DEDENT, "DEDENT", line, poppedIndent));
            }
            if (spaces != indentStack.peek()) {
                lexError(line, "Indentation does not match any outer block (" + spaces + " spaces).");
                indentStack.push(spaces);
                tokens.add(new Token(TokenType.INDENT, "INDENT", line, spaces));
            }
        }
    }
    public Token number() {
        StringBuilder result = new StringBuilder();
        while (Character.isDigit(curr) || curr == '.') {
            result.append(curr);
            advance();
        }
        return new Token(TokenType.NUMBER, result.toString(), line);
    }
    public Token identifier() {
        StringBuilder result = new StringBuilder();
        while (Character.isLetterOrDigit(curr) || curr == '_') {
            result.append(curr);
            advance();
        }
        String word = result.toString();
        if (word.equals("else")) {
            int savedPos = pos;
            char savedCurr = curr;
            while ((curr == ' ' || curr == '\t') && curr != '\n' && curr != '\0') {
                advance();
            }
            StringBuilder nextWord = new StringBuilder();
            int tempPos = pos;
            char tempCurr = tempPos < input.length() ? input.charAt(tempPos) : '\0';
            while (Character.isLetterOrDigit(tempCurr) || tempCurr == '_') {
                nextWord.append(tempCurr);
                tempPos++;
                tempCurr = tempPos < input.length() ? input.charAt(tempPos) : '\0';
            }
            if (nextWord.toString().equals("if")) {
                for (int i = 0; i < nextWord.length(); i++) {
                    advance();
                }
                return new Token(TokenType.ELSEIF, "else if", line);
            } else {
                pos = savedPos;
                curr = savedCurr;
            }
        }

        TokenType type = KEYWORDS.getOrDefault(word, TokenType.IDENTIFIER);
        return new Token(type, word, line);
    }
    public Token string() {
        StringBuilder result = new StringBuilder();
        int startLine = line;
        advance();
        while (curr != '"' && curr != '\0' && curr != '\n') {
            if (curr == '\\') {
                advance();
                if (curr == '\0') {
                    break;
                }
                switch (curr) {
                    case '"' -> result.append('"');
                    case '\\' -> result.append('\\');
                    case 'n' -> result.append('\n');
                    case 't' -> result.append('\t');
                    default -> lexError(line, "Invalid escape \\" + curr + " in string.");
                }
                advance();
                continue;
            }
            result.append(curr);
            advance();
        }
        if (curr == '"') {
            advance();
        } else {
            lexError(startLine, "Unterminated string: a closing \" is missing.");
        }
        return new Token(TokenType.STRING, result.toString(), startLine);
    }
    public Token comma() {
        advance();
        return new Token(TokenType.COMMA, ",", line);
    }
    public Token dot() {
        advance();
        return new Token(TokenType.DOT, ".", line);
    }
    public Token operator() {
        switch (curr) {
            case '+':
                advance();
                if (curr == '=') {
                    advance();
                    return new Token(TokenType.PLUS_EQUAL, "+=", line);
                }
                return new Token(TokenType.PLUS, "+", line);
            case '-':
                advance();
                if (curr == '=') {
                    advance();
                    return new Token(TokenType.MINUS_EQUAL, "-=", line);
                }
                return new Token(TokenType.MINUS, "-", line);
            case '*':
                advance();
                if (curr == '=') {
                    advance();
                    return new Token(TokenType.MULTIPLY_EQUAL, "*=", line);
                }
                return new Token(TokenType.MULTIPLY, "*", line);
            case '/':
                advance();
                if (curr == '=') {
                    advance();
                    return new Token(TokenType.DIVIDE_EQUAL, "/=", line);
                }
                return new Token(TokenType.DIVIDE, "/", line);
            case '=':
                advance();
                if (curr == '=') {
                    advance();
                    return new Token(TokenType.EQUAL_EQUAL, "==", line);
                }
                return new Token(TokenType.EQUALS, "=", line);
            case '(':
                advance();
                return new Token(TokenType.LPAREN, "(", line);
            case ')':
                advance();
                return new Token(TokenType.RPAREN, ")", line);
            case '>':
                advance();
                if (curr == '=') {
                    advance();
                    return new Token(TokenType.GREATER_EQUAL, ">=", line);
                }
                return new Token(TokenType.GREATER, ">", line);
            case '<':
                advance();
                if (curr == '=') {
                    advance();
                    return new Token(TokenType.LESS_EQUAL, "<=", line);
                }
                return new Token(TokenType.LESS, "<", line);
            case '!':
                advance();
                if (curr == '=') {
                    advance();
                    return new Token(TokenType.NOTEQUAL, "!=", line);
                }
                return new Token(TokenType.NOT, "!", line);
            case '[':
                listNesting++;
                advance();
                return new Token(TokenType.LBRACKET, "[", line);
            case ']':
                if (listNesting > 0) listNesting--;
                advance();
                return new Token(TokenType.RBRACKET, "]", line);
            case ':':
                advance();
                return new Token(TokenType.COLON, ":", line);
            case '%':
                advance();
                return new Token(TokenType.MODULO, "%", line);
            default:
                char unknown = curr;
                lexError(line, "Unexpected character: " + unknown);
                advance();
                return null;
        }
    }
    private char peek() {
        return pos + 1 < input.length() ? input.charAt(pos + 1) : '\0';
    }

    public List<Token> tokenize() {
        List<Token> tokens = new ArrayList<>();

        while (curr == '\n') {
            int endedLine = line;
            advance();
            tokens.add(new Token(TokenType.NEWLINE, "\\n", endedLine));
        }

        while (curr != '\0') {
            if (curr == '/' && peek() == '/') {
                advance();
                advance();
                while (curr != '\n' && curr != '\0') {
                    advance();
                }
                continue;
            }
            if (curr == ' ' || curr == '\t') {
                skipWhitespace();
                continue;
            }
            if (curr == ',') {
                tokens.add(comma());
                continue;
            }
            if (curr == '.') {
                tokens.add(dot());
                continue;
            }
            if (Character.isDigit(curr)) {
                tokens.add(number());
                continue;
            }
            if (Character.isLetter(curr) || curr == '_') {
                tokens.add(identifier());
                continue;
            }
            if (curr == '"') {
                tokens.add(string());
                continue;
            }
            if ("+-/*()=<>![]:%".indexOf(curr) != -1) {
                Token op = operator();
                if (op != null) {
                    tokens.add(op);
                }
                continue;
            }
            if (curr == '\n') {
                int endedLine = line;
                advance();
                if (listNesting > 0) {
                    continue;
                }
                if (!tokens.isEmpty() && tokens.getLast().type != TokenType.NEWLINE) {
                    tokens.add(new Token(TokenType.NEWLINE, "\\n", endedLine));
                }
                handleIndentation(tokens);
                continue;
            }
            lexError(line, "Unexpected character: " + curr);
            advance();
        }

        // Every simple statement ends with NEWLINE, even on the last line of the file.
        if (!tokens.isEmpty() && tokens.getLast().type != TokenType.NEWLINE
                && tokens.getLast().type != TokenType.DEDENT) {
            tokens.add(new Token(TokenType.NEWLINE, "\\n", line));
        }
        if (listNesting > 0) {
            lexError(line, "A '[' was opened but never closed.");
        }

        while (indentStack.peek() > 0) {
            int poppedIndent = indentStack.pop();
            tokens.add(new Token(TokenType.DEDENT, "DEDENT", line, poppedIndent));
        }

        tokens.add(new Token(TokenType.EOF, "EOF", line));
        return tokens;
    }

}
