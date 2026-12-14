import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Shows the grammar analysis: summary and LL(1) verdict, the EBNF source, the BNF productions,
 * FIRST and FOLLOW sets, and the full LL(1) parse table (conflicting cells in red).
 */
public class GrammarWindow extends JFrame {
    private static final Font MONO = new Font(Font.MONOSPACED, Font.PLAIN, 13);
    private static final Font TEXT = new Font(Font.SANS_SERIF, Font.PLAIN, 14);

    private final GrammarAnalyzer g;

    public GrammarWindow(GrammarAnalyzer g, Path file) {
        super("Grammar — FIRST / FOLLOW sets and LL(1) table");
        this.g = g;
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Summary", summaryTab(file));
        tabs.addTab("Grammar (EBNF)", textTab(g.source()));
        tabs.addTab("BNF productions", productionsTab());
        tabs.addTab("FIRST / FOLLOW", setsTab());
        tabs.addTab("LL(1) table", tableTab());
        setContentPane(tabs);
        setSize(1150, 720);
        setLocationByPlatform(true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    private JComponent summaryTab(Path file) {
        StringBuilder sb = new StringBuilder();
        sb.append("Grammar file: ").append(file).append("\n\n");
        sb.append(g.summary()).append('\n');
        sb.append("How this is checked\n");
        sb.append("1. The EBNF is converted to plain BNF. [ x ] becomes  A -> x | ε,  { x } becomes  A -> x A | ε,\n");
        sb.append("   and ( a | b ) becomes  A -> a | b.  The new rules are named after their source rule, e.g. term_rep1.\n");
        sb.append("2. FIRST(A): the tokens that can start A.  FOLLOW(A): the tokens that can come right after A.\n");
        sb.append("3. For each production A -> α, the table cell [A, t] gets the production for every t in FIRST(α),\n");
        sb.append("   and, if α can be empty, for every t in FOLLOW(A).\n");
        sb.append("4. The grammar is LL(1) when no cell gets two productions: then the current token alone\n");
        sb.append("   always tells the parser which rule to use, with no backtracking.\n");
        if (!g.leftRecursive().isEmpty()) {
            sb.append("\nLeft-recursive rules (a top-down parser would loop forever): ")
              .append(String.join(", ", g.leftRecursive())).append('\n');
        }
        JTextArea area = new JTextArea(sb.toString());
        area.setFont(TEXT);
        area.setEditable(false);
        area.setMargin(new Insets(16, 16, 16, 16));
        JLabel verdict = new JLabel(g.isLL1()
                ? "  ✓  The grammar is LL(1): " + g.conflicts().size() + " conflicts in the table."
                : "  ✗  The grammar is NOT LL(1): " + g.conflicts().size() + " conflict(s), listed below.");
        verdict.setFont(TEXT.deriveFont(Font.BOLD, 18f));
        verdict.setOpaque(true);
        verdict.setBackground(g.isLL1() ? new Color(220, 252, 231) : new Color(254, 226, 226));
        verdict.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel p = new JPanel(new BorderLayout());
        p.add(verdict, BorderLayout.NORTH);
        p.add(new JScrollPane(area), BorderLayout.CENTER);
        return p;
    }

    private static JComponent textTab(String text) {
        JTextArea area = new JTextArea(text);
        area.setFont(MONO);
        area.setEditable(false);
        area.setMargin(new Insets(12, 12, 12, 12));
        area.setCaretPosition(0);
        return new JScrollPane(area);
    }

    private JComponent productionsTab() {
        List<GrammarAnalyzer.Production> ps = g.productions();
        String[] cols = {"No.", "Non-terminal", "→ Body", "Made from rule"};
        Object[][] rows = new Object[ps.size()][];
        for (int i = 0; i < ps.size(); i++) {
            GrammarAnalyzer.Production p = ps.get(i);
            rows[i] = new Object[]{p.number(), p.head(), p.bodyText(), p.origin() == null ? "" : p.origin()};
        }
        JTable t = simpleTable(rows, cols);
        t.getColumnModel().getColumn(0).setMaxWidth(60);
        t.getColumnModel().getColumn(1).setPreferredWidth(160);
        t.getColumnModel().getColumn(2).setPreferredWidth(620);
        return new JScrollPane(t);
    }

    private JComponent setsTab() {
        List<String> names = new ArrayList<>(g.ruleNames());
        for (String nt : g.nonterminals()) {
            if (!names.contains(nt)) names.add(nt);
        }
        String[] cols = {"Non-terminal", "Can be empty", "FIRST", "FOLLOW"};
        Object[][] rows = new Object[names.size()][];
        for (int i = 0; i < names.size(); i++) {
            String nt = names.get(i);
            rows[i] = new Object[]{nt, g.isNullable(nt) ? "yes" : "",
                    "{ " + String.join("  ", g.first(nt)) + " }", "{ " + String.join("  ", g.follow(nt)) + " }"};
        }
        JTable t = simpleTable(rows, cols);
        t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        t.getColumnModel().getColumn(0).setPreferredWidth(160);
        t.getColumnModel().getColumn(1).setPreferredWidth(100);
        int longestFirst = 0, longestFollow = 0;
        for (Object[] row : rows) {
            longestFirst = Math.max(longestFirst, row[2].toString().length());
            longestFollow = Math.max(longestFollow, row[3].toString().length());
        }
        t.getColumnModel().getColumn(2).setPreferredWidth(Math.max(300, longestFirst * 8 + 20));
        t.getColumnModel().getColumn(3).setPreferredWidth(Math.max(300, longestFollow * 8 + 20));
        JLabel note = new JLabel("  Rules written in DSL.ebnf come first; the helper rules generated for [ ], { } and ( ) follow.");
        note.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        JPanel p = new JPanel(new BorderLayout());
        p.add(note, BorderLayout.NORTH);
        p.add(new JScrollPane(t), BorderLayout.CENTER);
        return p;
    }

    private JComponent tableTab() {
        List<String> rowsNames = g.nonterminals();
        List<String> cols = g.tableColumns();
        AbstractTableModel model = new AbstractTableModel() {
            public int getRowCount() { return rowsNames.size(); }
            public int getColumnCount() { return cols.size() + 1; }
            public String getColumnName(int c) { return c == 0 ? "" : cols.get(c - 1); }
            public Object getValueAt(int r, int c) {
                if (c == 0) return rowsNames.get(r);
                List<GrammarAnalyzer.Production> cell = g.cell(rowsNames.get(r), cols.get(c - 1));
                if (cell.isEmpty()) return "";
                StringBuilder sb = new StringBuilder();
                for (GrammarAnalyzer.Production p : cell) {
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(p.number());
                }
                return sb.toString();
            }
        };
        JTable t = new JTable(model) {
            @Override
            public String getToolTipText(java.awt.event.MouseEvent e) {
                int r = rowAtPoint(e.getPoint());
                int c = columnAtPoint(e.getPoint());
                if (r < 0 || c <= 0) return null;
                List<GrammarAnalyzer.Production> cell = g.cell(rowsNames.get(r), cols.get(c - 1));
                if (cell.isEmpty()) return null;
                StringBuilder sb = new StringBuilder("<html>");
                for (GrammarAnalyzer.Production p : cell) {
                    sb.append('(').append(p.number()).append(") ").append(escape(p.toString())).append("<br>");
                }
                return sb.append("</html>").toString();
            }
        };
        t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        t.setRowHeight(22);
        t.setFont(MONO);
        t.getTableHeader().setFont(MONO.deriveFont(Font.BOLD));
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean sel, boolean focus, int r, int c) {
                Component comp = super.getTableCellRendererComponent(table, value, sel, focus, r, c);
                setHorizontalAlignment(c == 0 ? LEFT : CENTER);
                if (!sel) {
                    String v = String.valueOf(value);
                    if (c == 0) comp.setBackground(new Color(243, 244, 246));
                    else if (v.contains(",")) comp.setBackground(new Color(254, 202, 202));
                    else if (!v.isEmpty()) comp.setBackground(new Color(220, 252, 231));
                    else comp.setBackground(Color.WHITE);
                }
                return comp;
            }
        };
        for (int c = 0; c < t.getColumnCount(); c++) {
            TableColumn col = t.getColumnModel().getColumn(c);
            col.setCellRenderer(renderer);
            col.setPreferredWidth(c == 0 ? 150 : Math.max(46, 10 * cols.get(c - 1).length()));
        }
        JLabel note = new JLabel("  Each filled cell holds the number of the production to use (hover for the rule). "
                + "Green = one choice. Red = a conflict (two choices).");
        note.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        JPanel p = new JPanel(new BorderLayout());
        p.add(note, BorderLayout.NORTH);
        p.add(new JScrollPane(t), BorderLayout.CENTER);
        return p;
    }

    private static JTable simpleTable(Object[][] rows, String[] cols) {
        JTable t = new JTable(rows, cols) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }

            @Override
            public String getToolTipText(java.awt.event.MouseEvent e) {
                int r = rowAtPoint(e.getPoint());
                int c = columnAtPoint(e.getPoint());
                if (r < 0 || c < 0) return null;
                Object v = getValueAt(r, c);
                return v == null || v.toString().isEmpty() ? null : "<html><p width='600'>" + escape(v.toString()) + "</p></html>";
            }
        };
        t.setFont(MONO);
        t.setRowHeight(22);
        t.getTableHeader().setFont(TEXT.deriveFont(Font.BOLD));
        return t;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
