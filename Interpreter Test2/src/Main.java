import javax.swing.*;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.text.*;
import javax.swing.event.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyAdapter;
import javax.swing.AbstractAction;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.filechooser.FileNameExtensionFilter;

public class Main extends JFrame {
    private final JTextPane codeEditor; // a CodeEditorPane
    public static JTextArea consoleArea;
    private final JButton runButton, clearButton, stopButton, openButton, saveButton;
    private final JButton lexButton, parseButton, copyConsoleButton, clearConsoleButton;
    private final JButton treeButton, bytecodeButton, grammarButton, examplesButton;
    private final JComboBox<String> engineCombo;
    private final JComboBox<String> examplesCombo;
    private final JLabel statusLabel;
    private final JLabel fileLabel;
    private final JLabel caretLabel;
    private JLabel engineStatusLabel;
    private final JComponent engineSwitch;
    private final Theme.Dot statusDot;
    private final Theme.FlatButton grammarFileButton;
    private final Theme.Segment handParserSegment, grammarParserSegment;
    private JLabel parserStatusLabel;
    private final ExplorerPanel explorer;
    private final JPanel bottomCards;
    private final Theme.Segment outputTab, problemsTab;
    private final DefaultListModel<CompileError.Problem> problemsModel = new DefaultListModel<>();
    private final JList<CompileError.Problem> problemsList;
    private File currentFile;

    public static final Object inputLock = new Object();
    public static int inputStart = 0;

    private Thread currentThread = null;

    public static boolean headless = false;

    public Main() {
        setTitle("DSL Studio — Compilation Techniques");
        setSize(1280, 820);
        setMinimumSize(new Dimension(980, 620));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        UIManager.put("ToolTip.background", Theme.RAISED);
        UIManager.put("ToolTip.foreground", Theme.TEXT);
        UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER), BorderFactory.createEmptyBorder(5, 8, 5, 8)));
        UIManager.put("ToolTip.font", Theme.ui(Font.PLAIN, 12f));
        ToolTipManager.sharedInstance().setInitialDelay(350);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WINDOW);
        setContentPane(root);

        // ---------------------------------------------------------------- buttons
        runButton = new Theme.FlatButton("Run", Theme.Glyph.PLAY, Theme.Kind.RUN);
        stopButton = new Theme.FlatButton("Stop", Theme.Glyph.STOP, Theme.Kind.STOP);
        examplesButton = new Theme.FlatButton("Examples", Theme.Glyph.BOOK, Theme.Kind.GHOST);
        openButton = new Theme.FlatButton("Open", Theme.Glyph.FOLDER, Theme.Kind.GHOST);
        saveButton = new Theme.FlatButton("Save", Theme.Glyph.SAVE, Theme.Kind.GHOST);
        clearButton = new Theme.FlatButton("Clear", Theme.Glyph.ERASE, Theme.Kind.GHOST);
        lexButton = new Theme.FlatButton("Tokens", Theme.Glyph.TOKENS, Theme.Kind.TOOL);
        parseButton = new Theme.FlatButton("Parse", Theme.Glyph.BRACES, Theme.Kind.TOOL);
        treeButton = new Theme.FlatButton("Syntax tree", Theme.Glyph.TREE, Theme.Kind.TOOL);
        bytecodeButton = new Theme.FlatButton("Bytecode", Theme.Glyph.CHIP, Theme.Kind.TOOL);
        grammarButton = new Theme.FlatButton("Grammar LL(1)", Theme.Glyph.TABLE, Theme.Kind.TOOL);
        copyConsoleButton = new Theme.FlatButton("", Theme.Glyph.COPY, Theme.Kind.GHOST);
        clearConsoleButton = new Theme.FlatButton("", Theme.Glyph.TRASH, Theme.Kind.GHOST);

        runButton.setToolTipText("Run the program (Ctrl+Enter)");
        stopButton.setToolTipText("Stop the running program");
        examplesButton.setToolTipText("Browse all sample programs with a preview (Ctrl+E)");
        openButton.setToolTipText("Open a .dsl file");
        saveButton.setToolTipText("Save to a .dsl file (Ctrl+S)");
        clearButton.setToolTipText("Empty the editor");
        lexButton.setToolTipText("Lexer: show the token stream, including INDENT and DEDENT (Ctrl+Shift+L)");
        parseButton.setToolTipText("Parser: show the syntax tree as text (Ctrl+Shift+P)");
        treeButton.setToolTipText("Draw the syntax tree (Ctrl+Shift+T)");
        bytecodeButton.setToolTipText("Compile and show the bytecode (Ctrl+Shift+B)");
        grammarButton.setToolTipText("FIRST / FOLLOW sets and the LL(1) parse table of grammar/DSL.ebnf");
        copyConsoleButton.setToolTipText("Copy the output");
        clearConsoleButton.setToolTipText("Clear the output");

        // The engine choice: a model kept in a combo box, shown as a two-part switch.
        engineCombo = new JComboBox<>(new String[]{"Tree-walking interpreter", "Bytecode VM"});
        Theme.Segment interpreterSegment = new Theme.Segment("Interpreter");
        Theme.Segment vmSegment = new Theme.Segment("Bytecode VM");
        interpreterSegment.setToolTipText("Run by walking the syntax tree");
        vmSegment.setToolTipText("Compile to bytecode and run it on the virtual machine");
        ButtonGroup engines = new ButtonGroup();
        engines.add(interpreterSegment);
        engines.add(vmSegment);
        interpreterSegment.setSelected(true);
        interpreterSegment.addActionListener(e -> engineCombo.setSelectedIndex(0));
        vmSegment.addActionListener(e -> engineCombo.setSelectedIndex(1));
        engineCombo.addActionListener(e -> {
            boolean vm = engineCombo.getSelectedIndex() == 1;
            (vm ? vmSegment : interpreterSegment).setSelected(true);
            if (engineStatusLabel != null) engineStatusLabel.setText(vm ? "Bytecode VM" : "Interpreter");
        });
        engineSwitch = Theme.segmentGroup(interpreterSegment, vmSegment);

        // The parser choice: hand-written recursive descent, or the table-driven parser that
        // reads its syntax from a grammar file when the program runs.
        handParserSegment = new Theme.Segment("Hand-written");
        grammarParserSegment = new Theme.Segment("From grammar");
        handParserSegment.setToolTipText("Recursive-descent parser written in Java (GrammarParser), one method per rule");
        grammarParserSegment.setToolTipText("Table-driven LL(1) parser: reads the grammar file, builds the parse table, parses with a stack");
        ButtonGroup parsers = new ButtonGroup();
        parsers.add(handParserSegment);
        parsers.add(grammarParserSegment);
        handParserSegment.setSelected(true);
        handParserSegment.addActionListener(e -> setParserMode(false));
        grammarParserSegment.addActionListener(e -> setParserMode(true));
        JComponent parserSwitch = Theme.segmentGroup(handParserSegment, grammarParserSegment);
        grammarFileButton = new Theme.FlatButton("DSL.ebnf", Theme.Glyph.FILE, Theme.Kind.GHOST);
        grammarFileButton.setToolTipText("Choose the grammar file the grammar-driven parser reads");
        grammarFileButton.addActionListener(e -> chooseGrammarFile());

        // Kept for the quick list of examples (and older scripts); the sidebar is the main way in.
        examplesCombo = new JComboBox<>();
        examplesCombo.addItem("— Load example —");
        for (String name : listExamplePrograms()) {
            examplesCombo.addItem(name);
        }

        // ---------------------------------------------------------------- header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.HEADER);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(10, 16, 10, 14)));

        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        brand.setOpaque(false);
        brand.add(Theme.logo(32));
        brand.add(Box.createHorizontalStrut(11));
        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 0));
        titles.setOpaque(false);
        JLabel appName = new JLabel("DSL Studio");
        appName.setFont(Theme.ui(Font.BOLD, 15.5f));
        appName.setForeground(Theme.TEXT);
        JLabel appSub = new JLabel("Lexer · LL(1) parser · Interpreter · Bytecode VM");
        appSub.setFont(Theme.ui(Font.PLAIN, 11.5f));
        appSub.setForeground(Theme.MUTED);
        titles.add(appName);
        titles.add(appSub);
        brand.add(titles);
        header.add(brand, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JLabel parserLabel = new JLabel("Parser");
        parserLabel.setFont(Theme.ui(Font.PLAIN, 12f));
        parserLabel.setForeground(Theme.MUTED);
        actions.add(parserLabel);
        actions.add(parserSwitch);
        actions.add(grammarFileButton);
        actions.add(Box.createHorizontalStrut(10));
        JLabel runWith = new JLabel("Run with");
        runWith.setFont(Theme.ui(Font.PLAIN, 12f));
        runWith.setForeground(Theme.MUTED);
        actions.add(runWith);
        actions.add(engineSwitch);
        actions.add(Box.createHorizontalStrut(6));
        actions.add(runButton);
        actions.add(stopButton);
        header.add(actions, BorderLayout.EAST);

        // ---------------------------------------------------------------- toolbar
        JPanel toolbar = new JPanel();
        toolbar.setLayout(new BoxLayout(toolbar, BoxLayout.X_AXIS));
        toolbar.setBackground(Theme.WINDOW);
        toolbar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(7, 10, 7, 12)));
        for (JComponent c : new JComponent[]{examplesButton, openButton, saveButton, clearButton}) {
            toolbar.add(c);
            toolbar.add(Box.createHorizontalStrut(2));
        }
        toolbar.add(Box.createHorizontalStrut(8));
        toolbar.add(Theme.separator());
        toolbar.add(Box.createHorizontalStrut(12));
        JLabel compilerLabel = Theme.sectionLabel("Compiler");
        toolbar.add(compilerLabel);
        toolbar.add(Box.createHorizontalStrut(10));
        for (JComponent c : new JComponent[]{lexButton, parseButton, treeButton, bytecodeButton, grammarButton}) {
            toolbar.add(c);
            toolbar.add(Box.createHorizontalStrut(6));
        }
        toolbar.add(Box.createHorizontalGlue());

        JPanel top = new JPanel(new BorderLayout());
        top.add(header, BorderLayout.NORTH);
        top.add(toolbar, BorderLayout.SOUTH);
        root.add(top, BorderLayout.NORTH);

        // ---------------------------------------------------------------- editor
        CodeEditorPane editor = new CodeEditorPane();
        codeEditor = editor;
        Font editorFont = Theme.mono(14.5f);
        codeEditor.setContentType("text/plain");
        codeEditor.setFont(editorFont);
        codeEditor.setMargin(new Insets(10, 14, 10, 14));
        codeEditor.setForeground(Theme.TEXT);
        codeEditor.setCaretColor(Theme.BLUE);
        codeEditor.setSelectionColor(Theme.SELECTION);
        codeEditor.setSelectedTextColor(Theme.TEXT);

        SyntaxHighlighter.attach(codeEditor, new SyntaxHighlighter.Palette(
                Theme.TEXT, Theme.SYN_KEYWORD, Theme.SYN_STRING, Theme.SYN_COMMENT, Theme.SYN_NUMBER));

        GrammarModel grammarModel = GrammarModel.getDefault();
        Autocomplete autocomplete = Autocomplete.attach(codeEditor, new Autocomplete.Theme(
                Theme.RAISED, Theme.BORDER, new Color(0x1F6FEB), Theme.TEXT, Theme.BLUE, Theme.MUTED), grammarModel);
        SmartIndent.attach(codeEditor, grammarModel);

        codeEditor.setFocusTraversalKeysEnabled(false);
        codeEditor.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (!e.isConsumed() && !autocomplete.isPopupVisible() && e.getKeyCode() == KeyEvent.VK_TAB) {
                    try {
                        int pos = codeEditor.getCaretPosition();
                        codeEditor.getDocument().insertString(pos, "    ", null);
                    } catch (BadLocationException ignored) {
                    }
                    e.consume();
                }
            }
        });
        codeEditor.addCaretListener(e -> updateCaretLabel());
        // Error marks belong to the text they were found in: editing clears them.
        codeEditor.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { clearErrorMarks(); }
            public void removeUpdate(DocumentEvent e) { clearErrorMarks(); }
            public void changedUpdate(DocumentEvent e) { }
        });

        JScrollPane editorScroll = new JScrollPane(codeEditor);
        Theme.style(editorScroll, Theme.EDITOR);
        LineGutter gutter = new LineGutter(editor);
        gutter.setFont(editorFont);
        editorScroll.setRowHeaderView(gutter);
        editorScroll.getRowHeader().setBackground(Theme.EDITOR);

        fileLabel = new JLabel("Untitled");
        fileLabel.setFont(Theme.ui(Font.PLAIN, 12.5f));
        fileLabel.setForeground(Theme.TEXT);
        fileLabel.setIcon(Theme.icon(Theme.Glyph.FILE, 14, Theme.BLUE));
        fileLabel.setIconTextGap(8);
        JPanel editorTab = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        editorTab.setBackground(Theme.EDITOR);
        editorTab.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(2, 0, 0, 0, Theme.BLUE),
                BorderFactory.createEmptyBorder(7, 14, 7, 18)));
        editorTab.add(fileLabel);
        JPanel editorTabs = new JPanel(new BorderLayout());
        editorTabs.setBackground(Theme.PANEL);
        editorTabs.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER));
        editorTabs.add(editorTab, BorderLayout.WEST);
        JLabel shortcuts = new JLabel("Ctrl+Enter run   ·   Ctrl+Space suggestions   ·   Ctrl+E examples   ");
        shortcuts.setFont(Theme.ui(Font.PLAIN, 11.5f));
        shortcuts.setForeground(Theme.FAINT);
        editorTabs.add(shortcuts, BorderLayout.EAST);

        JPanel editorPanel = new JPanel(new BorderLayout());
        editorPanel.setBackground(Theme.EDITOR);
        editorPanel.add(editorTabs, BorderLayout.NORTH);
        editorPanel.add(editorScroll, BorderLayout.CENTER);

        // ---------------------------------------------------------------- output and problems
        consoleArea = new JTextArea(12, 50);
        consoleArea.setFont(Theme.mono(13.5f));
        consoleArea.setMargin(new Insets(10, 16, 10, 16));
        consoleArea.setLineWrap(true);
        consoleArea.setWrapStyleWord(true);
        consoleArea.setBackground(Theme.PANEL);
        consoleArea.setForeground(new Color(0xD1D9E0));
        consoleArea.setCaretColor(Theme.BLUE);
        consoleArea.setSelectionColor(Theme.SELECTION);
        consoleArea.setSelectedTextColor(Theme.TEXT);
        consoleArea.setEditable(false);
        ((AbstractDocument) consoleArea.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr)
                    throws BadLocationException {
                if (offset >= inputStart) {
                    super.insertString(fb, offset, string, attr);
                }
            }
            @Override
            public void remove(FilterBypass fb, int offset, int length)
                    throws BadLocationException {
                if (offset >= inputStart) {
                    super.remove(fb, offset, length);
                }
            }
            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                    throws BadLocationException {
                if (offset >= inputStart) {
                    super.replace(fb, offset, length, text, attrs);
                }
            }
        });
        consoleArea.addCaretListener(e -> {
            if (consoleArea.getCaretPosition() < inputStart) {
                SwingUtilities.invokeLater(() -> consoleArea.setCaretPosition(inputStart));
            }
        });
        consoleArea.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (consoleArea.getCaretPosition() < inputStart) {
                    consoleArea.setCaretPosition(inputStart);
                }
            }
        });
        consoleArea.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    if (consoleArea.getCaretPosition() >= inputStart) {
                        e.consume();
                        SwingUtilities.invokeLater(() -> {
                            consoleArea.append("\n");
                            consoleArea.setCaretPosition(consoleArea.getDocument().getLength());
                        });
                        synchronized (inputLock) {
                            inputLock.notify();
                        }
                    }
                }
            }
        });
        JScrollPane consoleScroll = new JScrollPane(consoleArea);
        Theme.style(consoleScroll, Theme.PANEL);

        problemsList = new JList<>(problemsModel);
        problemsList.setBackground(Theme.PANEL);
        problemsList.setCellRenderer(new ProblemRenderer());
        problemsList.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        problemsList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int i = problemsList.locationToIndex(e.getPoint());
                if (i >= 0 && problemsList.getCellBounds(i, i).contains(e.getPoint())) {
                    CompileError.Problem p = problemsModel.get(i);
                    if (p.line() > 0) {
                        scrollToEditorLine(p.line());
                    }
                }
            }
        });
        JScrollPane problemsScroll = new JScrollPane(problemsList);
        Theme.style(problemsScroll, Theme.PANEL);

        bottomCards = new JPanel(new CardLayout());
        bottomCards.add(consoleScroll, "output");
        bottomCards.add(problemsScroll, "problems");

        outputTab = new Theme.Segment("Output");
        problemsTab = new Theme.Segment("Problems");
        outputTab.setTabStyle(true);
        problemsTab.setTabStyle(true);
        ButtonGroup bottomTabs = new ButtonGroup();
        bottomTabs.add(outputTab);
        bottomTabs.add(problemsTab);
        outputTab.setSelected(true);
        outputTab.addActionListener(e -> showBottom("output"));
        problemsTab.addActionListener(e -> showBottom("problems"));

        JPanel bottomHeader = new JPanel(new BorderLayout());
        bottomHeader.setBackground(Theme.PANEL);
        bottomHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(3, 8, 3, 8)));
        JPanel tabRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
        tabRow.setOpaque(false);
        tabRow.add(outputTab);
        tabRow.add(problemsTab);
        bottomHeader.add(tabRow, BorderLayout.WEST);
        JPanel consoleActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        consoleActions.setOpaque(false);
        consoleActions.add(copyConsoleButton);
        consoleActions.add(clearConsoleButton);
        bottomHeader.add(consoleActions, BorderLayout.EAST);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBackground(Theme.PANEL);
        bottomPanel.add(bottomHeader, BorderLayout.NORTH);
        bottomPanel.add(bottomCards, BorderLayout.CENTER);

        // ---------------------------------------------------------------- sidebar and layout
        explorer = new ExplorerPanel(examplesDirectory(), this::loadExampleByName);
        explorer.setPreferredSize(new Dimension(236, 400));
        explorer.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER));

        JSplitPane editorAndOutput = Theme.split(JSplitPane.VERTICAL_SPLIT, editorPanel, bottomPanel);
        editorAndOutput.setResizeWeight(0.66);
        editorAndOutput.setDividerLocation(430);
        JSplitPane main = Theme.split(JSplitPane.HORIZONTAL_SPLIT, explorer, editorAndOutput);
        main.setDividerLocation(236);
        root.add(main, BorderLayout.CENTER);

        // ---------------------------------------------------------------- status bar
        statusDot = new Theme.Dot();
        statusLabel = new JLabel("Ready");
        statusLabel.setFont(Theme.ui(Font.PLAIN, 12f));
        statusLabel.setForeground(Theme.TEXT);
        caretLabel = new JLabel("Ln 1, Col 1");
        engineStatusLabel = new JLabel("Interpreter");
        JLabel javaLabel = new JLabel("Java " + Runtime.version().feature());
        JLabel grammarLabel = new JLabel("Parser: hand-written");
        parserStatusLabel = grammarLabel;
        for (JLabel l : new JLabel[]{caretLabel, engineStatusLabel, javaLabel, grammarLabel}) {
            l.setFont(Theme.ui(Font.PLAIN, 12f));
            l.setForeground(Theme.MUTED);
        }
        engineStatusLabel.setIcon(Theme.icon(Theme.Glyph.CHIP, 13, Theme.VIOLET));
        engineStatusLabel.setIconTextGap(6);

        JPanel statusLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        statusLeft.setOpaque(false);
        statusLeft.add(statusDot);
        statusLeft.add(statusLabel);
        JPanel statusRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 18, 0));
        statusRight.setOpaque(false);
        statusRight.add(grammarLabel);
        statusRight.add(engineStatusLabel);
        statusRight.add(caretLabel);
        statusRight.add(javaLabel);
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBackground(Theme.HEADER);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(6, 8, 6, 6)));
        statusBar.add(statusLeft, BorderLayout.WEST);
        statusBar.add(statusRight, BorderLayout.EAST);
        root.add(statusBar, BorderLayout.SOUTH);

        // ---------------------------------------------------------------- actions
        runButton.addActionListener((ActionEvent e) -> runCode());
        clearButton.addActionListener((ActionEvent e) -> {
            codeEditor.setText("");
            setStatus("Editor cleared", false);
            updateCaretLabel();
        });
        stopButton.addActionListener((ActionEvent e) -> stopExecution());
        openButton.addActionListener((ActionEvent e) -> openFromDisk());
        saveButton.addActionListener((ActionEvent e) -> saveToDisk(false));
        lexButton.addActionListener((ActionEvent e) -> showLexerTokens());
        parseButton.addActionListener((ActionEvent e) -> showParseTree());
        treeButton.addActionListener((ActionEvent e) -> showSyntaxTreeWindow());
        examplesButton.addActionListener((ActionEvent e) -> showExamplesDialog());
        bytecodeButton.addActionListener((ActionEvent e) -> showBytecode());
        grammarButton.addActionListener((ActionEvent e) -> showGrammarWindow());
        copyConsoleButton.addActionListener((ActionEvent e) -> copyConsoleToClipboard());
        clearConsoleButton.addActionListener((ActionEvent e) -> clearConsoleOutput());
        examplesCombo.addActionListener(e -> {
            if (examplesCombo.getSelectedIndex() <= 0) {
                return;
            }
            String selected = (String) examplesCombo.getSelectedItem();
            loadExampleByName(selected);
            examplesCombo.setSelectedIndex(0);
        });

        bindKey("control ENTER", "run", this::runCode);
        bindKey("control S", "save", () -> saveToDisk(false));
        bindKey("control shift L", "lex", this::showLexerTokens);
        bindKey("control shift P", "parse", this::showParseTree);
        bindKey("control shift T", "tree", this::showSyntaxTreeWindow);
        bindKey("control shift B", "bytecode", this::showBytecode);
        bindKey("control E", "examples", this::showExamplesDialog);

        codeEditor.setText(defaultStarterProgram());
        codeEditor.setCaretPosition(0);
        updateCaretLabel();
        setStatus("Ready — pick an example on the left, or press Ctrl+Enter to run", false);

        setLocationRelativeTo(null);
        setVisible(true);
    }

    private void bindKey(String keyStroke, String name, Runnable action) {
        codeEditor.getInputMap().put(KeyStroke.getKeyStroke(keyStroke), name);
        codeEditor.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    // ---------------------------------------------------------------- output / problems panel

    private void showBottom(String card) {
        ((CardLayout) bottomCards.getLayout()).show(bottomCards, card);
        (card.equals("problems") ? problemsTab : outputTab).setSelected(true);
    }

    /** Lists errors in the Problems tab and marks their lines in the editor. */
    private void showProblems(List<CompileError.Problem> problems) {
        problemsModel.clear();
        java.util.Map<Integer, String> marks = new java.util.LinkedHashMap<>();
        for (CompileError.Problem p : problems) {
            problemsModel.addElement(p);
            if (p.line() > 0) {
                marks.putIfAbsent(p.line(), p.message());
            }
        }
        ((CodeEditorPane) codeEditor).setErrorLines(marks);
        problemsTab.setText(problems.isEmpty() ? "Problems" : "Problems  " + problems.size());
        problemsTab.setBadge(!problems.isEmpty());
    }

    private void clearErrorMarks() {
        CodeEditorPane editor = (CodeEditorPane) codeEditor;
        if (!editor.errorLines().isEmpty()) {
            editor.setErrorLines(java.util.Map.of());
        }
    }

    /** One problem in the list: a red mark, the line number and the message. */
    private static final class ProblemRenderer extends JPanel implements ListCellRenderer<CompileError.Problem> {
        private final JLabel line = new JLabel();
        private final JLabel message = new JLabel();

        ProblemRenderer() {
            super(new BorderLayout(10, 0));
            setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));
            line.setIcon(Theme.icon(Theme.Glyph.WARN, 14, Theme.RED));
            line.setIconTextGap(8);
            line.setFont(Theme.ui(Font.PLAIN, 12.5f));
            line.setForeground(Theme.MUTED);
            line.setPreferredSize(new Dimension(96, 20));
            message.setFont(Theme.ui(Font.PLAIN, 13f));
            message.setForeground(Theme.TEXT);
            add(line, BorderLayout.WEST);
            add(message, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends CompileError.Problem> list, CompileError.Problem p,
                                                      int index, boolean selected, boolean focus) {
            line.setText(p.line() > 0 ? "Line " + p.line()
                    : p.message().startsWith("The grammar file") ? "Grammar" : "Run time");
            message.setText(p.message());
            setBackground(selected ? Theme.RAISED : Theme.PANEL);
            return this;
        }
    }

    private Font resolveMonospaceFont(int size) {
        String[] preferred = {"JetBrains Mono", "Consolas", "Cascadia Mono", "Courier New"};
        String[] available = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        java.util.Set<String> families = java.util.Set.of(available);
        for (String name : preferred) {
            if (families.contains(name)) {
                return new Font(name, Font.PLAIN, size);
            }
        }
        return new Font(Font.MONOSPACED, Font.PLAIN, size);
    }

    private void updateCaretLabel() {
        String text = codeEditor.getText();
        int pos = Math.min(codeEditor.getCaretPosition(), text.length());
        int line = 1;
        int col = 1;
        for (int i = 0; i < pos; i++) {
            if (text.charAt(i) == '\n') {
                line++;
                col = 1;
            } else {
                col++;
            }
        }
        caretLabel.setText("Ln " + line + ", Col " + col);
    }

    private void showLexerTokens() {
        showBottom("output");
        String code = codeEditor.getText();
        if (code.isEmpty()) {
            setStatus("Nothing to lex", true);
            return;
        }
        try {
            Lexer lexer = new Lexer(code);
            List<Token> tokens = lexer.tokenize();
            StringBuilder sb = new StringBuilder();
            for (CompileError.Problem p : lexer.errors) {
                sb.append(p).append('\n');
            }
            sb.append("--- Lexer output (").append(tokens.size()).append(" tokens) ---\n");
            for (Token t : tokens) {
                if (t.type == TokenType.EOF) {
                    continue;
                }
                sb.append(t).append('\n');
            }
            consoleArea.setText(sb.toString());
            consoleArea.setEditable(false);
            setStatus("Lexer finished — see console", false);
        } catch (Exception ex) {
            consoleArea.setText("Lex error: " + ErrorMessages.friendly(ex) + "\n");
            setStatus("Lexer failed", true);
            Integer lexLine = ErrorMessages.parseLineNumber(ErrorMessages.friendly(ex));
            showProblems(List.of(new CompileError.Problem(lexLine == null ? 0 : lexLine, ErrorMessages.friendly(ex))));
        }
    }

    private void showParseTree() {
        showBottom("output");
        String code = codeEditor.getText();
        if (code.isEmpty()) {
            setStatus("Nothing to parse", true);
            return;
        }
        try {
            ASTNode ast = Parser.parseSource(code);
            String tree = AstPrinter.print(ast);
            if (Parser.useGrammarFile) {
                GrammarDrivenParser.ParseNode cst = GrammarDrivenParser.parseTree(code);
                consoleArea.setText("--- AST, built from the parse tree by AstBuilder ---\n" + tree
                        + "\n--- Parse tree from the LL(1) table of " + GrammarDrivenParser.grammarFile().getFileName()
                        + " (helper rules made from [ ], { } and ( ) are in [brackets]) ---\n"
                        + GrammarDrivenParser.printTree(cst));
            } else {
                consoleArea.setText("--- AST (grammar rule program → Block) ---\n" + tree);
            }
            consoleArea.setEditable(false);
            setStatus("Parse finished — see console", false);
        } catch (CompileError ex) {
            showCompileErrors(ex);
        } catch (Exception ex) {
            consoleArea.setText("Parse error: " + ErrorMessages.friendly(ex) + "\n");
            setStatus("Parse failed", true);
            Integer line = ErrorMessages.parseLineNumber(ErrorMessages.friendly(ex));
            showProblems(List.of(new CompileError.Problem(line == null ? 0 : line, ErrorMessages.friendly(ex))));
            if (line != null) {
                scrollToEditorLine(line);
            }
        }
    }

    private void copyConsoleToClipboard() {
        String text = consoleArea.getText();
        if (text.isEmpty()) {
            setStatus("Console is empty", false);
            return;
        }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
        setStatus("Console copied", false);
    }

    private void clearConsoleOutput() {
        consoleArea.setText("");
        inputStart = 0;
        consoleArea.setEditable(false);
        setStatus("Console cleared", false);
    }

    private void setStatus(String text, boolean isError) {
        statusLabel.setText(text);
        statusLabel.setForeground(isError ? new Color(0xFF938A) : Theme.TEXT);
        boolean working = text.startsWith("Running") || text.startsWith("Stopping");
        statusDot.setColor(isError ? Theme.RED : working ? Theme.AMBER : Theme.GREEN);
    }

    private void setBusy(boolean busy) {
        runButton.setEnabled(!busy);
        openButton.setEnabled(!busy);
        saveButton.setEnabled(!busy);
        examplesCombo.setEnabled(!busy);
        lexButton.setEnabled(!busy);
        parseButton.setEnabled(!busy);
        clearButton.setEnabled(!busy);
        treeButton.setEnabled(!busy);
        examplesButton.setEnabled(!busy);
        bytecodeButton.setEnabled(!busy);
        engineCombo.setEnabled(!busy);
        grammarButton.setEnabled(!busy);
        for (Component c : engineSwitch.getComponents()) {
            c.setEnabled(!busy);
        }
        stopButton.setEnabled(busy);
        handParserSegment.setEnabled(!busy);
        grammarParserSegment.setEnabled(!busy);
        grammarFileButton.setEnabled(!busy);
    }

    /** Sends program output to the console in whole chunks, decoding UTF-8 correctly. */
    private static final class ConsoleOutputStream extends OutputStream {
        private final java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();

        @Override
        public synchronized void write(int b) {
            buffer.write(b);
            if (b == '\n') {
                flush();
            }
        }

        @Override
        public synchronized void write(byte[] b, int off, int len) {
            buffer.write(b, off, len);
            flush();
        }

        @Override
        public synchronized void flush() {
            if (buffer.size() == 0) {
                return;
            }
            String text = buffer.toString(StandardCharsets.UTF_8);
            buffer.reset();
            SwingUtilities.invokeLater(() -> {
                consoleArea.append(text);
                consoleArea.setCaretPosition(consoleArea.getDocument().getLength());
            });
        }
    }

    private void showExamplesDialog() {
        ExamplesDialog dialog = new ExamplesDialog(this, examplesDirectory(), (fileName, run) -> {
            loadExampleByName(fileName);
            if (run) {
                runCode();
            }
        }, resolveMonospaceFont(13));
        dialog.setVisible(true);
    }

    private void showSyntaxTreeWindow() {
        String code = codeEditor.getText();
        if (code.isBlank()) {
            setStatus("Nothing to draw", true);
            return;
        }
        try {
            ASTNode ast = Parser.parseSource(code);
            String title = currentFile != null ? currentFile.getName() : fileLabel.getText();
            new SyntaxTreeView(ast, title).setVisible(true);
            setStatus("Syntax tree opened in a new window", false);
        } catch (CompileError ex) {
            showCompileErrors(ex);
        }
    }

    private void showBytecode() {
        showBottom("output");
        String code = codeEditor.getText();
        if (code.isBlank()) {
            setStatus("Nothing to compile", true);
            return;
        }
        try {
            Chunk main = BytecodeCompiler.compileProgram(Parser.parseSource(code));
            consoleArea.setText("--- Bytecode (stack machine instructions) ---\n" + main.disassemble());
            consoleArea.setCaretPosition(0);
            consoleArea.setEditable(false);
            setStatus("Compiled to bytecode — see console", false);
        } catch (CompileError ex) {
            showCompileErrors(ex);
        }
    }

    /** Switches between the hand-written parser and the one that reads the grammar file. */
    private void setParserMode(boolean fromGrammar) {
        Parser.useGrammarFile = fromGrammar;
        (fromGrammar ? grammarParserSegment : handParserSegment).setSelected(true);
        String file = GrammarDrivenParser.grammarFile().getFileName().toString();
        grammarFileButton.setText(file);
        if (!fromGrammar) {
            SyntaxHighlighter.setKeywords(SyntaxHighlighter.DEFAULT_KEYWORDS);
            parserStatusLabel.setText("Parser: hand-written");
            setStatus("Parser: hand-written recursive descent", false);
            return;
        }
        try {
            GrammarAnalyzer g = GrammarDrivenParser.grammar();
            java.util.Set<String> words = new java.util.LinkedHashSet<>();
            for (String t : g.terminals()) {
                String inner = t.startsWith("\"") ? t.substring(1, t.length() - 1) : "";
                if (!inner.isEmpty() && Character.isLetter(inner.charAt(0))) {
                    words.add(inner);
                }
            }
            SyntaxHighlighter.setKeywords(words);
            parserStatusLabel.setText("Parser: " + file + " (LL(1) table)");
            setStatus("Parser reads " + file + ": " + g.productions().size() + " productions, "
                    + g.filledCells() + " table cells, " + words.size() + " keywords", false);
            showProblems(List.of());
        } catch (CompileError ex) {
            parserStatusLabel.setText("Parser: " + file + " (not usable)");
            consoleArea.setText(ex.getMessage() + "\n");
            showProblems(ex.problems());
            showBottom("problems");
            setStatus("This grammar can't drive the parser — see Problems", true);
        }
    }

    private void chooseGrammarFile() {
        JFileChooser chooser = new JFileChooser(GrammarDrivenParser.grammarFile().toAbsolutePath().getParent().toFile());
        chooser.setDialogTitle("Grammar file for the grammar-driven parser");
        chooser.setFileFilter(new FileNameExtensionFilter("EBNF grammar (*.ebnf)", "ebnf"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            GrammarDrivenParser.setGrammarFile(chooser.getSelectedFile().toPath());
            setParserMode(true);
        }
    }

    private void showGrammarWindow() {
        Path file = GrammarDrivenParser.grammarFile();
        try {
            GrammarAnalyzer analyzer = GrammarAnalyzer.analyzeFile(file);
            new GrammarWindow(analyzer, file).setVisible(true);
            setStatus(analyzer.isLL1() ? "Grammar is LL(1): no conflicts" : "Grammar has LL(1) conflicts", !analyzer.isLL1());
        } catch (Exception ex) {
            setStatus("Could not read grammar: " + ex.getMessage(), true);
        }
    }

    private void showCompileErrors(CompileError ex) {
        consoleArea.setText(ex.getMessage() + "\n");
        consoleArea.setEditable(false);
        int count = ex.problems().size();
        setStatus(count == 1 ? "Error at line " + ex.firstLine() : count + " errors — first at line " + ex.firstLine(), true);
        scrollToEditorLine(ex.firstLine());
        showProblems(ex.problems());
        showBottom("problems");
    }

    private Path examplesDirectory() {
        Path cwd = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path direct = cwd.resolve("examples");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path project = cwd.resolve("Interpreter Test2").resolve("examples");
        if (Files.isDirectory(project)) {
            return project; // started from the repository root, e.g. by VS Code
        }
        Path parent = cwd.getParent();
        if (parent != null && Files.isDirectory(parent.resolve("examples"))) {
            return parent.resolve("examples");
        }
        return direct;
    }

    private List<String> listExamplePrograms() {
        Path dir = examplesDirectory();
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> paths = Files.list(dir)) {
            return paths
                    .filter(p -> p.toString().endsWith(".dsl"))
                    .map(p -> p.getFileName().toString())
                    .sorted()
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private void loadExampleByName(String fileName) {
        try {
            Path path = examplesDirectory().resolve(fileName);
            // Windows line endings would shift the syntax colours, so the editor gets \n only.
            String code = Files.readString(path, StandardCharsets.UTF_8).replace("\r\n", "\n");
            useGrammarFor(fileName);
            codeEditor.setText(code);
            codeEditor.setCaretPosition(0);
            updateCaretLabel();
            currentFile = null;
            fileLabel.setText(fileName);
            explorer.setOpenFile(fileName);
            showProblems(List.of());
            setStatus("Loaded " + fileName, false);
        } catch (IOException ex) {
            setStatus("Could not load example: " + ex.getMessage(), true);
        }
    }

    /**
     * An example in a subfolder (examples/indonesian/...) is written for grammar/variants/indonesian.ebnf:
     * switch the parser to that grammar. A standard example goes back to grammar/DSL.ebnf if another
     * grammar was chosen, so it parses with either parser.
     */
    private void useGrammarFor(String fileName) {
        int slash = fileName.indexOf('/');
        if (slash > 0) {
            String variant = fileName.substring(0, slash);
            Path grammar = GrammarAnalyzer.locateGrammar().resolveSibling("variants").resolve(variant + ".ebnf");
            if (Files.isRegularFile(grammar)) {
                GrammarDrivenParser.setGrammarFile(grammar);
                setParserMode(true);
            }
            return;
        }
        Path standard = GrammarAnalyzer.locateGrammar().toAbsolutePath().normalize();
        if (!GrammarDrivenParser.grammarFile().toAbsolutePath().normalize().equals(standard)) {
            GrammarDrivenParser.setGrammarFile(null);
            setParserMode(Parser.useGrammarFile);
        }
    }

    private static String defaultStarterProgram() {
        return """
                x = 1 + 3
                print "Number x is : " + x

                for i = 1, 3
                    print i
                """;
    }

    private void openFromDisk() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Open program");
        chooser.setFileFilter(new FileNameExtensionFilter("DSL source (*.dsl, *.txt)", "dsl", "txt"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        try {
            codeEditor.setText(Files.readString(file.toPath(), StandardCharsets.UTF_8).replace("\r\n", "\n"));
            codeEditor.setCaretPosition(0);
            updateCaretLabel();
            currentFile = file;
            fileLabel.setText(file.getName());
            explorer.setOpenFile(null);
            setStatus("Opened " + file.getName(), false);
        } catch (IOException ex) {
            setStatus("Open failed: " + ex.getMessage(), true);
        }
    }

    private void saveToDisk(boolean forceChooser) {
        if (currentFile == null || forceChooser) {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Save program");
            chooser.setFileFilter(new FileNameExtensionFilter("DSL source (*.dsl)", "dsl"));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            File file = chooser.getSelectedFile();
            String name = file.getName();
            if (!name.toLowerCase().endsWith(".dsl")) {
                file = new File(file.getParentFile(), name + ".dsl");
            }
            currentFile = file;
        }
        try {
            Files.writeString(currentFile.toPath(), codeEditor.getText(), StandardCharsets.UTF_8);
            fileLabel.setText(currentFile.getName());
            explorer.setOpenFile(null);
            setStatus("Saved " + currentFile.getName(), false);
        } catch (IOException ex) {
            setStatus("Save failed: " + ex.getMessage(), true);
        }
    }

    private void runCode() {
        String code = codeEditor.getText();
        if (code.isEmpty()) {
            consoleArea.setText("Error: No code entered.\n");
            setStatus("No code to run", true);
            return;
        }

        Main.headless = false;
        haltRunningThread();
        showProblems(List.of());
        showBottom("output");
        consoleArea.setText("");
        inputStart = 0;
        setBusy(true);
        setStatus("Running…", false);

        final boolean useVM = engineCombo.getSelectedIndex() == 1;
        currentThread = new Thread(() -> {
            PrintStream originalOut = System.out;
            try {
                PrintStream ps = new PrintStream(new ConsoleOutputStream(), true, StandardCharsets.UTF_8);
                System.setOut(ps);

                ASTNode ast = Parser.parseSource(code);
                String finished;
                long start = System.nanoTime();
                if (useVM) {
                    VM vm = new VM();
                    vm.run(ast);
                    finished = String.format("Finished successfully — bytecode VM, %,d instructions, %.0f ms",
                            vm.instructionsExecuted(), (System.nanoTime() - start) / 1e6);
                } else {
                    new Interpreter().run(ast);
                    finished = String.format("Finished successfully — tree-walking interpreter, %.0f ms",
                            (System.nanoTime() - start) / 1e6);
                }

                System.out.flush();
                SwingUtilities.invokeLater(() -> {
                    setBusy(false);
                    setStatus(finished, false);
                });
            } catch (ExecutionCancelled ex) {
                SwingUtilities.invokeLater(() -> {
                    consoleArea.append("\n[Stopped]\n");
                    consoleArea.setEditable(false);
                    setBusy(false);
                    setStatus("Stopped", false);
                });
            } catch (CompileError ex) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(false);
                    showCompileErrors(ex);
                });
            } catch (StackOverflowError ex) {
                SwingUtilities.invokeLater(() -> {
                    consoleArea.append("\nError: too many nested calls (infinite recursion?)\n");
                    consoleArea.setEditable(false);
                    setBusy(false);
                    setStatus("Runtime error: recursion too deep", true);
                    showProblems(List.of(new CompileError.Problem(0, "Too many nested calls (infinite recursion?)")));
                });
            } catch (Exception ex) {
                String msg = ErrorMessages.friendly(ex);
                Integer line = ErrorMessages.parseLineNumber(msg);
                SwingUtilities.invokeLater(() -> {
                    consoleArea.append("\nError: " + msg + "\n");
                    consoleArea.setEditable(false);
                    setBusy(false);
                    if (line != null) {
                        setStatus("Error at line " + line, true);
                        scrollToEditorLine(line);
                    } else {
                        setStatus("Runtime error", true);
                    }
                    showProblems(List.of(new CompileError.Problem(line == null ? 0 : line, msg)));
                });
            } finally {
                System.setOut(originalOut);
                System.out.flush();
            }
        });
        currentThread.start();
    }

    private void scrollToEditorLine(int line) {
        String text = codeEditor.getText();
        int targetLine = Math.max(1, line);
        int index = 0;
        int currentLine = 1;
        while (index < text.length() && currentLine < targetLine) {
            if (text.charAt(index) == '\n') {
                currentLine++;
            }
            index++;
        }
        codeEditor.setCaretPosition(Math.min(index, text.length()));
        codeEditor.requestFocusInWindow();
        updateCaretLabel();
    }

    private void haltRunningThread() {
        Thread t = currentThread;
        if (t != null && t.isAlive()) {
            t.interrupt();
            synchronized (inputLock) {
                inputLock.notifyAll();
            }
        }
    }

    private void stopExecution() {
        haltRunningThread();
        inputStart = 0;
        setBusy(false);
        // "[Stopped]" is printed by the program thread once it has really stopped,
        // after all of its output, so the console shows things in the right order.
        SwingUtilities.invokeLater(() -> consoleArea.setEditable(false));
        setStatus("Stopping…", false);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::new);
    }
}
