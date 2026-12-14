import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Set;

/**
 * The look of the IDE: one colour palette, the fonts, rounded flat buttons,
 * small vector icons (drawn in code, so they look the same on every computer),
 * thin scroll bars and split-pane dividers.
 */
public final class Theme {
    private Theme() {}

    // ------------------------------------------------------------------ palette
    public static final Color WINDOW = new Color(0x0B0F14);
    public static final Color HEADER = new Color(0x0F141B);
    public static final Color SIDEBAR = new Color(0x0F141B);
    public static final Color EDITOR = new Color(0x0D1117);
    public static final Color PANEL = new Color(0x11161D);
    public static final Color RAISED = new Color(0x1A212B);
    public static final Color HOVER = new Color(0x222B37);
    public static final Color BORDER = new Color(0x232B36);
    public static final Color CURRENT_LINE = new Color(0x151C25);
    public static final Color SELECTION = new Color(0x264F78);

    public static final Color TEXT = new Color(0xE6EDF3);
    public static final Color MUTED = new Color(0x8B949E);
    public static final Color FAINT = new Color(0x4D5966);

    public static final Color BLUE = new Color(0x58A6FF);
    public static final Color VIOLET = new Color(0xBC8CFF);
    public static final Color GREEN = new Color(0x3FB950);
    public static final Color RED = new Color(0xF85149);
    public static final Color AMBER = new Color(0xD29922);

    public static final Color RUN = new Color(0x238636);
    public static final Color RUN_HOVER = new Color(0x2EA043);
    public static final Color STOP = new Color(0xB62324);
    public static final Color STOP_HOVER = new Color(0xDA3633);
    public static final Color ERROR_LINE = new Color(248, 81, 73, 38);

    // syntax colours
    public static final Color SYN_KEYWORD = new Color(0xFF7B72);
    public static final Color SYN_STRING = new Color(0xA5D6FF);
    public static final Color SYN_NUMBER = new Color(0x79C0FF);
    public static final Color SYN_COMMENT = new Color(0x6E7681);

    // ------------------------------------------------------------------ fonts
    private static Set<String> families;

    private static String firstAvailable(String fallback, String... names) {
        if (families == null) {
            families = Set.of(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        }
        for (String n : names) {
            if (families.contains(n)) return n;
        }
        return fallback;
    }

    public static Font ui(int style, float size) {
        return new Font(firstAvailable(Font.SANS_SERIF, "Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue", "Noto Sans", "DejaVu Sans"),
                style, Math.round(size));
    }

    public static Font mono(float size) {
        return new Font(firstAvailable(Font.MONOSPACED, "JetBrains Mono", "Cascadia Code", "Cascadia Mono", "Consolas",
                "Menlo", "DejaVu Sans Mono"), Font.PLAIN, Math.round(size));
    }

    // ------------------------------------------------------------------ icons

    /** Small line icons, drawn with Java2D. */
    public enum Glyph { PLAY, STOP, FOLDER, SAVE, BOOK, ERASE, TOKENS, BRACES, TREE, CHIP, TABLE, COPY, TRASH, FILE, WARN, OK }

    public static Icon icon(Glyph glyph, int size, Color color) {
        return new Icon() {
            public int getIconWidth() { return size; }
            public int getIconHeight() { return size; }

            public void paintIcon(Component c, Graphics g0, int x, int y) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                Color col = c != null && !c.isEnabled() ? FAINT : color;
                g.setColor(col);
                g.translate(x, y);
                float s = size / 16f;
                g.scale(s, s);
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                switch (glyph) {
                    case PLAY -> {
                        Path2D p = new Path2D.Float();
                        p.moveTo(4.5, 2.5); p.lineTo(13, 8); p.lineTo(4.5, 13.5); p.closePath();
                        g.fill(p);
                    }
                    case STOP -> g.fill(new RoundRectangle2D.Float(3.5f, 3.5f, 9, 9, 2, 2));
                    case FOLDER -> {
                        Path2D p = new Path2D.Float();
                        p.moveTo(1.5, 4); p.lineTo(6, 4); p.lineTo(7.5, 5.5); p.lineTo(14.5, 5.5);
                        p.lineTo(14.5, 13); p.lineTo(1.5, 13); p.closePath();
                        g.draw(p);
                    }
                    case SAVE -> {
                        g.draw(new RoundRectangle2D.Float(2, 2, 12, 12, 2, 2));
                        g.drawRect(5, 2, 6, 4);
                        g.drawRect(4, 9, 8, 5);
                    }
                    case BOOK -> {
                        g.drawLine(8, 4, 8, 14);
                        Path2D p = new Path2D.Float();
                        p.moveTo(8, 4); p.quadTo(5, 2, 1.5, 3); p.lineTo(1.5, 13); p.quadTo(5, 12, 8, 14);
                        p.quadTo(11, 12, 14.5, 13); p.lineTo(14.5, 3); p.quadTo(11, 2, 8, 4);
                        g.draw(p);
                    }
                    case ERASE -> {
                        g.drawLine(3, 14, 13, 14);
                        Path2D p = new Path2D.Float();
                        p.moveTo(9, 2.5); p.lineTo(13.5, 7); p.lineTo(8, 12.5); p.lineTo(5, 12.5); p.lineTo(2.5, 10);
                        p.closePath();
                        g.draw(p);
                    }
                    case TOKENS -> {
                        g.draw(new RoundRectangle2D.Float(1.5f, 4.5f, 5, 7, 2, 2));
                        g.draw(new RoundRectangle2D.Float(9.5f, 4.5f, 5, 7, 2, 2));
                    }
                    case BRACES -> {
                        Path2D p = new Path2D.Float();
                        p.moveTo(6, 2.5); p.quadTo(3.5, 2.5, 3.5, 5); p.lineTo(3.5, 6.5); p.quadTo(3.5, 8, 2, 8);
                        p.quadTo(3.5, 8, 3.5, 9.5); p.lineTo(3.5, 11); p.quadTo(3.5, 13.5, 6, 13.5);
                        g.draw(p);
                        Path2D q = new Path2D.Float();
                        q.moveTo(10, 2.5); q.quadTo(12.5, 2.5, 12.5, 5); q.lineTo(12.5, 6.5); q.quadTo(12.5, 8, 14, 8);
                        q.quadTo(12.5, 8, 12.5, 9.5); q.lineTo(12.5, 11); q.quadTo(12.5, 13.5, 10, 13.5);
                        g.draw(q);
                    }
                    case TREE -> {
                        g.fillOval(6, 1, 4, 4);
                        g.fillOval(1, 11, 4, 4);
                        g.fillOval(11, 11, 4, 4);
                        g.drawLine(8, 5, 3, 11);
                        g.drawLine(8, 5, 13, 11);
                    }
                    case CHIP -> {
                        g.draw(new RoundRectangle2D.Float(4, 4, 8, 8, 2, 2));
                        for (int i = 6; i <= 10; i += 4) {
                            g.drawLine(i, 1, i, 4); g.drawLine(i, 12, i, 15);
                            g.drawLine(1, i, 4, i); g.drawLine(12, i, 15, i);
                        }
                    }
                    case TABLE -> {
                        g.draw(new RoundRectangle2D.Float(1.5f, 2.5f, 13, 11, 2, 2));
                        g.drawLine(2, 6, 14, 6);
                        g.drawLine(6, 3, 6, 13);
                        g.drawLine(10, 6, 10, 13);
                    }
                    case COPY -> {
                        g.draw(new RoundRectangle2D.Float(5, 5, 9, 9, 2, 2));
                        g.drawLine(2, 11, 2, 3); g.drawLine(2, 2, 10, 2);
                    }
                    case TRASH -> {
                        g.drawLine(2, 4, 14, 4);
                        g.drawLine(6, 4, 6, 2); g.drawLine(6, 2, 10, 2); g.drawLine(10, 2, 10, 4);
                        g.draw(new RoundRectangle2D.Float(3.5f, 4, 9, 10, 2, 2));
                    }
                    case FILE -> {
                        Path2D p = new Path2D.Float();
                        p.moveTo(3.5, 1.5); p.lineTo(9.5, 1.5); p.lineTo(12.5, 4.5); p.lineTo(12.5, 14.5); p.lineTo(3.5, 14.5);
                        p.closePath();
                        g.draw(p);
                    }
                    case WARN -> {
                        g.fillOval(1, 1, 14, 14);
                        g.setColor(WINDOW);
                        g.fillRect(7, 4, 2, 6);
                        g.fillRect(7, 11, 2, 2);
                    }
                    case OK -> {
                        g.fillOval(1, 1, 14, 14);
                        g.setColor(WINDOW);
                        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g.drawLine(4, 8, 7, 11);
                        g.drawLine(7, 11, 12, 5);
                    }
                }
                g.dispose();
            }
        };
    }

    // ------------------------------------------------------------------ buttons

    public enum Kind { RUN, STOP, PRIMARY, TOOL, GHOST }

    /** A flat, rounded button that paints its own background for its kind and state. */
    public static final class FlatButton extends JButton {
        private final Kind kind;

        public FlatButton(String text, Glyph glyph, Kind kind) {
            super(text);
            this.kind = kind;
            setFont(ui(Font.BOLD, kind == Kind.RUN || kind == Kind.STOP ? 13.5f : 12.5f));
            setForeground(kind == Kind.GHOST || kind == Kind.TOOL ? TEXT : Color.WHITE);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setIconTextGap(7);
            int padX = text.isEmpty() ? 8 : 13;
            setBorder(new EmptyBorder(7, padX, 7, padX));
            if (glyph != null) {
                Color iconColor = switch (kind) {
                    case RUN, STOP, PRIMARY -> Color.WHITE;
                    case TOOL -> VIOLET;
                    case GHOST -> MUTED;
                };
                setIcon(icon(glyph, 15, iconColor));
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            ButtonModel m = getModel();
            boolean hover = m.isRollover() && isEnabled();
            boolean pressed = m.isPressed() && isEnabled();
            Color fill = switch (kind) {
                case RUN -> hover ? RUN_HOVER : RUN;
                case STOP -> hover ? STOP_HOVER : STOP;
                case PRIMARY -> hover ? new Color(0x388BFD) : new Color(0x1F6FEB);
                case TOOL -> hover ? HOVER : RAISED;
                case GHOST -> hover ? HOVER : null;
            };
            if (!isEnabled() && kind != Kind.GHOST) {
                fill = RAISED;
            }
            if (pressed && fill != null) {
                fill = fill.darker();
            }
            if (fill != null) {
                g.setColor(fill);
                g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 9, 9));
            }
            if (kind == Kind.TOOL) {
                g.setColor(hover ? new Color(0x3A4555) : BORDER);
                g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 9, 9));
            }
            g.dispose();
            setForeground(isEnabled() ? (kind == Kind.GHOST || kind == Kind.TOOL ? TEXT : Color.WHITE) : FAINT);
            super.paintComponent(g0);
        }
    }

    // ------------------------------------------------------------------ containers

    /** Thin, rounded scroll bars without arrow buttons. */
    public static void style(JScrollPane scroll, Color background) {
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(background);
        scroll.setBackground(background);
        for (JScrollBar bar : new JScrollBar[]{scroll.getVerticalScrollBar(), scroll.getHorizontalScrollBar()}) {
            bar.setUI(new SlimScrollBarUI(background));
            bar.setPreferredSize(bar.getOrientation() == JScrollBar.VERTICAL ? new Dimension(10, 0) : new Dimension(0, 10));
            bar.setUnitIncrement(18);
            bar.setOpaque(false);
        }
        JPanel corner = new JPanel();
        corner.setBackground(background);
        scroll.setCorner(JScrollPane.LOWER_RIGHT_CORNER, corner);
        scroll.setCorner(JScrollPane.LOWER_LEFT_CORNER, corner);
    }

    private static final class SlimScrollBarUI extends BasicScrollBarUI {
        private final Color track;

        SlimScrollBarUI(Color track) {
            this.track = track;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) { return zero(); }

        @Override
        protected JButton createIncreaseButton(int orientation) { return zero(); }

        private static JButton zero() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setMinimumSize(new Dimension(0, 0));
            b.setMaximumSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            g.setColor(track);
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override
        protected void paintThumb(Graphics g0, JComponent c, Rectangle r) {
            if (r.isEmpty()) return;
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(isThumbRollover() ? new Color(0x4B5563) : new Color(0x30363D));
            g.fill(new RoundRectangle2D.Float(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8));
            g.dispose();
        }
    }

    /** A split pane with a one-pixel divider line and a wider invisible grab area. */
    public static JSplitPane split(int orientation, Component a, Component b) {
        JSplitPane split = new JSplitPane(orientation, a, b);
        split.setContinuousLayout(true);
        split.setDividerSize(5);
        split.setBackground(WINDOW);
        split.setUI(new BasicSplitPaneUI() {
            @Override
            public BasicSplitPaneDivider createDefaultDivider() {
                return new BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(Graphics g) {
                        g.setColor(WINDOW);
                        g.fillRect(0, 0, getWidth(), getHeight());
                        g.setColor(BORDER);
                        if (orientation == JSplitPane.VERTICAL_SPLIT) {
                            g.fillRect(0, getHeight() / 2, getWidth(), 1);
                        } else {
                            g.fillRect(getWidth() / 2, 0, 1, getHeight());
                        }
                    }
                };
            }
        });
        split.setBorder(BorderFactory.createEmptyBorder()); // after setUI, which would put the default border back
        ((BasicSplitPaneUI) split.getUI()).getDivider().setBorder(null);
        return split;
    }

    /** A small uppercase section title, as used in sidebars and panel headers. */
    public static JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text.toUpperCase());
        l.setFont(ui(Font.BOLD, 11f));
        l.setForeground(MUTED);
        return l;
    }

    /** A thin vertical line between groups of toolbar buttons. */
    public static JComponent separator() {
        JPanel line = new JPanel();
        line.setBackground(BORDER);
        line.setPreferredSize(new Dimension(1, 22));
        line.setMaximumSize(new Dimension(1, 22));
        return line;
    }

    /** The app's mark: a rounded square with a blue-to-violet gradient and a lambda. */
    public static JComponent logo(int size) {
        return new JComponent() {
            {
                setPreferredSize(new Dimension(size, size));
            }

            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setPaint(new GradientPaint(0, 0, new Color(0x388BFD), size, size, new Color(0x8957E5)));
                g.fill(new RoundRectangle2D.Float(0, 0, size, size, size / 3f, size / 3f));
                g.setColor(Color.WHITE);
                g.setFont(new Font(Font.SERIF, Font.BOLD, Math.round(size * 0.68f)));
                FontMetrics fm = g.getFontMetrics();
                String s = "λ";
                g.drawString(s, (size - fm.stringWidth(s)) / 2f, (size + fm.getAscent() - fm.getDescent()) / 2f);
                g.dispose();
            }
        };
    }

    // ------------------------------------------------------------------ switches, tabs, status

    /**
     * One part of a segmented switch (the engine choice), or a tab (Output / Problems)
     * when {@link #setTabStyle(boolean)} is on. Belongs to a ButtonGroup.
     */
    public static final class Segment extends JToggleButton {
        private boolean tab;
        private boolean badge;

        public Segment(String text) {
            super(text);
            setFont(ui(Font.BOLD, 12f));
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(6, 12, 6, 12));
        }

        public void setTabStyle(boolean on) {
            tab = on;
            setBorder(on ? new EmptyBorder(7, 12, 7, 12) : new EmptyBorder(6, 12, 6, 12));
            repaint();
        }

        /** A red count look, used when the Problems tab has errors. */
        public void setBadge(boolean on) {
            badge = on;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean on = isSelected();
            boolean hover = getModel().isRollover() && isEnabled();
            if (tab) {
                if (hover && !on) {
                    g.setColor(HOVER);
                    g.fill(new RoundRectangle2D.Float(0, 3, getWidth(), getHeight() - 6, 8, 8));
                }
                if (on) {
                    g.setColor(badge ? RED : BLUE);
                    g.fillRoundRect(8, getHeight() - 2, getWidth() - 16, 2, 2, 2);
                }
                setForeground(badge ? new Color(0xFF938A) : on ? TEXT : MUTED);
            } else {
                if (on) {
                    g.setPaint(new GradientPaint(0, 0, new Color(0x2B3647), 0, getHeight(), new Color(0x222B38)));
                    g.fill(new RoundRectangle2D.Float(2, 2, getWidth() - 4, getHeight() - 4, 8, 8));
                    g.setColor(new Color(0x3A4A60));
                    g.draw(new RoundRectangle2D.Float(2.5f, 2.5f, getWidth() - 5, getHeight() - 5, 8, 8));
                } else if (hover) {
                    g.setColor(new Color(0x18202A));
                    g.fill(new RoundRectangle2D.Float(2, 2, getWidth() - 4, getHeight() - 4, 8, 8));
                }
                setForeground(!isEnabled() ? FAINT : on ? TEXT : MUTED);
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** The rounded track that holds the parts of a segmented switch. */
    public static JComponent segmentGroup(JComponent... parts) {
        JPanel track = new JPanel(new GridLayout(1, parts.length, 0, 0)) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(WINDOW);
                g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 11, 11));
                g.setColor(BORDER);
                g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 11, 11));
                g.dispose();
            }
        };
        track.setOpaque(false);
        track.setBorder(new EmptyBorder(1, 1, 1, 1));
        for (JComponent p : parts) {
            track.add(p);
        }
        return track;
    }

    /** The coloured status light in the status bar, with a soft glow. */
    public static final class Dot extends JComponent {
        private Color color = GREEN;

        public Dot() {
            setPreferredSize(new Dimension(14, 14));
        }

        public void setColor(Color c) {
            color = c;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int cx = getWidth() / 2, cy = getHeight() / 2;
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 55));
            g.fillOval(cx - 6, cy - 6, 12, 12);
            g.setColor(color);
            g.fillOval(cx - 3, cy - 3, 7, 7);
            g.dispose();
        }
    }
}
