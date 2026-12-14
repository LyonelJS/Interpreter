import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * All lexical, syntax and semantic errors found in one program.
 * The lexer and parser keep going after an error (panic-mode recovery),
 * so a single run can report several problems at once.
 */
public class CompileError extends RuntimeException {

    /** One problem: the line it is on and what is wrong. */
    public record Problem(int line, String message) {
        @Override
        public String toString() {
            return line > 0 ? "Error at line " + line + ": " + message : "Error: " + message;
        }
    }

    private final List<Problem> problems;

    public CompileError(List<Problem> problems) {
        super(describe(problems));
        this.problems = sorted(problems);
    }

    public List<Problem> problems() {
        return problems;
    }

    /** Line of the first problem, for moving the editor cursor there. */
    public int firstLine() {
        return problems.isEmpty() ? -1 : problems.get(0).line();
    }

    private static List<Problem> sorted(List<Problem> problems) {
        List<Problem> copy = new ArrayList<>();
        for (Problem p : problems) {
            if (!copy.contains(p)) {
                copy.add(p);
            }
        }
        copy.sort(Comparator.comparingInt(Problem::line));
        return copy;
    }

    private static String describe(List<Problem> problems) {
        List<Problem> list = sorted(problems);
        StringBuilder sb = new StringBuilder();
        if (list.size() > 1) {
            sb.append(list.size()).append(" errors found:\n");
        }
        for (int i = 0; i < list.size(); i++) {
            sb.append(list.get(i));
            if (i < list.size() - 1) {
                sb.append('\n');
            }
        }
        return sb.toString();
    }
}
