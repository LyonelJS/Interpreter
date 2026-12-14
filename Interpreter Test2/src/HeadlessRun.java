import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Runs a program without the window.
 * Usage: java HeadlessRun [--vm] [--bytecode] file.dsl
 *   --vm        run on the bytecode virtual machine instead of the tree-walking interpreter
 *   --bytecode  print the compiled bytecode instead of running the program
 */
public class HeadlessRun {

    public enum Engine { INTERPRETER, VM }

    public static void runSource(String code) {
        runSource(code, Engine.INTERPRETER);
    }

    public static void runSource(String code, Engine engine) {
        Main.headless = true;
        ASTNode ast = Parser.parseSource(code);
        if (engine == Engine.VM) {
            new VM().run(ast);
        } else {
            new Interpreter().run(ast);
        }
    }

    public static void main(String[] args) throws Exception {
        Engine engine = Engine.INTERPRETER;
        boolean bytecode = false;
        String file = null;
        for (String a : args) {
            switch (a) {
                case "--vm" -> engine = Engine.VM;
                case "--bytecode" -> bytecode = true;
                default -> file = a;
            }
        }
        if (file == null) {
            System.err.println("Usage: java HeadlessRun [--vm] [--bytecode] <source-file>");
            System.exit(1);
        }
        String code = Files.readString(Path.of(file));
        try {
            if (bytecode) {
                System.out.print(BytecodeCompiler.compileProgram(Parser.parseSource(code)).disassemble());
            } else {
                runSource(code, engine);
            }
        } catch (Exception ex) {
            System.err.println(ex.getMessage());
            System.exit(2);
        }
    }
}
