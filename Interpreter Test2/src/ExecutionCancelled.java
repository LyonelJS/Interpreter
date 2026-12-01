public class ExecutionCancelled extends RuntimeException {
    public ExecutionCancelled() {
        super("Execution stopped");
    }
}
