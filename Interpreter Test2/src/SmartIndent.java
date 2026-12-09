import javax.swing.*;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

/**
 * Grammar-aware automatic indentation on {@code Enter}:
 * <ul>
 *   <li>Adds one indent level (4 spaces) after lines whose grammar rule in
 *       {@code grammar/DSL.ebnf} requires {@code newline, indent}.</li>
 *   <li>Preserves the current indentation on regular lines.</li>
 *   <li>Dedents back to the enclosing/original indent when {@code Enter} is
 *       pressed again on an empty indented line.</li>
 * </ul>
 */
public final class SmartIndent {

    public static final int INDENT_WIDTH = 4;

    public record EnterEdit(int replaceStart, int replaceEnd, String replacement, int newCaretPos) {}

    private SmartIndent() {}

    public static void attach(JTextPane editor, GrammarModel grammar) {
        editor.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.isConsumed()
                        || e.getKeyCode() != KeyEvent.VK_ENTER
                        || e.isControlDown()
                        || e.isShiftDown()
                        || e.isAltDown()) {
                    return;
                }
                applyEnter(editor, grammar);
                e.consume();
            }
        });
    }

    private static void applyEnter(JTextPane editor, GrammarModel grammar) {
        Document doc = editor.getDocument();
        try {
            int selStart = editor.getSelectionStart();
            int selEnd = editor.getSelectionEnd();
            if (selEnd > selStart) {
                doc.remove(selStart, selEnd - selStart);
                editor.setCaretPosition(selStart);
            }
            String text = doc.getText(0, doc.getLength());
            int caret = Math.min(editor.getCaretPosition(), text.length());
            EnterEdit edit = computeEnterEdit(text, caret, grammar);
            doc.remove(edit.replaceStart(), edit.replaceEnd() - edit.replaceStart());
            doc.insertString(edit.replaceStart(), edit.replacement(), null);
            editor.setCaretPosition(Math.min(edit.newCaretPos(), doc.getLength()));
        } catch (BadLocationException ignored) {
        }
    }

    public static EnterEdit computeEnterEdit(String text, int caretPos, GrammarModel grammar) {
        if (text == null) {
            text = "";
        }
        caretPos = Math.max(0, Math.min(caretPos, text.length()));

        int lineStart = text.lastIndexOf('\n', Math.max(0, caretPos - 1)) + 1;
        int nextNl = text.indexOf('\n', caretPos);
        int lineEnd = nextNl < 0 ? text.length() : nextNl;

        String currentLine = text.substring(lineStart, lineEnd);
        String beforeCaret = text.substring(lineStart, caretPos);
        String afterCaret = text.substring(caretPos, lineEnd);

        int currentIndent = measureIndent(currentLine);

        // Pressing Enter again on an empty indented line dedents back to the enclosing indent.
        if (currentLine.trim().isEmpty() && currentIndent > 0) {
            int targetIndent = findEnclosingIndent(text, lineStart, currentIndent);
            String dedented = " ".repeat(targetIndent);
            return new EnterEdit(lineStart, lineEnd, dedented, lineStart + targetIndent);
        }

        int nextIndent = currentIndent;
        if (afterCaret.trim().isEmpty() && grammar.lineRequiresIndent(beforeCaret)) {
            nextIndent = currentIndent + INDENT_WIDTH;
        }

        String insertion = "\n" + " ".repeat(nextIndent);
        int replaceEnd = afterCaret.trim().isEmpty() ? lineEnd : caretPos;
        return new EnterEdit(caretPos, replaceEnd, insertion, caretPos + insertion.length());
    }

    private static int findEnclosingIndent(String text, int currentLineStart, int currentIndent) {
        int cursor = currentLineStart - 1;
        while (cursor >= 0) {
            int prevStart = text.lastIndexOf('\n', Math.max(0, cursor - 1)) + 1;
            int prevEnd = cursor;
            if (prevEnd > prevStart) {
                String line = text.substring(prevStart, prevEnd);
                if (!line.trim().isEmpty()) {
                    int indent = measureIndent(line);
                    if (indent < currentIndent) {
                        return indent;
                    }
                }
            }
            cursor = prevStart - 1;
        }
        return Math.max(0, currentIndent - INDENT_WIDTH);
    }

    private static int measureIndent(String line) {
        int spaces = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == ' ') {
                spaces++;
            } else if (c == '\t') {
                spaces += INDENT_WIDTH;
            } else {
                break;
            }
        }
        return spaces;
    }
}
