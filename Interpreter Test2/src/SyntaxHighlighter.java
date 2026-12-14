import java.awt.Color;
import java.util.Set;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AttributeSet;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

public final class SyntaxHighlighter {

    public static final Set<String> DEFAULT_KEYWORDS = Set.of(
            "print", "if", "else", "elseif", "class", "and", "or", "not", "return", "def", "function",
            "true", "false", "for", "while", "in");

    /** The words coloured as keywords; follows the grammar file when the grammar-driven parser is on. */
    private static volatile Set<String> KEYWORDS = DEFAULT_KEYWORDS;
    private static final java.util.List<Runnable> REFRESH = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void setKeywords(Set<String> keywords) {
        KEYWORDS = Set.copyOf(keywords);
        SwingUtilities.invokeLater(() -> REFRESH.forEach(Runnable::run));
    }

    public record Palette(Color plain, Color keyword, Color string, Color comment, Color number) {}

    private SyntaxHighlighter() {}

    public static void attach(JTextPane editor, Palette palette) {
        StyledDocument doc = editor.getStyledDocument();
        AttributeSet plain = style(palette.plain());
        AttributeSet keyword = style(palette.keyword());
        AttributeSet string = style(palette.string());
        AttributeSet comment = style(palette.comment());
        AttributeSet number = style(palette.number());

        javax.swing.Timer debounce = new javax.swing.Timer(60, e -> apply(editor, doc, plain, keyword, string, comment, number));
        debounce.setRepeats(false);

        editor.getDocument().addDocumentListener(new DocumentListener() {
            private void schedule() {
                debounce.restart();
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                schedule();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                schedule();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                schedule();
            }
        });

        REFRESH.add(() -> apply(editor, doc, plain, keyword, string, comment, number));
        SwingUtilities.invokeLater(
                () -> apply(editor, doc, plain, keyword, string, comment, number));
    }

    private static AttributeSet style(Color foreground) {
        SimpleAttributeSet attrs = new SimpleAttributeSet();
        StyleConstants.setForeground(attrs, foreground);
        return attrs;
    }

    private static boolean highlighting;

    private static void apply(
            JTextPane editor,
            StyledDocument doc,
            AttributeSet plain,
            AttributeSet keyword,
            AttributeSet string,
            AttributeSet comment,
            AttributeSet number) {
        if (highlighting) {
            return;
        }
        highlighting = true;
        try {
            String text = editor.getText();
            int caret = editor.getCaretPosition();
            doc.setCharacterAttributes(0, Math.max(text.length(), 1), plain, true);
            if (text.isEmpty()) {
                return;
            }

            int i = 0;
            int len = text.length();
            while (i < len) {
                if (i + 1 < len && text.charAt(i) == '/' && text.charAt(i + 1) == '/') {
                    int end = text.indexOf('\n', i);
                    if (end < 0) {
                        end = len;
                    }
                    doc.setCharacterAttributes(i, end - i, comment, false);
                    i = end;
                    continue;
                }
                char c = text.charAt(i);
                if (c == '"') {
                    int j = i + 1;
                    while (j < len) {
                        if (text.charAt(j) == '\\' && j + 1 < len) {
                            j += 2;
                        } else if (text.charAt(j) == '"') {
                            j++;
                            break;
                        } else {
                            j++;
                        }
                    }
                    doc.setCharacterAttributes(i, j - i, string, false);
                    i = j;
                    continue;
                }
                if (Character.isDigit(c)
                        || (c == '.' && i + 1 < len && Character.isDigit(text.charAt(i + 1)))) {
                    int j = i;
                    while (j < len && (Character.isDigit(text.charAt(j)) || text.charAt(j) == '.')) {
                        j++;
                    }
                    doc.setCharacterAttributes(i, j - i, number, false);
                    i = j;
                    continue;
                }
                if (Character.isLetter(c) || c == '_') {
                    int j = i;
                    while (j < len && (Character.isLetterOrDigit(text.charAt(j)) || text.charAt(j) == '_')) {
                        j++;
                    }
                    String word = text.substring(i, j);
                    if (KEYWORDS.contains(word)) {
                        doc.setCharacterAttributes(i, j - i, keyword, false);
                    }
                    i = j;
                    continue;
                }
                i++;
            }
            if (caret <= text.length()) {
                editor.setCaretPosition(caret);
            }
        } catch (Exception ignored) {
        } finally {
            highlighting = false;
        }
    }
}
