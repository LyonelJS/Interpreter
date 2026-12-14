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
    private final JTextPane codeEditor;
    public static JTextArea consoleArea;
    private final JButton runButton, clearButton, stopButton, openButton, saveButton;
    private final JButton lexButton, parseButton, copyConsoleButton, clearConsoleButton;
    private final JButton treeButton, bytecodeButton, grammarButton, examplesButton;
    private final JComboBox<String> engineCombo;
    private final JComboBox<String> examplesCombo;
    private final JLabel statusLabel;
    private final JLabel fileLabel;
    private final JLabel caretLabel;
    private File currentFile;

    public static final Object inputLock = new Object();
    public static int inputStart = 0;

    private Thread currentThread = null;

    public static boolean headless = false;

    public Main() {
        setTitle("Compilation Techniques — DSL Interpreter");
        setSize(1200, 800);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        Color backgroundDark = new Color(1, 22, 39);
        Color panelDark = new Color(5, 29, 48);
        Color foregroundLight = new Color(226, 232, 240);
        Color borderColor = new Color(51, 65, 85);
        Color highlightColor = new Color(96, 165, 250);
        Color lineNumberColor = new Color(75, 85, 99);

        Color runButtonColor = new Color(34, 197, 94);
        Color runButtonHover = new Color(22, 163, 74);
        Color clearButtonColor = new Color(234, 179, 8);
        Color clearButtonHover = new Color(202, 138, 4);
        Color stopButtonColor = new Color(239, 68, 68);
        Color stopButtonHover = new Color(220, 38, 38);

        JPanel contentPane = new JPanel(new BorderLayout());
        contentPane.setBackground(backgroundDark);
        contentPane.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        setContentPane(contentPane);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 10));
        buttonPanel.setBackground(backgroundDark);

        runButton = new JButton("Run");
        clearButton = new JButton("Clear");
        stopButton = new JButton("Stop");
        openButton = new JButton("Open");
        saveButton = new JButton("Save");
        lexButton = new JButton("Lex");
        parseButton = new JButton("Parse");
        copyConsoleButton = new JButton("Copy output");
        clearConsoleButton = new JButton("Clear output");

        Color fileButtonColor = new Color(59, 130, 246);
        Color fileButtonHover = new Color(37, 99, 235);
        Color toolButtonColor = new Color(100, 116, 139);
        Color toolButtonHover = new Color(71, 85, 105);

        styleButton(runButton, runButtonColor, runButtonHover);
        styleButton(clearButton, clearButtonColor, clearButtonHover);
        styleButton(stopButton, stopButtonColor, stopButtonHover);
        styleButton(openButton, fileButtonColor, fileButtonHover);
        styleButton(saveButton, fileButtonColor, fileButtonHover);
        styleButton(lexButton, toolButtonColor, toolButtonHover);
        styleButton(parseButton, toolButtonColor, toolButtonHover);
        styleButton(copyConsoleButton, toolButtonColor, toolButtonHover);
        styleButton(clearConsoleButton, toolButtonColor, toolButtonHover);

        examplesCombo = new JComboBox<>();
        examplesCombo.addItem("— Load example —");
        for (String name : listExamplePrograms()) {
            examplesCombo.addItem(name);
        }
        examplesCombo.setBackground(panelDark);
        examplesCombo.setForeground(foregroundLight);
        examplesCombo.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        buttonPanel.add(runButton);
        buttonPanel.add(stopButton);
        buttonPanel.add(clearButton);
        buttonPanel.add(openButton);
        buttonPanel.add(saveButton);
        buttonPanel.add(lexButton);
        buttonPanel.add(parseButton);
        buttonPanel.add(copyConsoleButton);
        buttonPanel.add(clearConsoleButton);
        buttonPanel.add(examplesCombo);
        clearButton.setText("Clear code");
        styleButton(clearButton, clearButtonColor, clearButtonHover);

        // Second row: compiler tools and the choice of execution engine.
        JPanel toolsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 4));
        toolsPanel.setBackground(backgroundDark);
        JLabel engineLabel = new JLabel("Run with:");
        engineLabel.setForeground(foregroundLight);
        engineLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        engineCombo = new JComboBox<>(new String[]{"Tree-walking interpreter", "Bytecode VM"});
        engineCombo.setBackground(panelDark);
        engineCombo.setForeground(foregroundLight);
        engineCombo.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        engineCombo.setToolTipText("Choose how the program is executed: walk the syntax tree, or compile to bytecode and run it on the virtual machine");
        Color compilerButtonColor = new Color(124, 58, 237);
        Color compilerButtonHover = new Color(109, 40, 217);
        examplesButton = new JButton("Examples…");
        styleButton(examplesButton, fileButtonColor, fileButtonHover);
        examplesButton.setToolTipText("Browse the sample programs: course handout, language features, algorithms, errors (Ctrl+E)");
        treeButton = new JButton("Syntax tree");
        bytecodeButton = new JButton("Bytecode");
        grammarButton = new JButton("Grammar (LL(1))");
        styleButton(treeButton, compilerButtonColor, compilerButtonHover);
        styleButton(bytecodeButton, compilerButtonColor, compilerButtonHover);
        styleButton(grammarButton, compilerButtonColor, compilerButtonHover);
        treeButton.setToolTipText("Draw the abstract syntax tree of the program (Ctrl+Shift+T)");
        bytecodeButton.setToolTipText("Compile the program and show its bytecode (Ctrl+Shift+B)");
        grammarButton.setToolTipText("FIRST / FOLLOW sets and the LL(1) parse table of grammar/DSL.ebnf");
        toolsPanel.add(examplesButton);
        toolsPanel.add(engineLabel);
        toolsPanel.add(engineCombo);
        toolsPanel.add(treeButton);
        toolsPanel.add(bytecodeButton);
        toolsPanel.add(grammarButton);

        JPanel inputPanel = new JPanel(new BorderLayout());
        inputPanel.setBackground(panelDark);
        inputPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderColor, 1),
            BorderFactory.createEmptyBorder(5, 5, 5, 5)
        ));

        JLabel inputLabel = new JLabel("Code Editor");
        inputLabel.setForeground(highlightColor);
        inputLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        inputLabel.setBorder(BorderFactory.createEmptyBorder(0, 5, 5, 0));
        inputPanel.add(inputLabel, BorderLayout.NORTH);

        Font editorFont = resolveMonospaceFont(14);
        codeEditor = new JTextPane();
        codeEditor.setContentType("text/plain");
        codeEditor.setFont(editorFont);
        codeEditor.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        codeEditor.setBackground(panelDark);
        codeEditor.setForeground(foregroundLight);
        codeEditor.setCaretColor(highlightColor);
        codeEditor.setSelectionColor(new Color(53, 72, 94));
        codeEditor.setSelectedTextColor(foregroundLight);

        SyntaxHighlighter.attach(codeEditor, new SyntaxHighlighter.Palette(
                foregroundLight,
                new Color(147, 197, 253),
                new Color(52, 211, 153),
                new Color(100, 116, 139),
                new Color(251, 191, 36)
        ));

        GrammarModel grammarModel = GrammarModel.getDefault();
        Autocomplete autocomplete = Autocomplete.attach(codeEditor, new Autocomplete.Theme(
                new Color(8, 36, 59),
                borderColor,
                new Color(37, 99, 235),
                foregroundLight,
                new Color(147, 197, 253),
                new Color(148, 163, 184)
        ), grammarModel);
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

        JTextArea inputLineNumbers = new JTextArea("1");
        inputLineNumbers.setBackground(panelDark);
        inputLineNumbers.setForeground(lineNumberColor);
        inputLineNumbers.setFont(editorFont); // same font as the editor, so each number lines up with its line
        inputLineNumbers.setEditable(false);
        // Rewriting the numbers must not scroll the gutter by itself: it follows the editor's scrolling only.
        ((javax.swing.text.DefaultCaret) inputLineNumbers.getCaret()).setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);
        inputLineNumbers.setBorder(BorderFactory.createEmptyBorder(15, 5, 15, 5));

        codeEditor.getDocument().addDocumentListener(new DocumentListener() {
            public void changedUpdate(DocumentEvent e) {
                updateLineNumbers();
            }

            public void insertUpdate(DocumentEvent e) {
                updateLineNumbers();
            }

            public void removeUpdate(DocumentEvent e) {
                updateLineNumbers();
            }

            private void updateLineNumbers() {
                String text = codeEditor.getText();
                int lines = Math.max(1, text.split("\n", -1).length);
                StringBuilder numbers = new StringBuilder();
                for (int i = 1; i <= lines; i++) {
                    numbers.append(i).append("\n");
                }
                inputLineNumbers.setText(numbers.toString());
            }
        });

        JScrollPane inputScroll = new JScrollPane(codeEditor);
        inputScroll.setBorder(null);
        inputScroll.getViewport().setBackground(panelDark);
        inputScroll.setRowHeaderView(inputLineNumbers);
        styleScrollPane(inputScroll, panelDark, highlightColor);
        inputPanel.add(inputScroll, BorderLayout.CENTER);

        JPanel consolePanel = new JPanel(new BorderLayout());
        consolePanel.setBackground(panelDark);
        consolePanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borderColor, 1),
            BorderFactory.createEmptyBorder(5, 5, 5, 5)
        ));

        JLabel consoleLabel = new JLabel("Console Output");
        consoleLabel.setForeground(highlightColor);
        consoleLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        consoleLabel.setBorder(BorderFactory.createEmptyBorder(0, 5, 5, 0));
        consolePanel.add(consoleLabel, BorderLayout.NORTH);

        consoleArea = new JTextArea(15, 50);
        consoleArea.setFont(resolveMonospaceFont(14));
        consoleArea.setMargin(new Insets(15, 15, 15, 15));
        consoleArea.setLineWrap(true);
        consoleArea.setWrapStyleWord(true);
        consoleArea.setBackground(panelDark);
        consoleArea.setForeground(foregroundLight);
        consoleArea.setCaretColor(highlightColor);
        consoleArea.setSelectionColor(new Color(53, 72, 94));
        consoleArea.setSelectedTextColor(foregroundLight);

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

        JTextArea consoleLineNumbers = new JTextArea("1");
        consoleLineNumbers.setBackground(panelDark);
        consoleLineNumbers.setForeground(lineNumberColor);
        consoleLineNumbers.setFont(consoleArea.getFont());
        consoleLineNumbers.setEditable(false);
        ((javax.swing.text.DefaultCaret) consoleLineNumbers.getCaret()).setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);
        consoleLineNumbers.setBorder(BorderFactory.createEmptyBorder(15, 5, 15, 5));

        consoleArea.getDocument().addDocumentListener(new DocumentListener() {
            public void changedUpdate(DocumentEvent e) { updateLineNumbers(); }
            public void insertUpdate(DocumentEvent e) { updateLineNumbers(); }
            public void removeUpdate(DocumentEvent e) { updateLineNumbers(); }

            private void updateLineNumbers() {
                String text = consoleArea.getText();
                int lines = text.split("\n").length;
                StringBuilder numbers = new StringBuilder();
                for (int i = 1; i <= lines; i++) {
                    numbers.append(i).append("\n");
                }
                consoleLineNumbers.setText(numbers.toString());
            }
        });

        JScrollPane consoleScroll = new JScrollPane(consoleArea);
        consoleScroll.setBorder(null);
        consoleScroll.getViewport().setBackground(panelDark);
        consoleScroll.setRowHeaderView(consoleLineNumbers);
        styleScrollPane(consoleScroll, panelDark, highlightColor);
        consolePanel.add(consoleScroll, BorderLayout.CENTER);

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, inputPanel, consolePanel);
        splitPane.setContinuousLayout(true);
        splitPane.setDividerLocation(400);
        splitPane.setDividerSize(6);
        splitPane.setUI(new BasicSplitPaneUI() {
            @Override
            public BasicSplitPaneDivider createDefaultDivider() {
                return new BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(Graphics g) {
                        g.setColor(borderColor);
                        g.fillRect(0, 0, getWidth(), getHeight());
                        g.setColor(highlightColor);
                        if (getOrientation() == JSplitPane.VERTICAL_SPLIT) {
                            g.fillRect(0, getHeight()/2 - 1, getWidth(), 2);
                        } else {
                            g.fillRect(getWidth()/2 - 1, 0, 2, getHeight());
                        }
                    }
                };
            }
        });

        fileLabel = new JLabel("Untitled");
        fileLabel.setForeground(lineNumberColor);
        fileLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        fileLabel.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));

        caretLabel = new JLabel("Ln 1, Col 1");
        caretLabel.setForeground(lineNumberColor);
        caretLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        caretLabel.setBorder(BorderFactory.createEmptyBorder(0, 18, 0, 0));

        statusLabel = new JLabel("Ready");
        statusLabel.setForeground(foregroundLight);
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));

        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBackground(backgroundDark);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, borderColor),
                BorderFactory.createEmptyBorder(6, 0, 0, 0)
        ));
        statusBar.add(fileLabel, BorderLayout.WEST);
        statusBar.add(caretLabel, BorderLayout.CENTER);
        statusBar.add(statusLabel, BorderLayout.EAST);

        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));
        topPanel.setBackground(backgroundDark);
        buttonPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        toolsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        topPanel.add(buttonPanel);
        topPanel.add(toolsPanel);
        contentPane.add(topPanel, BorderLayout.NORTH);
        contentPane.add(splitPane, BorderLayout.CENTER);
        contentPane.add(statusBar, BorderLayout.SOUTH);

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
        codeEditor.getInputMap().put(KeyStroke.getKeyStroke("control E"), "examples");
        codeEditor.getActionMap().put("examples", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showExamplesDialog();
            }
        });
        bytecodeButton.addActionListener((ActionEvent e) -> showBytecode());
        grammarButton.addActionListener((ActionEvent e) -> showGrammarWindow());
        codeEditor.getInputMap().put(KeyStroke.getKeyStroke("control shift T"), "tree");
        codeEditor.getActionMap().put("tree", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showSyntaxTreeWindow();
            }
        });
        codeEditor.getInputMap().put(KeyStroke.getKeyStroke("control shift B"), "bytecode");
        codeEditor.getActionMap().put("bytecode", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showBytecode();
            }
        });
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

        codeEditor.getInputMap().put(KeyStroke.getKeyStroke("control ENTER"), "run");
        codeEditor.getActionMap().put("run", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                runCode();
            }
        });
        codeEditor.getInputMap().put(KeyStroke.getKeyStroke("control S"), "save");
        codeEditor.getActionMap().put("save", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                saveToDisk(false);
            }
        });
        codeEditor.getInputMap().put(KeyStroke.getKeyStroke("control shift L"), "lex");
        codeEditor.getActionMap().put("lex", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showLexerTokens();
            }
        });
        codeEditor.getInputMap().put(KeyStroke.getKeyStroke("control shift P"), "parse");
        codeEditor.getActionMap().put("parse", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showParseTree();
            }
        });

        codeEditor.setText(defaultStarterProgram());
        updateCaretLabel();
        setStatus("Loaded starter program — Run or pick an example", false);

        setVisible(true);
    }

    private void styleButton(JButton button, Color buttonColor, Color hoverColor) {
        button.setBackground(buttonColor);
        button.setForeground(Color.WHITE);
        button.setFont(new Font("Segoe UI", Font.BOLD, 13));
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        int textWidth = button.getFontMetrics(button.getFont()).stringWidth(button.getText());
        button.setPreferredSize(new Dimension(Math.max(90, textWidth + 34), 32));

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.setBackground(hoverColor);
                button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(255, 255, 255, 50), 1),
                    BorderFactory.createEmptyBorder(7, 15, 7, 15)
                ));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                button.setBackground(buttonColor);
                button.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
            }

            @Override
            public void mousePressed(MouseEvent e) {
                button.setBackground(hoverColor.darker());
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                button.setBackground(hoverColor);
            }
        });
    }

    private void styleScrollPane(JScrollPane scrollPane, Color backgroundColor, Color highlightColor) {
        scrollPane.setBackground(backgroundColor);
        scrollPane.getVerticalScrollBar().setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                this.thumbColor = highlightColor;
                this.trackColor = backgroundColor;
                this.thumbDarkShadowColor = highlightColor;
                this.thumbLightShadowColor = highlightColor;
                this.thumbHighlightColor = highlightColor;
            }
        });
        scrollPane.getHorizontalScrollBar().setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                this.thumbColor = highlightColor;
                this.trackColor = backgroundColor;
                this.thumbDarkShadowColor = highlightColor;
                this.thumbLightShadowColor = highlightColor;
                this.thumbHighlightColor = highlightColor;
            }
        });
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
        }
    }

    private void showParseTree() {
        String code = codeEditor.getText();
        if (code.isEmpty()) {
            setStatus("Nothing to parse", true);
            return;
        }
        try {
            ASTNode ast = Parser.parseSource(code);
            String tree = AstPrinter.print(ast);
            consoleArea.setText("--- AST (grammar rule program → Block) ---\n" + tree);
            consoleArea.setEditable(false);
            setStatus("Parse finished — see console", false);
        } catch (CompileError ex) {
            showCompileErrors(ex);
        } catch (Exception ex) {
            consoleArea.setText("Parse error: " + ErrorMessages.friendly(ex) + "\n");
            setStatus("Parse failed", true);
            Integer line = ErrorMessages.parseLineNumber(ErrorMessages.friendly(ex));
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
        statusLabel.setForeground(isError ? new Color(248, 113, 113) : new Color(226, 232, 240));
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

    private void showGrammarWindow() {
        Path file = GrammarAnalyzer.locateGrammar();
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
            String code = Files.readString(path, StandardCharsets.UTF_8);
            codeEditor.setText(code);
            codeEditor.setCaretPosition(0);
            updateCaretLabel();
            currentFile = null;
            fileLabel.setText("Example: " + fileName);
            setStatus("Loaded " + fileName, false);
        } catch (IOException ex) {
            setStatus("Could not load example: " + ex.getMessage(), true);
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
            codeEditor.setText(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            codeEditor.setCaretPosition(0);
            updateCaretLabel();
            currentFile = file;
            fileLabel.setText(file.getName());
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
                int count = ex.problems().size();
                int first = ex.firstLine();
                SwingUtilities.invokeLater(() -> {
                    consoleArea.setText(ex.getMessage() + "\n");
                    consoleArea.setEditable(false);
                    setBusy(false);
                    setStatus(count == 1 ? "Error at line " + first
                            : count + " errors — first at line " + first, true);
                    scrollToEditorLine(first);
                });
            } catch (StackOverflowError ex) {
                SwingUtilities.invokeLater(() -> {
                    consoleArea.append("\nError: too many nested calls (infinite recursion?)\n");
                    consoleArea.setEditable(false);
                    setBusy(false);
                    setStatus("Runtime error: recursion too deep", true);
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
