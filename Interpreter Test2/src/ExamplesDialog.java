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

        Color background = Theme.WINDOW;
        Color panel = Theme.PANEL;
        Color foreground = Theme.TEXT;
        Color muted = Theme.MUTED;
        Color accent = Theme.BLUE;
        Color border = Theme.BORDER;

        List<ExampleCatalog.Example> examples = ExampleCatalog.read(examplesDir);
        DefaultListModel<Object> model = new DefaultListModel<>();
        for (String group : ExampleCatalog.groups(examples)) {
            List<ExampleCatalog.Example> inGroup = examples.stream().filter(e -> e.group().equals(group)).toList();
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
                JLabel c = (JLabel) super.getListCellRendererComponent(l, value, index, selected && value instanceof ExampleCatalog.Example, false);
                if (value instanceof String group) {
                    c.setText(group.toUpperCase());
                    c.setFont(new Font("Segoe UI", Font.BOLD, 11));
                    c.setForeground(accent);
                    c.setBackground(panel);
                    c.setBorder(new EmptyBorder(index == 0 ? 6 : 14, 10, 4, 10));
                } else {
                    ExampleCatalog.Example e = (ExampleCatalog.Example) value;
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
                if (model.get(i) instanceof ExampleCatalog.Example) {
                    list.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    private ExampleCatalog.Example selected() {
        Object value = list.getSelectedValue();
        return value instanceof ExampleCatalog.Example e ? e : null;
    }

    private void showSelected() {
        ExampleCatalog.Example e = selected();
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
        ExampleCatalog.Example e = selected();
        if (e == null) {
            return;
        }
        onLoad.accept(e.file(), run);
        dispose();
    }
}
