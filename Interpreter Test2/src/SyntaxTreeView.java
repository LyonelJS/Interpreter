import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * A window that draws the abstract syntax tree as a picture: one box per node,
 * lines from each node to its children. Ctrl + mouse wheel zooms; the tree can be saved as PNG.
 */
public class SyntaxTreeView extends JFrame {

    /** Kinds of node, drawn in different colours. */
    private enum Category { STATEMENT, CONTROL, DEFINITION, OPERATOR, VALUE, NAME, CALL, GROUP }

    /** A box in the picture. */
    private static final class TreeItem {
        final String label;
        final String detail;
        final Category category;
        final List<TreeItem> children = new ArrayList<>();
        int boxWidth;
        int subtreeWidth;
        int x;
        int y;

        TreeItem(String label, String detail, Category category) {
            this.label = label;
            this.detail = detail;
            this.category = category;
        }

        TreeItem add(TreeItem child) {
            if (child != null) {
                children.add(child);
            }
            return this;
        }
    }

    private static final int BOX_HEIGHT = 34;
    private static final int LEVEL_GAP = 70;
    private static final int SIBLING_GAP = 14;
    private static final int MARGIN = 30;

    private final TreeItem root;
    private final TreePanel panel = new TreePanel();
    private double zoom = 1.0;
    private int nodeCount;

    public SyntaxTreeView(ASTNode program, String title) {
        super("Syntax tree — " + title);
        root = build(program, true);
        Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
        FontMetrics fm = getFontMetrics(font);
        measure(root, fm);
        layout(root, MARGIN, MARGIN);

        JScrollPane scroll = new JScrollPane(panel);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.getHorizontalScrollBar().setUnitIncrement(24);
        scroll.addMouseWheelListener((MouseWheelEvent e) -> {
            if (e.isControlDown()) {
                setZoom(zoom * (e.getWheelRotation() < 0 ? 1.15 : 1 / 1.15));
                e.consume();
            }
        });

        JButton zoomIn = new JButton("Zoom in");
        JButton zoomOut = new JButton("Zoom out");
        JButton fit = new JButton("100%");
        JButton save = new JButton("Save as PNG…");
        zoomIn.addActionListener(e -> setZoom(zoom * 1.25));
        zoomOut.addActionListener(e -> setZoom(zoom / 1.25));
        fit.addActionListener(e -> setZoom(1.0));
        save.addActionListener(e -> saveImage());

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        bar.add(zoomIn);
        bar.add(zoomOut);
        bar.add(fit);
        bar.add(save);
        JLabel info = new JLabel("   " + nodeCount + " nodes.  Ctrl + mouse wheel to zoom.");
        bar.add(info);
        bar.add(legend());

        setLayout(new BorderLayout());
        add(bar, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        setSize(1100, 720);
        setLocationByPlatform(true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    private JComponent legend() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        Object[][] items = {
                {"statement", Category.STATEMENT}, {"control flow", Category.CONTROL},
                {"definition", Category.DEFINITION}, {"operator", Category.OPERATOR},
                {"call", Category.CALL}, {"name", Category.NAME}, {"value", Category.VALUE}};
        for (Object[] item : items) {
            JLabel l = new JLabel((String) item[0]);
            l.setOpaque(true);
            l.setBackground(fill((Category) item[1]));
            l.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(stroke((Category) item[1])),
                    BorderFactory.createEmptyBorder(1, 5, 1, 5)));
            p.add(l);
        }
        return p;
    }

    private void setZoom(double z) {
        zoom = Math.max(0.2, Math.min(3.0, z));
        panel.revalidate();
        panel.repaint();
    }

    // ------------------------------------------------------------------ AST to picture tree

    private TreeItem item(String label, Category c, ASTNode node) {
        nodeCount++;
        return new TreeItem(label, node != null && node.line > 0 ? "line " + node.line : null, c);
    }

    private TreeItem group(String label, List<ASTNode> nodes) {
        TreeItem g = item(label, Category.GROUP, null);
        for (ASTNode n : nodes) {
            g.add(build(n, false));
        }
        return g;
    }

    private TreeItem build(ASTNode node, boolean isRoot) {
        if (node == null) {
            return null;
        }
        switch (node.kind()) {
            case BLOCK: {
                BlockNode b = (BlockNode) node;
                return group(isRoot ? "Program" : "Block", b.statements);
            }
            case NUMBER: return item(((NumberNode) node).token.value, Category.VALUE, node);
            case STRING: {
                String s = ((StringNode) node).token.value.replace("\n", "\\n");
                return item("\"" + (s.length() > 24 ? s.substring(0, 24) + "…" : s) + "\"", Category.VALUE, node);
            }
            case BOOLEAN: return item(((BooleanNode) node).token.value, Category.VALUE, node);
            case IDENTIFIER: return item(((IdentifierNode) node).identifier.value, Category.NAME, node);
            case BINARY_OP: {
                BinaryOpNode b = (BinaryOpNode) node;
                return item(b.op.value, Category.OPERATOR, node).add(build(b.left, false)).add(build(b.right, false));
            }
            case UNARY_OP: {
                UnaryOpNode u = (UnaryOpNode) node;
                return item(u.op.value, Category.OPERATOR, node).add(build(u.operand, false));
            }
            case ASSIGNMENT: {
                AssignmentNode a = (AssignmentNode) node;
                return item(a.identifier.value + " =", Category.STATEMENT, node).add(build(a.value, false));
            }
            case INDEX_ASSIGNMENT: {
                IndexAssignmentNode a = (IndexAssignmentNode) node;
                IndexNode t = (IndexNode) a.getTarget();
                return item("[ ] =", Category.STATEMENT, node)
                        .add(build(t.getBase(), false)).add(build(t.getIndex(), false)).add(build(a.getValue(), false));
            }
            case FIELD_ASSIGNMENT: {
                FieldAssignmentNode a = (FieldAssignmentNode) node;
                return item("." + a.fieldName.value + " =", Category.STATEMENT, node)
                        .add(build(a.target, false)).add(build(a.value, false));
            }
            case PRINT: return item("print", Category.STATEMENT, node).add(build(((PrintNode) node).expression, false));
            case RETURN: return item("return", Category.STATEMENT, node).add(build(((ReturnNode) node).expression, false));
            case IF: {
                IfNode n = (IfNode) node;
                TreeItem t = item("if", Category.CONTROL, node).add(build(n.condition, false));
                t.add(relabel(build(n.thenBranch, false), "then"));
                if (n.elseBranch != null) {
                    t.add(n.elseBranch instanceof BlockNode
                            ? relabel(build(n.elseBranch, false), "else")
                            : build(n.elseBranch, false));
                }
                return t;
            }
            case WHILE: {
                WhileNode n = (WhileNode) node;
                return item("while", Category.CONTROL, node).add(build(n.condition, false))
                        .add(relabel(build(n.body, false), "do"));
            }
            case FOR: {
                ForNode n = (ForNode) node;
                return item("for " + n.loopVar.value + " = a, b", Category.CONTROL, node)
                        .add(build(n.start, false)).add(build(n.end, false)).add(relabel(build(n.body, false), "do"));
            }
            case FOR_EACH: {
                ForEachNode n = (ForEachNode) node;
                return item("for " + n.getLoopVar().value + " in", Category.CONTROL, node)
                        .add(build(n.getListExpr(), false)).add(relabel(build(n.getBody(), false), "do"));
            }
            case FUNCTION_DEF: {
                FunctionDefinitionNode f = (FunctionDefinitionNode) node;
                List<String> params = new ArrayList<>();
                for (Token p : f.parameters) params.add(p.value);
                TreeItem t = item("def " + f.name.value + "(" + String.join(", ", params) + ")", Category.DEFINITION, node);
                for (ASTNode s : ((BlockNode) f.body).statements) t.add(build(s, false));
                return t;
            }
            case CLASS_DEF: {
                ClassDefinitionNode c = (ClassDefinitionNode) node;
                TreeItem t = item("class " + c.name.value, Category.DEFINITION, node);
                for (ASTNode m : c.members) t.add(build(m, false));
                return t;
            }
            case FUNCTION_CALL: {
                FunctionCallNode c = (FunctionCallNode) node;
                TreeItem t = item(c.name.value + "( )", Category.CALL, node);
                for (ASTNode a : c.arguments) t.add(build(a, false));
                return t;
            }
            case METHOD_CALL: {
                MethodCallNode m = (MethodCallNode) node;
                TreeItem t = item("." + m.methodName.value + "( )", Category.CALL, node).add(build(m.target, false));
                for (ASTNode a : m.arguments) t.add(build(a, false));
                return t;
            }
            case OBJECT_CREATION: {
                ObjectCreationNode o = (ObjectCreationNode) node;
                TreeItem t = item("new " + o.className.value, Category.CALL, node);
                for (ASTNode a : o.arguments) t.add(build(a, false));
                return t;
            }
            case LIST: return group("[ list ]", ((ListNode) node).getElements());
            case INDEX: {
                IndexNode i = (IndexNode) node;
                return item("[ index ]", Category.OPERATOR, node).add(build(i.getBase(), false)).add(build(i.getIndex(), false));
            }
            case SLICE: {
                SliceNode s = (SliceNode) node;
                TreeItem t = item("[ slice ]", Category.OPERATOR, node).add(build(s.getTarget(), false));
                t.add(s.getStart() == null ? item("—", Category.GROUP, null) : build(s.getStart(), false));
                t.add(s.getEnd() == null ? item("—", Category.GROUP, null) : build(s.getEnd(), false));
                if (s.getStep() != null) t.add(build(s.getStep(), false));
                return t;
            }
            case FIELD_ACCESS: {
                FieldAccessNode f = (FieldAccessNode) node;
                return item("." + f.fieldName.value, Category.NAME, node).add(build(f.target, false));
            }
            default:
                return item(node.kind().name(), Category.GROUP, node);
        }
    }

    private static TreeItem relabel(TreeItem block, String label) {
        if (block == null) return null;
        TreeItem t = new TreeItem(label, null, Category.GROUP);
        t.children.addAll(block.children);
        return t;
    }

    // ------------------------------------------------------------------ layout

    private static void measure(TreeItem t, FontMetrics fm) {
        int text = Math.max(fm.stringWidth(t.label), t.detail == null ? 0 : (int) (fm.stringWidth(t.detail) * 0.8));
        t.boxWidth = Math.max(40, text + 20);
        int childrenWidth = 0;
        for (TreeItem c : t.children) {
            measure(c, fm);
            childrenWidth += c.subtreeWidth;
        }
        if (!t.children.isEmpty()) {
            childrenWidth += SIBLING_GAP * (t.children.size() - 1);
        }
        t.subtreeWidth = Math.max(t.boxWidth, childrenWidth);
    }

    /** Places each subtree in its own column range; a parent is centred over its children. */
    private static void layout(TreeItem t, int left, int top) {
        t.y = top;
        int childrenWidth = 0;
        for (TreeItem c : t.children) childrenWidth += c.subtreeWidth;
        if (!t.children.isEmpty()) childrenWidth += SIBLING_GAP * (t.children.size() - 1);
        int x = left + (t.subtreeWidth - childrenWidth) / 2;
        for (TreeItem c : t.children) {
            layout(c, x, top + LEVEL_GAP);
            x += c.subtreeWidth + SIBLING_GAP;
        }
        if (t.children.isEmpty()) {
            t.x = left + t.subtreeWidth / 2;
        } else {
            TreeItem first = t.children.get(0);
            TreeItem last = t.children.get(t.children.size() - 1);
            t.x = (first.x + last.x) / 2;
        }
    }

    private static int depth(TreeItem t) {
        int d = 0;
        for (TreeItem c : t.children) d = Math.max(d, depth(c));
        return d + 1;
    }

    private Dimension treeSize() {
        return new Dimension(root.subtreeWidth + 2 * MARGIN, depth(root) * LEVEL_GAP + 2 * MARGIN);
    }

    // ------------------------------------------------------------------ painting

    private static Color fill(Category c) {
        return switch (c) {
            case STATEMENT -> new Color(219, 234, 254);
            case CONTROL -> new Color(254, 226, 226);
            case DEFINITION -> new Color(237, 233, 254);
            case OPERATOR -> new Color(255, 237, 213);
            case VALUE -> new Color(220, 252, 231);
            case NAME -> new Color(254, 249, 195);
            case CALL -> new Color(207, 250, 254);
            case GROUP -> new Color(243, 244, 246);
        };
    }

    private static Color stroke(Category c) {
        return switch (c) {
            case STATEMENT -> new Color(37, 99, 235);
            case CONTROL -> new Color(220, 38, 38);
            case DEFINITION -> new Color(124, 58, 237);
            case OPERATOR -> new Color(234, 88, 12);
            case VALUE -> new Color(22, 163, 74);
            case NAME -> new Color(161, 98, 7);
            case CALL -> new Color(8, 145, 178);
            case GROUP -> new Color(107, 114, 128);
        };
    }

    private void paintTree(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
        Font small = font.deriveFont(10.5f);
        paintEdges(g, root);
        paintBoxes(g, root, font, small);
    }

    private void paintEdges(Graphics2D g, TreeItem t) {
        g.setColor(new Color(156, 163, 175));
        g.setStroke(new BasicStroke(1.4f));
        for (TreeItem c : t.children) {
            g.drawLine(t.x, t.y + BOX_HEIGHT, c.x, c.y);
            paintEdges(g, c);
        }
    }

    private void paintBoxes(Graphics2D g, TreeItem t, Font font, Font small) {
        int x = t.x - t.boxWidth / 2;
        g.setColor(fill(t.category));
        g.fillRoundRect(x, t.y, t.boxWidth, BOX_HEIGHT, 10, 10);
        g.setColor(stroke(t.category));
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(x, t.y, t.boxWidth, BOX_HEIGHT, 10, 10);
        g.setColor(new Color(17, 24, 39));
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int textY = t.detail == null ? t.y + (BOX_HEIGHT + fm.getAscent() - fm.getDescent()) / 2 : t.y + 17;
        g.drawString(t.label, t.x - fm.stringWidth(t.label) / 2, textY);
        if (t.detail != null) {
            g.setFont(small);
            g.setColor(new Color(107, 114, 128));
            FontMetrics sm = g.getFontMetrics();
            g.drawString(t.detail, t.x - sm.stringWidth(t.detail) / 2, t.y + 30);
        }
        for (TreeItem c : t.children) paintBoxes(g, c, font, small);
    }

    private final class TreePanel extends JPanel {
        TreePanel() {
            setBackground(Color.WHITE);
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = treeSize();
            return new Dimension((int) (d.width * zoom), (int) (d.height * zoom));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.scale(zoom, zoom);
            paintTree(g2);
            g2.dispose();
        }
    }

    /** Renders the whole tree to an image at 100% zoom (also used for screenshots and the report). */
    public BufferedImage renderImage() {
        Dimension d = treeSize();
        BufferedImage img = new BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, d.width, d.height);
        paintTree(g);
        g.dispose();
        return img;
    }

    private void saveImage() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("PNG image", "png"));
        chooser.setSelectedFile(new File("syntax-tree.png"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            if (!file.getName().toLowerCase().endsWith(".png")) {
                file = new File(file.getParentFile(), file.getName() + ".png");
            }
            try {
                ImageIO.write(renderImage(), "png", file);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Could not save: " + ex.getMessage());
            }
        }
    }
}
