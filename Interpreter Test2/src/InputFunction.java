import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.swing.SwingUtilities;

public class InputFunction implements Callable { // Class for input function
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
                // Temporarily allow editing.
                Main.consoleArea.setEditable(true);
                // Append the prompt with a trailing space synchronously.
                Main.consoleArea.append(prompt + " ");
                // Set inputStart to mark where user input begins.
                Main.inputStart = Main.consoleArea.getDocument().getLength();
            });
        } catch (Exception e) {
            throw new RuntimeException("Failed to update prompt", e);
        }
        // Wait for the user to press Enter.
        synchronized (Main.inputLock) {
            try {
                Main.inputLock.wait();
            } catch (InterruptedException e) {
                throw new RuntimeException("Input interrupted", e);
            }
        }
        String consoleText = Main.consoleArea.getText();
        String userInput = consoleText.substring(Main.inputStart).trim();
        // Disable editing again.
        SwingUtilities.invokeLater(() -> Main.consoleArea.setEditable(false));
        return userInput;
    }
}
