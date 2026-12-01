import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.swing.SwingUtilities;

public class InputFunction implements Callable {
    private static java.io.InputStream trackedIn;
    private static BufferedReader stdinReader;

    private static String readStdinLine() throws Exception {
        if (stdinReader == null || trackedIn != System.in) {
            trackedIn = System.in;
            stdinReader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        }
        String line = stdinReader.readLine();
        return line != null ? line : "";
    }

    @Override
    public Object call(Interpreter interpreter, List<Object> arguments) {
        final String prompt = (!arguments.isEmpty()) ? arguments.get(0).toString() : "";
        if (Main.headless || Main.consoleArea == null) {
            try {
                System.out.print(prompt);
                System.out.flush();
                return readStdinLine();
            } catch (Exception e) {
                throw new RuntimeException("Failed to read input", e);
            }
        }
        try {
            SwingUtilities.invokeAndWait(() -> {
                Main.consoleArea.setEditable(true);
                Main.consoleArea.append(prompt + " ");
                Main.inputStart = Main.consoleArea.getDocument().getLength();
            });
        } catch (Exception e) {
            throw new RuntimeException("Failed to update prompt", e);
        }
        synchronized (Main.inputLock) {
            try {
                Main.inputLock.wait();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ExecutionCancelled();
            }
        }
        String consoleText = Main.consoleArea.getText();
        String userInput = consoleText.substring(Main.inputStart).trim();
        SwingUtilities.invokeLater(() -> Main.consoleArea.setEditable(false));
        return userInput;
    }
}
