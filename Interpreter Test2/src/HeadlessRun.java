import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Runs DSL programs without the Swing GUI (for tests and CLI use).
 * Usage: java HeadlessRun <path-to-source>
 */
public class HeadlessRun {
    public static void runSource(String code) {
        Main.headless = true;
        Lexer lexer = new Lexer(code);
        List<Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        ASTNode ast = parser.parse();
        Interpreter interpreter = new Interpreter();
        interpreter.evaluate(ast);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("Usage: java HeadlessRun <source-file>");
            System.exit(1);
        }
        String code = Files.readString(Path.of(args[0]));
        try {
            runSource(code);
        } catch (Exception ex) {
            System.err.println(ex.getMessage());
            System.exit(2);
        }
    }
}
