import java.util.List;

/** Public entry point: {@code parse()} runs grammar rule {@code program}. */
public class Parser extends GrammarParser {

    /**
     * Which parser {@link #parseSource} uses: false = the hand-written recursive-descent parser
     * (GrammarParser), true = the table-driven parser that reads grammar/DSL.ebnf at run time.
     */
    public static volatile boolean useGrammarFile = false;

    public Parser(List<Token> tokens) {
        super(tokens);
    }

    /** Lexes and parses in one step; lexical errors are reported together with parse errors. */
    public Parser(Lexer lexer) {
        super(lexer.tokenize());
        errors.addAll(lexer.errors);
    }

    /** Builds the syntax tree, or throws {@link CompileError} listing every error found. */
    public ASTNode parse() {
        return program();
    }

    /** Convenience: source text to syntax tree. */
    public static ASTNode parseSource(String code) {
        if (useGrammarFile) {
            return GrammarDrivenParser.parseSource(code);
        }
        return new Parser(new Lexer(code)).parse();
    }
}
