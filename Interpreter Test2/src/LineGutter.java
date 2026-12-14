import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.Map;

/**
 * Line numbers beside the editor. Each number is drawn at the exact position of its line
 * in the editor, so they can never drift apart. The line with the cursor is brighter,
 * and lines with errors get a red dot (hover it to read the error).
 */
public class LineGutter extends JComponent {
    private final CodeEditorPane editor;

    public LineGutter(CodeEditorPane editor) {
        this.editor = editor;
        setFont(editor.getFont());
        setOpaque(true);
        setToolTipText("");
        editor.addCaretListener(e -> repaint());
        editor.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { repaint(); }
        });
        editor.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) { changed(); }
        });
    }

    private void changed() {
        revalidate();
        repaint();
    }

    private int lineCount() {
        return editor.getDocument().getDefaultRootElement().getElementCount();
    }

    @Override
    public Dimension getPreferredSize() {
        int digits = Math.max(3, String.valueOf(lineCount()).length());
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.charWidth('0') * digits + 34, editor.getPreferredSize().height);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Theme.EDITOR);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        Rectangle clip = g.getClipBounds();
        int caretLine = editor.caretLine();
        Map<Integer, String> errors = editor.errorLines();
        int count = lineCount();
        for (int line = 1; line <= count; line++) {
            Rectangle r = editor.lineBounds(line);
            if (r == null) continue;
            if (r.y + r.height < clip.y) continue;
            if (r.y > clip.y + clip.height) break;
            if (line == caretLine) {
                g.setColor(Theme.CURRENT_LINE);
                g.fillRect(0, r.y, getWidth(), r.height);
            }
            String text = String.valueOf(line);
            int baseline = r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2;
            g.setColor(errors.containsKey(line) ? Theme.RED : line == caretLine ? Theme.TEXT : Theme.FAINT);
            g.drawString(text, getWidth() - 14 - fm.stringWidth(text), baseline);
            if (errors.containsKey(line)) {
                int d = 7;
                g.fillOval(6, r.y + (r.height - d) / 2, d, d);
            }
        }
        g.dispose();
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        for (Map.Entry<Integer, String> entry : editor.errorLines().entrySet()) {
            Rectangle r = editor.lineBounds(entry.getKey());
            if (r != null && e.getY() >= r.y && e.getY() < r.y + r.height) {
                return entry.getValue();
            }
        }
        return null;
    }
}
