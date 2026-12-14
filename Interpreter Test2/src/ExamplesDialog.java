import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

/**
 * A window listing the sample programs in {@code examples/}, grouped by kind,
 * with a description and a preview of the code. Load puts the program in the editor;
 * Load and Run also runs it.
 */
public class ExamplesDialog extends JDialog {

    /** One sample program. */
    private record Example(String file, String group, String title, String description, String code, boolean needsInput) {
        @Override
        public String toString() {
            return title;
        }
    }

    /** Descriptions for the course handout programs, which have no comment of their own. */
    private static final Map<String, String[]> HANDOUT = new LinkedHashMap<>();
    static {
        HANDOUT.put("lists.dsl", new String[]{"Lists and arithmetic",
                "Arithmetic, list slicing, append / remove / size / pop, changing an element, and a nested list (matrix)."});
        HANDOUT.put("loops.dsl", new String[]{"Loops",
                "for x in list, the counted for i = 1, 5, and a while loop that reads a list by index."});
        HANDOUT.put("accumulator.dsl", new String[]{"Accumulator class",
                "A class with init and methods, used in a while loop until it reaches its limit."});
        HANDOUT.put("grocery.dsl", new String[]{"Grocery list app",
                "An interactive menu with input(): add, show and remove items. Type your answers in the console."});
        HANDOUT.put("membership.dsl", new String[]{"The in operator",
                "Checking whether a value is in a list, inside if, while and print."});
        HANDOUT.put("strings.dsl", new String[]{"Escape sequences",
                "Text with \\n (new line), \\t (tab) and \\\" (a quote inside text)."});
    }

    private static final String[] GROUP_ORDER = {
            "Course handout", "Language features", "Algorithms", "Error handling", "Other"};

    private final BiConsumer<String, Boolean> onLoad;
    private final JList<Object> list;
    private final JTextArea preview = new JTextArea();
    private final JLabel titleLabel = new JLabel(" ");
    private final JTextArea descriptionArea = new JTextArea();
    private final JButton loadButton = new JButton("Load");
    private final JButton runButton = new JButton("Load and Run");

    /**
     * @param onLoad called with the file name and whether to run it after loading
     */
    public ExamplesDialog(JFrame owner, Path examplesDir, BiConsumer<String, Boolean> onLoad, Font monoFont) {
        super(owner, "Examples", false);
        this.onLoad = onLoad;

        Color background = new Color(1, 22, 39);
        Color panel = new Color(5, 29, 48);
        Color foreground = new Color(226, 232, 240);
        Color muted = new Color(148, 163, 184);
        Color accent = new Color(96, 165, 250);
        Color border = new Color(51, 65, 85);

        List<Example> examples = readExamples(examplesDir);
        DefaultListModel<Object> model = new DefaultListModel<>();
        for (String group : GROUP_ORDER) {
            List<Example> inGroup = examples.stream().filter(e -> e.group().equals(group)).toList();
            if (inGroup.isEmpty()) {
                continue;
            }
            model.addElement(group);
            inGroup.forEach(model::addElement);
        }

        list = new JList<>(model);
        list.setBackground(panel);
        list.setForeground(foreground);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object value, int index, boolean selected, boolean focus) {
                JLabel c = (JLabel) super.getListCellRendererComponent(l, value, index, selected && value instanceof Example, false);
                if (value instanceof String group) {
                    c.setText(group.toUpperCase());
                    c.setFont(new Font("Segoe UI", Font.BOLD, 11));
                    c.setForeground(accent);
                    c.setBackground(panel);
                    c.setBorder(new EmptyBorder(index == 0 ? 6 : 14, 10, 4, 10));
                } else {
                    Example e = (Example) value;
                    c.setText(e.title() + (e.needsInput() ? "   (input)" : ""));
                    c.setFont(new Font("Segoe UI", Font.PLAIN, 14));
                    c.setForeground(foreground);
                    c.setBackground(selected ? new Color(37, 99, 235) : panel);
                    c.setBorder(new EmptyBorder(5, 22, 5, 10));
                    c.setToolTipText(e.file());
                }
                return c;
            }
        });
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelected();
            }
        });
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && selected() != null) {
                    load(false);
                }
            }
        });
        list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "load");
        list.getActionMap().put("load", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (selected() != null) {
                    load(false);
                }
            }
        });

        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        titleLabel.setForeground(foreground);
        descriptionArea.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        descriptionArea.setForeground(muted);
        descriptionArea.setBackground(background);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setEditable(false);
        descriptionArea.setBorder(new EmptyBorder(4, 0, 8, 0));

        preview.setFont(monoFont);
        preview.setEditable(false);
        preview.setBackground(panel);
        preview.setForeground(foreground);
        preview.setCaretColor(panel);
        preview.setBorder(new EmptyBorder(10, 12, 10, 12));

        for (JButton b : new JButton[]{loadButton, runButton}) {
            b.setFocusPainted(false);
            b.setFont(new Font("Segoe UI", Font.BOLD, 13));
            b.setForeground(Color.WHITE);
            b.setBorder(new EmptyBorder(8, 18, 8, 18));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        }
        loadButton.setBackground(new Color(59, 130, 246));
        runButton.setBackground(new Color(34, 197, 94));
        loadButton.addActionListener(e -> load(false));
        runButton.addActionListener(e -> load(true));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(background);
        header.add(titleLabel, BorderLayout.NORTH);
        header.add(descriptionArea, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        buttons.setBackground(background);
        JLabel hint = new JLabel("Double-click or Enter to load.  (input) = asks for keyboard input");
        hint.setForeground(muted);
        hint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        buttons.add(hint);
        buttons.add(loadButton);
        buttons.add(runButton);

        JScrollPane previewScroll = new JScrollPane(preview);
        previewScroll.setBorder(BorderFactory.createLineBorder(border));

        JPanel right = new JPanel(new BorderLayout(0, 6));
        right.setBackground(background);
        right.setBorder(new EmptyBorder(10, 14, 6, 10));
        right.add(header, BorderLayout.NORTH);
        right.add(previewScroll, BorderLayout.CENTER);
        right.add(buttons, BorderLayout.SOUTH);

        JScrollPane listScroll = new JScrollPane(list);
        listScroll.setBorder(BorderFactory.createLineBorder(border));
        listScroll.setPreferredSize(new Dimension(270, 400));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, listScroll, right);
        split.setDividerLocation(270);
        split.setBorder(new EmptyBorder(10, 10, 10, 0));
        split.setBackground(background);

        getContentPane().setBackground(background);
        setContentPane(split);
        setSize(1000, 640);
        setLocationRelativeTo(owner);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        if (examples.isEmpty()) {
            titleLabel.setText("No examples found");
            descriptionArea.setText("Looked in: " + examplesDir + "\nStart the app from the \"Interpreter Test2\" folder (run-gui.bat does this).");
            loadButton.setEnabled(false);
            runButton.setEnabled(false);
        } else {
            for (int i = 0; i < model.size(); i++) {
                if (model.get(i) instanceof Example) {
                    list.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    private Example selected() {
        Object value = list.getSelectedValue();
        return value instanceof Example e ? e : null;
    }

    private void showSelected() {
        Example e = selected();
        boolean has = e != null;
        loadButton.setEnabled(has);
        runButton.setEnabled(has);
        if (!has) {
            return;
        }
        titleLabel.setText(e.title() + "   (" + e.file() + ")");
        descriptionArea.setText(e.description()
                + (e.needsInput() ? "\nThis program asks for input: type each answer in the console and press Enter." : ""));
        preview.setText(e.code());
        preview.setCaretPosition(0);
    }

    private void load(boolean run) {
        Example e = selected();
        if (e == null) {
            return;
        }
        onLoad.accept(e.file(), run);
        dispose();
    }

    // ------------------------------------------------------------------ reading the folder

    private static List<Example> readExamples(Path dir) {
        List<Example> result = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            return result;
        }
        try (Stream<Path> paths = Files.list(dir)) {
            for (Path p : paths.filter(p -> p.toString().endsWith(".dsl")).sorted().toList()) {
                try {
                    result.add(describe(p));
                } catch (IOException ignored) {
                    // an unreadable file is simply left out of the list
                }
            }
        } catch (IOException ignored) {
            // no list: the dialog says no examples were found
        }
        return result;
    }

    private static Example describe(Path p) throws IOException {
        String file = p.getFileName().toString();
        String code = Files.readString(p, StandardCharsets.UTF_8).replace("\r\n", "\n");
        boolean needsInput = code.contains("input(");
        String base = file.substring(0, file.length() - ".dsl".length());

        if (HANDOUT.containsKey(file)) {
            String[] info = HANDOUT.get(file);
            return new Example(file, "Course handout", info[0], info[1], code, needsInput);
        }
        String group;
        String name;
        if (base.startsWith("demo-")) {
            group = "Language features";
            name = base.substring(5);
        } else if (base.startsWith("algo-")) {
            group = "Algorithms";
            name = base.substring(5);
        } else if (base.startsWith("error-")) {
            group = "Error handling";
            name = base.substring(6) + " errors";
        } else {
            group = "Other";
            name = base.replace("manual_", "");
        }
        return new Example(file, group, titleCase(name), firstComment(code, file), code, needsInput);
    }

    /** The comment lines at the top of the file, without "name.dsl - ". */
    private static String firstComment(String code, String file) {
        StringBuilder sb = new StringBuilder();
        for (String line : code.split("\n")) {
            String t = line.trim();
            if (!t.startsWith("//")) {
                break;
            }
            t = t.substring(2).trim();
            if (t.startsWith(file)) {
                t = t.substring(file.length()).replaceFirst("^\\s*[-–—:]\\s*", "");
            }
            if (!t.isEmpty()) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(t);
            }
        }
        String text = sb.toString();
        if (text.isEmpty()) {
            return "A sample program.";
        }
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String titleCase(String name) {
        String[] words = name.replace('_', ' ').replace('-', ' ').split(" ");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }
}
