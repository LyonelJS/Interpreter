import java.util.List;

/** Public façade: {@code parse()} invokes grammar rule {@link GrammarRule#PROGRAM}. */
public class Parser extends GrammarParser {
    public Parser(List<Token> tokens) {
        super(tokens);
    }

    public ASTNode parse() {
        return program();
    }
}
