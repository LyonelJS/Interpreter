import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * The sidebar: every sample program in {@code examples/}, grouped. One click opens a program
 * in the editor. The program that is open stays highlighted.
 */
public class ExplorerPanel extends JPanel {
    private final DefaultListModel<Object> model = new DefaultListModel<>();
    private final JList<Object> list = new JList<>(model);
    private final Consumer<String> onOpen;
    private int hoverIndex = -1;
    private String openFile;

    public ExplorerPanel(Path examplesDir, Consumer<String> onOpen) {
        super(new BorderLayout());
        this.onOpen = onOpen;
        setBackground(Theme.SIDEBAR);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.SIDEBAR);
        header.setBorder(new EmptyBorder(14, 16, 8, 12));
        header.add(Theme.sectionLabel("Examples"), BorderLayout.WEST);
        JLabel hint = new JLabel("click to open");
        hint.setFont(Theme.ui(Font.PLAIN, 11f));
        hint.setForeground(Theme.FAINT);
        header.add(hint, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        List<ExampleCatalog.Example> examples = ExampleCatalog.read(examplesDir);
        for (String group : ExampleCatalog.groups(examples)) {
            List<ExampleCatalog.Example> inGroup = examples.stream().filter(e -> e.group().equals(group)).toList();
            if (!inGroup.isEmpty()) {
                model.addElement(group);
                inGroup.forEach(model::addElement);
            }
        }

        list.setBackground(Theme.SIDEBAR);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFixedCellHeight(-1);
        list.setCellRenderer(new Renderer());
        list.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int i = list.locationToIndex(e.getPoint());
                if (i >= 0 && !list.getCellBounds(i, i).contains(e.getPoint())) i = -1;
                if (i != hoverIndex) {
                    hoverIndex = i;
                    list.setCursor(i >= 0 && model.get(i) instanceof ExampleCatalog.Example
                            ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
                    list.repaint();
                }
            }
        });
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                hoverIndex = -1;
                list.repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                int i = list.locationToIndex(e.getPoint());
                if (i >= 0 && list.getCellBounds(i, i).contains(e.getPoint())
                        && model.get(i) instanceof ExampleCatalog.Example ex) {
                    onOpen.accept(ex.file());
                }
            }
        });
        if (examples.isEmpty()) {
            model.addElement("No examples folder found");
        }

        JScrollPane scroll = new JScrollPane(list);
        Theme.style(scroll, Theme.SIDEBAR);
        add(scroll, BorderLayout.CENTER);
    }

    /** Highlights the program that is open in the editor (null for none). */
    public void setOpenFile(String fileName) {
        openFile = fileName;
        list.repaint();
    }

    private final class Renderer extends JLabel implements ListCellRenderer<Object> {
        private boolean isOpen;
        private boolean isHover;
        private boolean isItem;

        Renderer() {
            setOpaque(false);
        }

        @Override
        public Component getListCellRendererComponent(JList<?> l, Object value, int index, boolean selected, boolean focus) {
            isItem = value instanceof ExampleCatalog.Example;
            if (isItem) {
                ExampleCatalog.Example e = (ExampleCatalog.Example) value;
                isOpen = e.file().equals(openFile);
                isHover = index == hoverIndex;
                setText(e.title());
                setFont(Theme.ui(isOpen ? Font.BOLD : Font.PLAIN, 13f));
                setForeground(isOpen ? Theme.TEXT : new Color(0xC9D1D9));
                setIcon(Theme.icon(Theme.Glyph.FILE, 14, isOpen ? Theme.BLUE : Theme.FAINT));
                setIconTextGap(9);
                setBorder(new EmptyBorder(5, 22, 5, 10));
                setToolTipText(e.file() + (e.needsInput() ? "  (asks for input)" : ""));
            } else {
                isOpen = false;
                isHover = false;
                setText(value.toString().toUpperCase());
                setFont(Theme.ui(Font.BOLD, 10.5f));
                setForeground(Theme.MUTED);
                setIcon(null);
                setBorder(new EmptyBorder(index == 0 ? 4 : 14, 16, 5, 10));
                setToolTipText(null);
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            if (isItem && (isOpen || isHover)) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(isOpen ? new Color(0x1F2A3A) : Theme.HOVER);
                g.fillRoundRect(8, 1, getWidth() - 16, getHeight() - 2, 8, 8);
                if (isOpen) {
                    g.setColor(Theme.BLUE);
                    g.fillRoundRect(8, 5, 3, getHeight() - 10, 3, 3);
                }
                g.dispose();
            }
            super.paintComponent(g0);
        }
    }
}
