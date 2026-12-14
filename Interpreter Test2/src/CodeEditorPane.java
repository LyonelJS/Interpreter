import javax.swing.*;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The code editor: a text pane that also paints a band behind the line with the cursor
 * and a red tint behind lines that have errors.
 */
public class CodeEditorPane extends JTextPane {
    private final Map<Integer, String> errorLines = new LinkedHashMap<>();

    public CodeEditorPane() {
        setOpaque(false);
        addCaretListener(e -> repaint());
    }

    /** Marks these lines (1-based) as having errors; an empty map clears the marks. */
    public void setErrorLines(Map<Integer, String> lines) {
        errorLines.clear();
        errorLines.putAll(lines);
        repaint();
    }

    public Map<Integer, String> errorLines() {
        return Collections.unmodifiableMap(errorLines);
    }

    /** The y position and height of a line (1-based), or null if it does not exist. */
    public Rectangle lineBounds(int line) {
        Element root = getDocument().getDefaultRootElement();
        if (line < 1 || line > root.getElementCount()) {
            return null;
        }
        try {
            Rectangle2D r = modelToView2D(root.getElement(line - 1).getStartOffset());
            return r == null ? null : r.getBounds();
        } catch (BadLocationException e) {
            return null;
        }
    }

    public int caretLine() {
        return getDocument().getDefaultRootElement().getElementIndex(getCaretPosition()) + 1;
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(Theme.EDITOR);
        g.fillRect(0, 0, getWidth(), getHeight());
        Rectangle current = lineBounds(caretLine());
        if (current != null && getSelectionStart() == getSelectionEnd()) {
            g.setColor(Theme.CURRENT_LINE);
            g.fillRect(0, current.y, getWidth(), current.height);
        }
        g.setColor(Theme.ERROR_LINE);
        for (int line : errorLines.keySet()) {
            Rectangle r = lineBounds(line);
            if (r != null) {
                g.fillRect(0, r.y, getWidth(), r.height);
            }
        }
        super.paintComponent(g);
    }
}
