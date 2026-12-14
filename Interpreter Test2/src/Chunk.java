import java.util.ArrayList;
import java.util.List;

/** Compiled code: a list of instructions, for the main program or for one function. */
public class Chunk {

    /** One instruction. {@code arg} is a constant, a name, a count or a function; {@code jump} a target address. */
    public static final class Instr {
        public final OpCode op;
        public final Object arg;
        public int jump = -1;
        public final int line;

        Instr(OpCode op, Object arg, int line) {
            this.op = op;
            this.arg = arg;
            this.line = line;
        }
    }

    public final String name;
    public final List<Instr> code = new ArrayList<>();
    /** Functions and methods defined inside this chunk, for the disassembly listing. */
    public final List<FunctionProto> nested = new ArrayList<>();

    public Chunk(String name) {
        this.name = name;
    }

    public int emit(OpCode op, Object arg, int line) {
        code.add(new Instr(op, arg, line));
        return code.size() - 1;
    }

    /** Address of the next instruction to be emitted. */
    public int here() {
        return code.size();
    }

    public void patch(int address, int target) {
        code.get(address).jump = target;
    }

    /** A readable listing of the bytecode, like javap or Python's dis. */
    public String disassemble() {
        StringBuilder sb = new StringBuilder();
        disassembleInto(sb);
        return sb.toString();
    }

    private void disassembleInto(StringBuilder sb) {
        sb.append("== ").append(name).append(" (").append(code.size()).append(" instructions) ==\n");
        sb.append(" line  addr  instruction\n");
        int lastLine = -2;
        for (int i = 0; i < code.size(); i++) {
            Instr in = code.get(i);
            String lineText = in.line == lastLine || in.line < 0 ? "    |" : String.format("%5d", in.line);
            lastLine = in.line;
            sb.append(lineText).append("  ").append(String.format("%04d", i)).append("  ")
              .append(String.format("%-15s", in.op.name())).append(operand(in)).append('\n');
        }
        for (FunctionProto f : nested) {
            sb.append('\n');
            f.chunk.disassembleInto(sb);
        }
    }

    private static String operand(Instr in) {
        String text = switch (in.op) {
            case CONST -> in.arg instanceof String s ? "\"" + s.replace("\n", "\\n") + "\"" : Ops.format(in.arg);
            case DEF_FUNCTION, CLASS_METHOD -> {
                FunctionProto f = (FunctionProto) in.arg;
                yield f.name + "(" + String.join(", ", f.params) + ")";
            }
            case CALL, CALL_METHOD -> {
                Object[] a = (Object[]) in.arg;
                yield a[0] + "  args=" + a[1];
            }
            case SLICE -> {
                int mask = (Integer) in.arg;
                yield ((mask & 1) != 0 ? "start" : "-") + ":" + ((mask & 2) != 0 ? "end" : "-")
                        + ":" + ((mask & 4) != 0 ? "step" : "-");
            }
            default -> in.arg == null ? "" : String.valueOf(in.arg);
        };
        if (in.jump >= 0) {
            text = (text.isEmpty() ? "" : text + "  ") + "-> " + String.format("%04d", in.jump);
        }
        return text;
    }
}
