import javax.swing.*;
import javax.swing.event.CaretEvent;
import javax.swing.event.CaretListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Rectangle2D;
import java.util.*;
import java.util.List;

/**
 * Provides context-aware autocomplete and next-word prediction for the DSL code editor.
 */
public final class Autocomplete {

    public record Theme(
            Color background,
            Color border,
            Color selectionBackground,
            Color foreground,
            Color accent,
            Color muted
    ) {}

    public record Suggestion(String text, String kind, int score) {}

    public record CompletionResult(
            int replaceStart,
            int replaceEnd,
            String prefix,
            boolean afterDot,
            List<Suggestion> suggestions
    ) {}

    private enum ContextKind {
        STATEMENT_START,
        EXPRESSION,
        FOR_IN_EXPECTED,
        FOR_COMMA_EXPECTED,
        AFTER_ELSE,
        AFTER_DECLARATION_NAME,
        CONDITION_OP_EXPECTED,
        CONDITION_CHAIN_OP,
        ASSIGN_OP_EXPECTED,
        AFTER_DOT
    }

    private enum TokenKind { WORD, NUMBER, STRING, OP, NEWLINE }

    private record RawToken(String text, int start, int end, TokenKind kind) {
        boolean isWord() {
            return kind == TokenKind.WORD;
        }
    }

    private static final List<String> KEYWORDS = List.of(
            "print", "if", "else", "else if", "elseif", "def", "function", "class",
            "return", "for", "while", "in", "and", "or", "not", "true", "false"
    );

    private static final Set<String> KEYWORD_SET = Set.copyOf(KEYWORDS);

    private static final Set<String> STATEMENT_KEYWORDS = Set.of(
            "print", "if", "else", "else if", "elseif", "def", "function",
            "class", "return", "for", "while"
    );

    private static final Set<String> EXPRESSION_KEYWORDS = Set.of(
            "true", "false", "not", "and", "or", "in"
    );

    private static final List<String> BUILTIN_FUNCTIONS = List.of(
            "range", "input", "int", "float"
    );

    private static final List<String> LIST_METHODS = List.of(
            "append", "pop", "remove", "size"
    );

    private static final Set<Character> OPERATOR_CHARS = Set.of(
            '=', '!', '<', '>', '+', '-', '*', '/', '%', ','
    );

    private static final int MAX_SUGGESTIONS = 10;
    private static final int MAX_VISIBLE_ROWS = 8;

    private final JTextPane editor;
    private final Theme theme;
    private final GrammarModel grammar;
    private final DefaultListModel<Suggestion> listModel = new DefaultListModel<>();
    private final JList<Suggestion> suggestionList = new JList<>(listModel);
    private final JScrollPane scrollPane;
    private final javax.swing.Timer debounceTimer;

    private JWindow popupWindow;
    private Window trackedOwner;
    private int activeReplaceStart = -1;
    private int activeReplaceEnd = -1;
    private String activePrefix = "";
    private boolean applyingCompletion = false;

    private Autocomplete(JTextPane editor, Theme theme, GrammarModel grammar) {
        this.editor = editor;
        this.theme = theme;
        this.grammar = grammar != null ? grammar : GrammarModel.getDefault();

        suggestionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        suggestionList.setBackground(theme.background());
        suggestionList.setForeground(theme.foreground());
        suggestionList.setFont(editor.getFont());
        suggestionList.setFixedCellHeight(26);
        suggestionList.setCellRenderer(new SuggestionRenderer());
        suggestionList.setFocusable(false);

        scrollPane = new JScrollPane(suggestionList);
        scrollPane.setBorder(BorderFactory.createLineBorder(theme.border(), 1));
        scrollPane.setBackground(theme.background());
        scrollPane.getViewport().setBackground(theme.background());
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setPreferredSize(new Dimension(8, 0));

        debounceTimer = new javax.swing.Timer(45, e -> refreshPopup(false));
        debounceTimer.setRepeats(false);

        wireListeners();
    }

    public static Autocomplete attach(JTextPane editor, Theme theme) {
        return attach(editor, theme, GrammarModel.getDefault());
    }

    public static Autocomplete attach(JTextPane editor, Theme theme, GrammarModel grammar) {
        return new Autocomplete(editor, theme, grammar);
    }

    public boolean isPopupVisible() {
        return popupWindow != null && popupWindow.isVisible();
    }

    public void hidePopup() {
        debounceTimer.stop();
        if (popupWindow != null && popupWindow.isVisible()) {
            popupWindow.setVisible(false);
        }
        activeReplaceStart = -1;
        activeReplaceEnd = -1;
        activePrefix = "";
    }

    private void wireListeners() {
        editor.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                if (applyingCompletion || !editor.isFocusOwner()) {
                    return;
                }
                // Only auto-trigger on small interactive edits, not full-file loads or setText().
                if (e.getLength() <= 2) {
                    debounceTimer.restart();
                } else {
                    hidePopup();
                }
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                if (applyingCompletion || !editor.isFocusOwner()) {
                    return;
                }
                if (isPopupVisible()) {
                    debounceTimer.restart();
                }
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // Ignore attribute-only changes from SyntaxHighlighter.
            }
        });

        editor.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE && e.isControlDown()) {
                    refreshPopup(true);
                    e.consume();
                    return;
                }

                if (!isPopupVisible()) {
                    return;
                }

                switch (e.getKeyCode()) {
                    case KeyEvent.VK_DOWN -> {
                        moveSelection(1);
                        e.consume();
                    }
                    case KeyEvent.VK_UP -> {
                        moveSelection(-1);
                        e.consume();
                    }
                    case KeyEvent.VK_PAGE_DOWN -> {
                        moveSelection(MAX_VISIBLE_ROWS - 1);
                        e.consume();
                    }
                    case KeyEvent.VK_PAGE_UP -> {
                        moveSelection(-(MAX_VISIBLE_ROWS - 1));
                        e.consume();
                    }
                    case KeyEvent.VK_TAB -> {
                        acceptSelected();
                        e.consume();
                    }
                    case KeyEvent.VK_ENTER -> {
                        if (!e.isControlDown() && !e.isShiftDown() && !e.isAltDown()) {
                            acceptSelected();
                            e.consume();
                        } else {
                            hidePopup();
                        }
                    }
                    case KeyEvent.VK_ESCAPE -> {
                        hidePopup();
                        e.consume();
                    }
                    default -> {
                        // Let normal character / navigation keys proceed; CaretListener will close if moved out.
                    }
                }
            }
        });

        editor.addCaretListener(new CaretListener() {
            @Override
            public void caretUpdate(CaretEvent e) {
                if (applyingCompletion || !isPopupVisible()) {
                    return;
                }
                int dot = e.getDot();
                if (dot < activeReplaceStart) {
                    hidePopup();
                    return;
                }
                try {
                    String span = editor.getDocument().getText(activeReplaceStart, dot - activeReplaceStart);
                    for (int i = 0; i < span.length(); i++) {
                        char sc = span.charAt(i);
                        if (!isIdentPart(sc) && !OPERATOR_CHARS.contains(sc)) {
                            hidePopup();
                            return;
                        }
                    }
                } catch (BadLocationException ex) {
                    hidePopup();
                }
            }
        });

        editor.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                Component opposite = e.getOppositeComponent();
                if (popupWindow != null && opposite != null
                        && SwingUtilities.isDescendingFrom(opposite, popupWindow)) {
                    return;
                }
                hidePopup();
            }
        });

        suggestionList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int idx = suggestionList.locationToIndex(e.getPoint());
                if (idx >= 0) {
                    suggestionList.setSelectedIndex(idx);
                    acceptSelected();
                }
            }
        });
    }

    private void moveSelection(int delta) {
        int size = listModel.getSize();
        if (size == 0) {
            return;
        }
        int curr = suggestionList.getSelectedIndex();
        if (curr < 0) {
            curr = 0;
        } else {
            curr = Math.floorMod(curr + delta, size);
        }
        suggestionList.setSelectedIndex(curr);
        suggestionList.ensureIndexIsVisible(curr);
    }

    private void acceptSelected() {
        Suggestion selected = suggestionList.getSelectedValue();
        if (selected == null || activeReplaceStart < 0) {
            hidePopup();
            return;
        }
        int start = activeReplaceStart;
        int end = Math.min(editor.getCaretPosition(), editor.getDocument().getLength());
        if (end < start) {
            hidePopup();
            return;
        }

        applyingCompletion = true;
        try {
            editor.getDocument().remove(start, end - start);
            editor.getDocument().insertString(start, selected.text(), null);
            editor.setCaretPosition(start + selected.text().length());
        } catch (BadLocationException ignored) {
        } finally {
            applyingCompletion = false;
            hidePopup();
            editor.requestFocusInWindow();
        }
    }

    private void refreshPopup(boolean manualTrigger) {
        if (!editor.isShowing() || !editor.isFocusOwner()) {
            hidePopup();
            return;
        }
        String text = editor.getText();
        int caret = Math.min(editor.getCaretPosition(), text.length());
        CompletionResult result = suggest(text, caret, manualTrigger, grammar);

        if (result.suggestions().isEmpty()) {
            hidePopup();
            return;
        }

        activeReplaceStart = result.replaceStart();
        activeReplaceEnd = result.replaceEnd();
        activePrefix = result.prefix();

        listModel.clear();
        for (Suggestion s : result.suggestions()) {
            listModel.addElement(s);
        }
        suggestionList.setSelectedIndex(0);
        suggestionList.ensureIndexIsVisible(0);

        showPopupAt(activeReplaceStart);
    }

    private void ensurePopupWindow() {
        Window owner = SwingUtilities.getWindowAncestor(editor);
        if (owner == null) {
            return;
        }
        if (popupWindow != null && trackedOwner == owner) {
            return;
        }
        if (popupWindow != null) {
            popupWindow.dispose();
        }
        trackedOwner = owner;
        popupWindow = new JWindow(owner);
        popupWindow.setFocusableWindowState(false);
        popupWindow.getContentPane().setLayout(new BorderLayout());
        popupWindow.getContentPane().add(scrollPane, BorderLayout.CENTER);

        owner.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentMoved(ComponentEvent e) {
                hidePopup();
            }

            @Override
            public void componentResized(ComponentEvent e) {
                hidePopup();
            }
        });
        owner.addWindowFocusListener(new WindowAdapter() {
            @Override
            public void windowLostFocus(WindowEvent e) {
                hidePopup();
            }
        });
    }

    private void showPopupAt(int docOffset) {
        ensurePopupWindow();
        if (popupWindow == null) {
            return;
        }
        try {
            Rectangle2D caretRect = editor.modelToView2D(Math.min(docOffset, editor.getDocument().getLength()));
            if (caretRect == null) {
                hidePopup();
                return;
            }
            int rows = Math.min(listModel.getSize(), MAX_VISIBLE_ROWS);
            int width = 280;
            int height = rows * suggestionList.getFixedCellHeight() + 4;
            suggestionList.setVisibleRowCount(rows);
            popupWindow.setSize(width, height);

            Point screenPt = new Point((int) caretRect.getX(), (int) caretRect.getMaxY() + 2);
            SwingUtilities.convertPointToScreen(screenPt, editor);

            Rectangle screenBounds = getScreenBounds(screenPt);
            if (screenPt.x + width > screenBounds.x + screenBounds.width) {
                screenPt.x = Math.max(screenBounds.x, screenBounds.x + screenBounds.width - width - 8);
            }
            if (screenPt.y + height > screenBounds.y + screenBounds.height) {
                Point abovePt = new Point((int) caretRect.getX(), (int) caretRect.getY() - height - 2);
                SwingUtilities.convertPointToScreen(abovePt, editor);
                screenPt.y = Math.max(screenBounds.y, abovePt.y);
            }

            popupWindow.setLocation(screenPt);
            if (!popupWindow.isVisible()) {
                popupWindow.setVisible(true);
            }
        } catch (BadLocationException ignored) {
            hidePopup();
        }
    }

    private static Rectangle getScreenBounds(Point pt) {
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        for (GraphicsDevice gd : ge.getScreenDevices()) {
            Rectangle b = gd.getDefaultConfiguration().getBounds();
            if (b.contains(pt)) {
                return b;
            }
        }
        Dimension d = Toolkit.getDefaultToolkit().getScreenSize();
        return new Rectangle(0, 0, d.width, d.height);
    }

    /**
     * Pure prediction engine: computes ranked autocomplete and next-word suggestions
     * for {@code text} at {@code caretPos} using the default {@link GrammarModel}.
     */
    public static CompletionResult suggest(String text, int caretPos, boolean manualTrigger) {
        return suggest(text, caretPos, manualTrigger, GrammarModel.getDefault());
    }

    /**
     * Pure prediction engine using a specific {@link GrammarModel}.
     */
    public static CompletionResult suggest(String text, int caretPos, boolean manualTrigger, GrammarModel grammar) {
        if (text == null) {
            text = "";
        }
        if (grammar == null) {
            grammar = GrammarModel.getDefault();
        }
        caretPos = Math.max(0, Math.min(caretPos, text.length()));

        if (isInsideCommentOrString(text, caretPos)) {
            return new CompletionResult(caretPos, caretPos, "", false, List.of());
        }

        int wordStart = caretPos;
        while (wordStart > 0 && isIdentPart(text.charAt(wordStart - 1))) {
            wordStart--;
        }
        boolean isOpPrefix = false;
        if (wordStart == caretPos && caretPos > 0 && OPERATOR_CHARS.contains(text.charAt(caretPos - 1))) {
            int opStart = caretPos - 1;
            if (opStart > 0 && OPERATOR_CHARS.contains(text.charAt(opStart - 1))) {
                String two = text.substring(opStart - 1, caretPos);
                if (isKnownOperatorPrefix(two, grammar)) {
                    opStart--;
                }
            }
            wordStart = opStart;
            isOpPrefix = true;
        }
        String prefix = text.substring(wordStart, caretPos);

        // Don't offer completions when typing a numeric literal.
        if (!isOpPrefix && !prefix.isEmpty() && Character.isDigit(prefix.charAt(0))) {
            return new CompletionResult(caretPos, caretPos, "", false, List.of());
        }

        boolean afterDot = !isOpPrefix && wordStart > 0 && text.charAt(wordStart - 1) == '.';
        if (afterDot && wordStart >= 2 && Character.isDigit(text.charAt(wordStart - 2))) {
            // Looks like a decimal number such as "3.14", not member access.
            int beforeDot = wordStart - 2;
            while (beforeDot >= 0 && Character.isDigit(text.charAt(beforeDot))) {
                beforeDot--;
            }
            if (beforeDot < 0 || !isIdentStart(text.charAt(beforeDot))) {
                return new CompletionResult(caretPos, caretPos, "", false, List.of());
            }
        }

        ContextKind context = detectContext(text, wordStart, afterDot, grammar);
        boolean trailingSpace = wordStart > 0 && (text.charAt(wordStart - 1) == ' ' || text.charAt(wordStart - 1) == '\t');
        boolean autoTriggerOnEmpty = afterDot
                || context == ContextKind.FOR_IN_EXPECTED
                || context == ContextKind.FOR_COMMA_EXPECTED
                || (trailingSpace && (context == ContextKind.CONDITION_OP_EXPECTED
                        || context == ContextKind.ASSIGN_OP_EXPECTED));

        if (!manualTrigger && prefix.isEmpty() && !autoTriggerOnEmpty) {
            return new CompletionResult(wordStart, caretPos, "", false, List.of());
        }

        // If the user typed '=' in an assignment context (x =), '=' is already complete.
        if (!manualTrigger && isOpPrefix && context == ContextKind.ASSIGN_OP_EXPECTED && "=".equals(prefix)) {
            return new CompletionResult(wordStart, caretPos, prefix, false, List.of());
        }

        Analysis analysis = analyzeDocument(text, wordStart, caretPos);

        if (!manualTrigger && context == ContextKind.AFTER_DECLARATION_NAME && !analysis.insideClass) {
            // Avoid interrupting the user while typing a brand-new function/class name.
            return new CompletionResult(wordStart, caretPos, prefix, false, List.of());
        }

        String receiver = afterDot ? extractReceiverBeforeDot(text, wordStart - 1) : null;
        String receiverType = receiver != null ? analysis.varTypes.get(receiver) : null;

        Map<String, CandidateInfo> pool = new LinkedHashMap<>();

        if (afterDot) {
            if (receiverType != null && analysis.classMembers.containsKey(receiverType)) {
                for (MemberInfo m : analysis.classMembers.get(receiverType)) {
                    addCandidate(pool, m.name(), m.kind(), 500);
                }
            }
            int listBoost = "__list__".equals(receiverType) ? 450 : 260;
            for (String m : LIST_METHODS) {
                addCandidate(pool, m, "method", listBoost);
            }
            for (Map.Entry<String, List<MemberInfo>> entry : analysis.classMembers.entrySet()) {
                if (entry.getKey().equals(receiverType)) {
                    continue;
                }
                for (MemberInfo m : entry.getValue()) {
                    addCandidate(pool, m.name(), m.kind(), 180);
                }
            }
        } else {
            addGrammarContextCandidates(pool, context, grammar, analysis.insideClass);

            if (!isOpPrefix) {
                boolean expectOperatorOnly = !manualTrigger && prefix.isEmpty() && (
                        context == ContextKind.CONDITION_OP_EXPECTED
                                || context == ContextKind.ASSIGN_OP_EXPECTED
                                || context == ContextKind.FOR_IN_EXPECTED
                                || context == ContextKind.FOR_COMMA_EXPECTED);

                if (!expectOperatorOnly) {
                    // Variables, functions, classes declared in the document.
                    for (String fn : analysis.functions) {
                        addCandidate(pool, fn, "fn", context == ContextKind.EXPRESSION ? 340 : 260);
                    }
                    for (String cls : analysis.classes) {
                        addCandidate(pool, cls, "class", context == ContextKind.EXPRESSION ? 320 : 250);
                    }
                    for (String v : analysis.variables) {
                        int base = (context == ContextKind.EXPRESSION) ? 380 : 280;
                        addCandidate(pool, v, "var", base);
                    }
                    if (analysis.insideClass && analysis.currentClassName != null) {
                        List<MemberInfo> members = analysis.classMembers.get(analysis.currentClassName);
                        if (members != null) {
                            for (MemberInfo m : members) {
                                addCandidate(pool, m.name(), m.kind(), 370);
                            }
                        }
                    }

                    // Built-ins and keywords.
                    for (String fn : BUILTIN_FUNCTIONS) {
                        int base = (context == ContextKind.EXPRESSION) ? 310 : 230;
                        addCandidate(pool, fn, "fn", base);
                    }
                    for (String kw : KEYWORDS) {
                        int base = scoreKeywordForContext(kw, context, grammar);
                        addCandidate(pool, kw, "kw", base);
                    }
                    for (String id : analysis.otherIdentifiers) {
                        addCandidate(pool, id, "id", 150);
                    }

                    // Bigram next-word prediction boost from surrounding code.
                    if (analysis.previousWord != null) {
                        Map<String, Integer> nextCounts = analysis.bigrams.get(analysis.previousWord);
                        if (nextCounts != null) {
                            for (Map.Entry<String, Integer> entry : nextCounts.entrySet()) {
                                String nextWord = entry.getKey();
                                int count = entry.getValue();
                                CandidateInfo info = pool.get(nextWord);
                                int boost = Math.min(240, count * 60);
                                if (info != null) {
                                    info.score += boost;
                                } else if (!KEYWORD_SET.contains(nextWord)) {
                                    addCandidate(pool, nextWord, "next", 200 + boost);
                                }
                            }
                        }
                    }
                }
            }
        }

        List<Suggestion> matched = new ArrayList<>();
        for (CandidateInfo info : pool.values()) {
            String cand = info.text;
            if (!prefix.isEmpty() && cand.equals(prefix)) {
                continue;
            }
            int matchScore = scoreMatch(cand, prefix);
            if (matchScore < 0) {
                continue;
            }
            int totalScore = matchScore + info.score;
            matched.add(new Suggestion(cand, info.kind, totalScore));
        }

        matched.sort((a, b) -> {
            int cmp = Integer.compare(b.score(), a.score());
            if (cmp != 0) {
                return cmp;
            }
            cmp = Integer.compare(a.text().length(), b.text().length());
            if (cmp != 0) {
                return cmp;
            }
            return a.text().compareToIgnoreCase(b.text());
        });

        if (matched.size() > MAX_SUGGESTIONS) {
            matched = matched.subList(0, MAX_SUGGESTIONS);
        }

        return new CompletionResult(wordStart, caretPos, prefix, afterDot, List.copyOf(matched));
    }

    private static void addGrammarContextCandidates(
            Map<String, CandidateInfo> pool,
            ContextKind context,
            GrammarModel grammar,
            boolean insideClass) {
        switch (context) {
            case FOR_IN_EXPECTED -> {
                addCandidate(pool, "in", "grammar", 820);
                addCandidate(pool, "=", "op", 760);
            }
            case FOR_COMMA_EXPECTED -> {
                addCandidate(pool, ",", "grammar", 820);
                for (String op : grammar.arithmeticOperators()) {
                    addCandidate(pool, op, "op", 520);
                }
            }
            case AFTER_ELSE -> addCandidate(pool, "if", "grammar", 820);
            case AFTER_DECLARATION_NAME -> {
                if (insideClass) {
                    addCandidate(pool, "init", "method", 650);
                }
            }
            case CONDITION_OP_EXPECTED -> {
                int rank = 860;
                for (String op : grammar.equalityOperators()) {
                    addCandidate(pool, op, "op", rank);
                    rank -= 10;
                }
                rank = 800;
                for (String op : grammar.comparisonOperators()) {
                    addCandidate(pool, op, "op", rank);
                    rank -= 10;
                }
                for (String op : grammar.logicOperators()) {
                    addCandidate(pool, op, "kw", 700);
                }
                for (String op : grammar.arithmeticOperators()) {
                    addCandidate(pool, op, "op", 520);
                }
            }
            case CONDITION_CHAIN_OP -> {
                for (String op : grammar.logicOperators()) {
                    addCandidate(pool, op, "kw", 780);
                }
                for (String op : grammar.arithmeticOperators()) {
                    addCandidate(pool, op, "op", 540);
                }
            }
            case ASSIGN_OP_EXPECTED -> {
                int rank = 860;
                for (String op : grammar.assignmentOperators()) {
                    addCandidate(pool, op, "op", rank);
                    rank -= 15;
                }
                for (String op : grammar.equalityOperators()) {
                    addCandidate(pool, op, "op", 560);
                }
                for (String op : grammar.arithmeticOperators()) {
                    addCandidate(pool, op, "op", 500);
                }
            }
            case STATEMENT_START, EXPRESSION, AFTER_DOT -> {}
        }
    }

    private static boolean isKnownOperatorPrefix(String s, GrammarModel grammar) {
        return containsPrefix(grammar.equalityOperators(), s)
                || containsPrefix(grammar.comparisonOperators(), s)
                || containsPrefix(grammar.assignmentOperators(), s)
                || containsPrefix(grammar.arithmeticOperators(), s);
    }

    private static boolean containsPrefix(List<String> ops, String prefix) {
        for (String op : ops) {
            if (op.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static int scoreKeywordForContext(String kw, ContextKind context, GrammarModel grammar) {
        return switch (context) {
            case STATEMENT_START -> grammar.statementKeywords().contains(kw)
                    || STATEMENT_KEYWORDS.contains(kw) ? 350 : 120;
            case EXPRESSION -> EXPRESSION_KEYWORDS.contains(kw) ? 300 : 110;
            case FOR_IN_EXPECTED -> "in".equals(kw) ? 820 : 80;
            case AFTER_ELSE -> "if".equals(kw) ? 820 : 100;
            case CONDITION_OP_EXPECTED -> ("and".equals(kw) || "or".equals(kw) || "in".equals(kw)) ? 700 : 60;
            case CONDITION_CHAIN_OP -> ("and".equals(kw) || "or".equals(kw)) ? 780 : 60;
            case FOR_COMMA_EXPECTED, ASSIGN_OP_EXPECTED, AFTER_DECLARATION_NAME, AFTER_DOT -> 50;
        };
    }

    private static int scoreMatch(String candidate, String prefix) {
        if (prefix.isEmpty()) {
            return 100;
        }
        if (candidate.startsWith(prefix)) {
            return 1000;
        }
        String candLower = candidate.toLowerCase(Locale.ROOT);
        String prefLower = prefix.toLowerCase(Locale.ROOT);
        if (candLower.startsWith(prefLower)) {
            return 800;
        }
        if (prefix.length() >= 2 && isSubsequence(prefLower, candLower)) {
            return candLower.contains(prefLower) ? 450 : 300;
        }
        return -1;
    }

    private static boolean isSubsequence(String needle, String haystack) {
        int ni = 0;
        for (int hi = 0; hi < haystack.length() && ni < needle.length(); hi++) {
            if (haystack.charAt(hi) == needle.charAt(ni)) {
                ni++;
            }
        }
        return ni == needle.length();
    }

    private static void addCandidate(Map<String, CandidateInfo> pool, String text, String kind, int score) {
        if (text == null || text.isEmpty()) {
            return;
        }
        CandidateInfo existing = pool.get(text);
        if (existing == null) {
            pool.put(text, new CandidateInfo(text, kind, score));
        } else if (score > existing.score) {
            existing.score = score;
            existing.kind = kind;
        }
    }

    private static boolean isIdentStart(char c) {
        return Character.isLetter(c) || c == '_';
    }

    private static boolean isIdentPart(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private static boolean isInsideCommentOrString(String text, int pos) {
        int i = 0;
        while (i < pos) {
            char c = text.charAt(i);
            if (c == '/' && i + 1 < text.length() && text.charAt(i + 1) == '/') {
                int nl = text.indexOf('\n', i);
                if (nl < 0 || pos <= nl) {
                    return true;
                }
                i = nl + 1;
                continue;
            }
            if (c == '"') {
                int j = i + 1;
                boolean closed = false;
                while (j < text.length()) {
                    char sc = text.charAt(j);
                    if (sc == '\\' && j + 1 < text.length()) {
                        j += 2;
                        if (pos <= j) {
                            return true;
                        }
                    } else if (sc == '"') {
                        j++;
                        closed = true;
                        if (pos < j) {
                            return true;
                        }
                        break;
                    } else {
                        if (sc == '\n') {
                            // Unterminated string ends at line break for recovery.
                            closed = true;
                            if (pos <= j) {
                                return true;
                            }
                            j++;
                            break;
                        }
                        j++;
                    }
                }
                if (!closed && pos >= i + 1) {
                    return true;
                }
                i = j;
                continue;
            }
            i++;
        }
        return false;
    }

    private static String extractReceiverBeforeDot(String text, int dotIndex) {
        int end = dotIndex;
        while (end > 0 && (text.charAt(end - 1) == ' ' || text.charAt(end - 1) == '\t')) {
            end--;
        }
        int start = end;
        while (start > 0 && isIdentPart(text.charAt(start - 1))) {
            start--;
        }
        if (start < end && isIdentStart(text.charAt(start))) {
            return text.substring(start, end);
        }
        return null;
    }

    private static ContextKind detectContext(String text, int wordStart, boolean afterDot, GrammarModel grammar) {
        if (afterDot) {
            return ContextKind.AFTER_DOT;
        }
        int lineStart = text.lastIndexOf('\n', Math.max(0, wordStart - 1)) + 1;
        String beforeOnLine = text.substring(lineStart, wordStart);
        List<RawToken> lineTokens = scanTokens(beforeOnLine);

        if (lineTokens.isEmpty()) {
            return ContextKind.STATEMENT_START;
        }

        RawToken firstTok = lineTokens.get(0);
        RawToken lastTok = lineTokens.get(lineTokens.size() - 1);
        String first = firstTok.text();
        String last = lastTok.text();

        if (lineTokens.size() == 1 && ("def".equals(first) || "function".equals(first) || "class".equals(first))) {
            return ContextKind.AFTER_DECLARATION_NAME;
        }
        if (lineTokens.size() == 1 && "else".equals(first)) {
            return ContextKind.AFTER_ELSE;
        }
        if ("for".equals(first)) {
            if (lineTokens.size() == 2 && lastTok.isWord()) {
                return ContextKind.FOR_IN_EXPECTED;
            }
            boolean hasEq = false;
            boolean hasComma = false;
            for (int i = 2; i < lineTokens.size(); i++) {
                String t = lineTokens.get(i).text();
                if ("=".equals(t)) {
                    hasEq = true;
                } else if (",".equals(t)) {
                    hasComma = true;
                }
            }
            if (hasEq && !hasComma && isOperandToken(lastTok)) {
                return ContextKind.FOR_COMMA_EXPECTED;
            }
        }

        boolean isConditionHeader = "if".equals(first) || "while".equals(first) || "elseif".equals(first)
                || ("else".equals(first) && lineTokens.size() >= 2 && "if".equals(lineTokens.get(1).text()));
        if (isConditionHeader) {
            int exprStartIdx = ("else".equals(first)) ? 2 : 1;
            if (lineTokens.size() > exprStartIdx && isOperandToken(lastTok)) {
                boolean hasRelOp = hasRelationalOperator(lineTokens, exprStartIdx, grammar);
                return hasRelOp ? ContextKind.CONDITION_CHAIN_OP : ContextKind.CONDITION_OP_EXPECTED;
            }
            return ContextKind.EXPRESSION;
        }

        // Lvalue at statement start (e.g. "x ", "nums[0] ", "a.balance ") -> assignment or expression operator
        if (firstTok.isWord() && !KEYWORD_SET.contains(first)) {
            boolean hasAssignOrRel = false;
            for (RawToken t : lineTokens) {
                if (isAssignOp(t.text())) {
                    hasAssignOrRel = true;
                    break;
                }
            }
            if (!hasAssignOrRel && isSimpleLvalueEnding(lineTokens) && isOperandToken(lastTok)) {
                return ContextKind.ASSIGN_OP_EXPECTED;
            }
        }

        return ContextKind.EXPRESSION;
    }

    private static boolean hasRelationalOperator(List<RawToken> lineTokens, int fromIdx, GrammarModel grammar) {
        for (int i = fromIdx; i < lineTokens.size(); i++) {
            String t = lineTokens.get(i).text();
            if (grammar.equalityOperators().contains(t) || grammar.comparisonOperators().contains(t)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSimpleLvalueEnding(List<RawToken> lineTokens) {
        if (lineTokens.size() == 1) {
            return true;
        }
        // Allow ident[expr] or ident.ident before assignment operator
        int depth = 0;
        for (int i = 1; i < lineTokens.size(); i++) {
            String t = lineTokens.get(i).text();
            if ("[".equals(t)) {
                depth++;
            } else if ("]".equals(t)) {
                depth = Math.max(0, depth - 1);
            } else if (depth == 0 && !".".equals(t) && !lineTokens.get(i).isWord()) {
                return false;
            }
        }
        return depth == 0;
    }

    private static boolean isOperandToken(RawToken tok) {
        if (tok.kind() == TokenKind.NUMBER || tok.kind() == TokenKind.STRING) {
            return true;
        }
        String t = tok.text();
        if (tok.kind() == TokenKind.WORD) {
            return "true".equals(t) || "false".equals(t) || !KEYWORD_SET.contains(t);
        }
        return ")".equals(t) || "]".equals(t);
    }

    private static Analysis analyzeDocument(String text, int wordStart, int caretPos) {
        Analysis analysis = new Analysis();
        List<RawToken> tokens = scanTokens(text);

        // Track line-by-line structures for classes, functions, variables, and bigrams.
        String prevWord = null;
        int currentClassIndent = -1;

        for (int i = 0; i < tokens.size(); i++) {
            RawToken tok = tokens.get(i);
            boolean overlapsActivePrefix = !(tok.end() <= wordStart || tok.start() >= caretPos);

            if (tok.isWord() && !overlapsActivePrefix) {
                String w = tok.text();
                if (!KEYWORD_SET.contains(w) && !BUILTIN_FUNCTIONS.contains(w)) {
                    analysis.otherIdentifiers.add(w);
                }
                if (tok.end() <= wordStart) {
                    analysis.previousWord = w;
                }
                if (prevWord != null) {
                    analysis.bigrams
                            .computeIfAbsent(prevWord, k -> new HashMap<>())
                            .merge(w, 1, Integer::sum);
                }
                prevWord = w;
            } else if ("\n".equals(tok.text())) {
                prevWord = null;
            } else if (!tok.isWord() && !".".equals(tok.text())) {
                // Keep bigram flow mostly word-to-word, reset on punctuation except spaces.
            }

            if (!tok.isWord()) {
                continue;
            }

            // Detect class / def / assignments.
            String w = tok.text();
            if ("class".equals(w) && i + 1 < tokens.size() && tokens.get(i + 1).isWord()) {
                String clsName = tokens.get(i + 1).text();
                analysis.classes.add(clsName);
                analysis.classMembers.computeIfAbsent(clsName, k -> new ArrayList<>());
                if (tok.start() < wordStart) {
                    currentClassIndent = lineIndentAt(text, tok.start());
                    analysis.currentClassName = clsName;
                    analysis.insideClass = true;
                }
            } else if (("def".equals(w) || "function".equals(w))
                    && i + 1 < tokens.size() && tokens.get(i + 1).isWord()) {
                String fnName = tokens.get(i + 1).text();
                int fnIndent = lineIndentAt(text, tok.start());
                if (analysis.currentClassName != null && fnIndent > currentClassIndent) {
                    if (!"init".equals(fnName)) {
                        addMember(analysis.classMembers.get(analysis.currentClassName), fnName, "method");
                    }
                } else {
                    analysis.functions.add(fnName);
                    if (tok.start() < wordStart && fnIndent <= currentClassIndent) {
                        analysis.insideClass = false;
                        analysis.currentClassName = null;
                    }
                }
                // Extract parameter names inside (...)
                int p = i + 2;
                if (p < tokens.size() && "(".equals(tokens.get(p).text())) {
                    p++;
                    while (p < tokens.size() && !")".equals(tokens.get(p).text())
                            && !"\n".equals(tokens.get(p).text())) {
                        if (tokens.get(p).isWord()) {
                            analysis.variables.add(tokens.get(p).text());
                        }
                        p++;
                    }
                }
            } else if ("for".equals(w) && i + 1 < tokens.size() && tokens.get(i + 1).isWord()) {
                analysis.variables.add(tokens.get(i + 1).text());
            } else if (!KEYWORD_SET.contains(w) && !overlapsActivePrefix) {
                int lineIndent = lineIndentAt(text, tok.start());
                if (tok.start() < wordStart && analysis.insideClass && lineIndent <= currentClassIndent
                        && isAtLineStart(text, tok.start())) {
                    analysis.insideClass = false;
                    analysis.currentClassName = null;
                }

                // Check for assignment: ident = ..., ident += ..., etc.
                if (i + 1 < tokens.size() && isAssignOp(tokens.get(i + 1).text())) {
                    if (isAtLineStart(text, tok.start())) {
                        if (analysis.insideClass && lineIndent > currentClassIndent
                                && lineIndent == currentClassIndent + 4
                                && analysis.currentClassName != null) {
                            addMember(analysis.classMembers.get(analysis.currentClassName), w, "field");
                        }
                        analysis.variables.add(w);
                        inferVarType(tokens, i + 2, w, analysis);
                    }
                }
            }
        }
        return analysis;
    }

    private static void inferVarType(List<RawToken> tokens, int rhsStart, String varName, Analysis analysis) {
        if (rhsStart >= tokens.size()) {
            return;
        }
        RawToken first = tokens.get(rhsStart);
        if ("[".equals(first.text())) {
            analysis.varTypes.put(varName, "__list__");
        } else if ("range".equals(first.text())) {
            analysis.varTypes.put(varName, "__list__");
        } else if (first.isWord() && analysis.classes.contains(first.text())
                && rhsStart + 1 < tokens.size() && "(".equals(tokens.get(rhsStart + 1).text())) {
            analysis.varTypes.put(varName, first.text());
        }
    }

    private static void addMember(List<MemberInfo> members, String name, String kind) {
        if (members == null) {
            return;
        }
        for (MemberInfo m : members) {
            if (m.name().equals(name)) {
                return;
            }
        }
        members.add(new MemberInfo(name, kind));
    }

    private static boolean isAssignOp(String op) {
        return "=".equals(op) || "+=".equals(op) || "-=".equals(op)
                || "*=".equals(op) || "/=".equals(op);
    }

    private static int lineIndentAt(String text, int pos) {
        int lineStart = text.lastIndexOf('\n', Math.max(0, pos - 1)) + 1;
        int indent = 0;
        for (int i = lineStart; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                indent++;
            } else if (c == '\t') {
                indent += 4;
            } else {
                break;
            }
        }
        return indent;
    }

    private static boolean isAtLineStart(String text, int pos) {
        int lineStart = text.lastIndexOf('\n', Math.max(0, pos - 1)) + 1;
        for (int i = lineStart; i < pos; i++) {
            char c = text.charAt(i);
            if (c != ' ' && c != '\t') {
                return false;
            }
        }
        return true;
    }

    private static List<RawToken> scanTokens(String text) {
        List<RawToken> tokens = new ArrayList<>();
        int i = 0;
        int len = text.length();
        while (i < len) {
            char c = text.charAt(i);
            if (c == ' ' || c == '\t' || c == '\r') {
                i++;
                continue;
            }
            if (c == '\n') {
                tokens.add(new RawToken("\n", i, i + 1, TokenKind.NEWLINE));
                i++;
                continue;
            }
            if (c == '/' && i + 1 < len && text.charAt(i + 1) == '/') {
                int end = text.indexOf('\n', i);
                i = (end < 0) ? len : end;
                continue;
            }
            if (c == '"') {
                int j = i + 1;
                while (j < len) {
                    char sc = text.charAt(j);
                    if (sc == '\\' && j + 1 < len) {
                        j += 2;
                    } else if (sc == '"') {
                        j++;
                        break;
                    } else if (sc == '\n') {
                        break;
                    } else {
                        j++;
                    }
                }
                tokens.add(new RawToken(text.substring(i, j), i, j, TokenKind.STRING));
                i = j;
                continue;
            }
            if (isIdentStart(c)) {
                int j = i + 1;
                while (j < len && isIdentPart(text.charAt(j))) {
                    j++;
                }
                tokens.add(new RawToken(text.substring(i, j), i, j, TokenKind.WORD));
                i = j;
                continue;
            }
            if (Character.isDigit(c)) {
                int j = i + 1;
                while (j < len && (Character.isDigit(text.charAt(j)) || text.charAt(j) == '.')) {
                    j++;
                }
                tokens.add(new RawToken(text.substring(i, j), i, j, TokenKind.NUMBER));
                i = j;
                continue;
            }
            if (i + 1 < len && text.charAt(i + 1) == '='
                    && (c == '+' || c == '-' || c == '*' || c == '/' || c == '=' || c == '!' || c == '<' || c == '>')) {
                tokens.add(new RawToken(text.substring(i, i + 2), i, i + 2, TokenKind.OP));
                i += 2;
                continue;
            }
            tokens.add(new RawToken(String.valueOf(c), i, i + 1, TokenKind.OP));
            i++;
        }
        return tokens;
    }

    private record MemberInfo(String name, String kind) {}

    private static final class CandidateInfo {
        final String text;
        String kind;
        int score;

        CandidateInfo(String text, String kind, int score) {
            this.text = text;
            this.kind = kind;
            this.score = score;
        }
    }

    private static final class Analysis {
        final Set<String> variables = new LinkedHashSet<>();
        final Set<String> functions = new LinkedHashSet<>();
        final Set<String> classes = new LinkedHashSet<>();
        final Set<String> otherIdentifiers = new LinkedHashSet<>();
        final Map<String, List<MemberInfo>> classMembers = new LinkedHashMap<>();
        final Map<String, String> varTypes = new HashMap<>();
        final Map<String, Map<String, Integer>> bigrams = new HashMap<>();
        String previousWord = null;
        String currentClassName = null;
        boolean insideClass = false;
    }

    private final class SuggestionRenderer extends JPanel implements ListCellRenderer<Suggestion> {
        private final JLabel textLabel = new JLabel();
        private final JLabel kindLabel = new JLabel();

        SuggestionRenderer() {
            super(new BorderLayout(12, 0));
            setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
            textLabel.setFont(editor.getFont());
            kindLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            add(textLabel, BorderLayout.CENTER);
            add(kindLabel, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(
                JList<? extends Suggestion> list,
                Suggestion value,
                int index,
                boolean isSelected,
                boolean cellHasFocus) {
            setBackground(isSelected ? theme.selectionBackground() : theme.background());
            textLabel.setForeground(theme.foreground());
            kindLabel.setForeground(isSelected ? theme.foreground() : theme.muted());

            textLabel.setText(formatHighlightedText(value.text(), activePrefix));
            kindLabel.setText(value.kind());
            return this;
        }

        private String formatHighlightedText(String candidate, String prefix) {
            if (prefix == null || prefix.isEmpty()) {
                return candidate;
            }
            if (candidate.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) {
                String head = escapeHtml(candidate.substring(0, prefix.length()));
                String tail = escapeHtml(candidate.substring(prefix.length()));
                String accentHex = String.format("#%02x%02x%02x",
                        theme.accent().getRed(), theme.accent().getGreen(), theme.accent().getBlue());
                return "<html><b style='color:" + accentHex + "'>" + head + "</b>" + tail + "</html>";
            }
            return candidate;
        }

        private String escapeHtml(String s) {
            return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    }
}
