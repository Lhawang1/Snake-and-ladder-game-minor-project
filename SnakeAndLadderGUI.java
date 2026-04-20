import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import java.util.Timer;

public class SnakeAndLadderGUI {

    // ─── Constants ─────────────────────────────────────────────────────────────
    static final int BOARD_SIZE = 100;
    static final int CELL_SIZE = 62;
    static final int BOARD_CELLS = 10;
    static final int BOARD_PX = CELL_SIZE * BOARD_CELLS;

    // Snakes: head → tail
    static final Map<Integer, Integer> SNAKES = new LinkedHashMap<>() {
        {
            put(99, 21);
            put(87, 24);
            put(74, 53);
            put(62, 19);
            put(49, 11);
            put(40, 3);
            put(27, 5);
        }
    };

    // Ladders: bottom → top
    static final Map<Integer, Integer> LADDERS = new LinkedHashMap<>() {
        {
            put(4, 14);
            put(9, 31);
            put(20, 38);
            put(28, 84);
            put(51, 67);
            put(63, 81);
            put(71, 91);
        }
    };

    // Player tokens & colors
    static final Color[] PLAYER_COLORS = {
            new Color(0xFF4757), new Color(0x2ED573), new Color(0x1E90FF), new Color(0xFFA502)
    };
    static final String[] PLAYER_ICONS = { "♠", "♥", "♦", "♣" };

    // Palette
    static final Color BG_DARK = new Color(0x0F0F1A);
    static final Color PANEL_BG = new Color(0x1A1A2E);
    static final Color PANEL_CARD = new Color(0x16213E);
    static final Color ACCENT = new Color(0xE94560);
    static final Color GOLD = new Color(0xFFD700);
    static final Color TEXT_PRIMARY = new Color(0xF0F0F0);
    static final Color TEXT_MUTED = new Color(0x8A8A9A);

    static final Color[] CELL_EVEN = { new Color(0x1E2D4A), new Color(0x22354F) };
    static final Color[] CELL_ODD = { new Color(0x263350), new Color(0x2A3A55) };

    // ─── Model ─────────────────────────────────────────────────────────────────
    static class Player {
        String name;
        int position;
        int wins;
        Color color;
        String icon;

        Player(String name, int idx) {
            this.name = name;
            this.color = PLAYER_COLORS[idx];
            this.icon = PLAYER_ICONS[idx];
        }

        void reset() {
            position = 0;
        }
    }

    // ─── State ─────────────────────────────────────────────────────────────────
    List<Player> players = new ArrayList<>();
    int currentTurn = 0;
    int lastRoll = 0;
    String statusMsg = "Press ROLL to begin!";
    boolean gameOver = false;
    boolean rolling = false;

    // ─── UI refs ───────────────────────────────────────────────────────────────
    JFrame frame;
    BoardPanel boardPanel;
    JLabel statusLabel;
    JLabel rollLabel;
    JButton rollButton;
    JPanel scorePanel;
    DicePanel dicePanel;

    // ══════════════════════════════════════════════════════════════════════════
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new SnakeAndLadderGUI().showSetupDialog());
    }

    // ─── Setup dialog ──────────────────────────────────────────────────────────
    void showSetupDialog() {
        JDialog dlg = new JDialog((Frame) null, "Snakes & Ladders — Setup", true);
        dlg.setUndecorated(true);
        dlg.setSize(440, 520);
        dlg.setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout()) {
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                GradientPaint gp = new GradientPaint(0, 0, new Color(0x0F0F1A), getWidth(), getHeight(),
                        new Color(0x1A1A2E));
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                // border glow
                g2.setColor(ACCENT);
                g2.setStroke(new BasicStroke(2));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 18, 18);
            }
        };
        root.setBorder(BorderFactory.createEmptyBorder(30, 36, 30, 36));

        // Title
        JLabel title = styledLabel("🎲 SNAKES & LADDERS", 26, Font.BOLD, GOLD);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        JLabel sub = styledLabel("Choose players to begin", 13, Font.PLAIN, TEXT_MUTED);
        sub.setHorizontalAlignment(SwingConstants.CENTER);

        JPanel titlePanel = new JPanel(new GridLayout(2, 1, 0, 4));
        titlePanel.setOpaque(false);
        titlePanel.add(title);
        titlePanel.add(sub);

        // Player count
        JLabel countLbl = styledLabel("Number of Players", 13, Font.BOLD, TEXT_PRIMARY);
        JSpinner countSpinner = new JSpinner(new SpinnerNumberModel(2, 2, 4, 1));
        styleSpinner(countSpinner);

        // Name fields
        String[] defaults = { "Alice", "Bob", "Charlie", "Diana" };
        JTextField[] nameFields = new JTextField[4];
        JPanel namesPanel = new JPanel(new GridLayout(4, 1, 0, 8));
        namesPanel.setOpaque(false);
        for (int i = 0; i < 4; i++) {
            nameFields[i] = new JTextField(defaults[i]);
            styleTextField(nameFields[i], PLAYER_COLORS[i], PLAYER_ICONS[i]);
            namesPanel.add(nameFields[i]);
        }

        // Update enabled fields on spinner change
        countSpinner.addChangeListener(e -> {
            int n = (int) countSpinner.getValue();
            for (int i = 0; i < 4; i++)
                nameFields[i].setEnabled(i < n);
            updateNameFieldOpacity(nameFields, n);
        });
        updateNameFieldOpacity(nameFields, 2);

        // Start button
        JButton startBtn = new JButton("START GAME");
        styleButton(startBtn, ACCENT, Color.WHITE);
        startBtn.addActionListener(e -> {
            int n = (int) countSpinner.getValue();
            players.clear();
            for (int i = 0; i < n; i++) {
                String nm = nameFields[i].getText().trim();
                players.add(new Player(nm.isEmpty() ? defaults[i] : nm, i));
            }
            dlg.dispose();
            buildMainWindow();
        });

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setOpaque(false);
        form.add(Box.createVerticalStrut(18));
        form.add(titlePanel);
        form.add(Box.createVerticalStrut(24));
        form.add(countLbl);
        form.add(Box.createVerticalStrut(6));
        form.add(countSpinner);
        form.add(Box.createVerticalStrut(18));
        form.add(styledLabel("Player Names", 13, Font.BOLD, TEXT_PRIMARY));
        form.add(Box.createVerticalStrut(8));
        form.add(namesPanel);
        form.add(Box.createVerticalStrut(24));
        form.add(startBtn);

        root.add(form, BorderLayout.CENTER);
        dlg.add(root);
        dlg.setVisible(true);
    }

    void updateNameFieldOpacity(JTextField[] fields, int active) {
        for (int i = 0; i < 4; i++) {
            fields[i].setEnabled(i < active);
            fields[i].setForeground(i < active ? TEXT_PRIMARY : TEXT_MUTED);
        }
    }

    // ─── Main window ───────────────────────────────────────────────────────────
    void buildMainWindow() {
        frame = new JFrame("Snakes & Ladders");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setResizable(false);
        frame.getContentPane().setBackground(BG_DARK);

        // Left: board
        boardPanel = new BoardPanel();
        boardPanel.setPreferredSize(new Dimension(BOARD_PX + 2, BOARD_PX + 2));

        // Right: control panel
        JPanel controlPanel = buildControlPanel();
        controlPanel.setPreferredSize(new Dimension(280, BOARD_PX + 2));

        JPanel main = new JPanel(new BorderLayout(16, 0));
        main.setBackground(BG_DARK);
        main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        main.add(boardPanel, BorderLayout.CENTER);
        main.add(controlPanel, BorderLayout.EAST);

        frame.add(main);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    JPanel buildControlPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(PANEL_BG);
        panel.setBorder(new CompoundBorder(
                new LineBorder(ACCENT, 1, true),
                BorderFactory.createEmptyBorder(20, 16, 20, 16)));

        // Title
        JLabel title = styledLabel("🎲 SNAKES &", 18, Font.BOLD, GOLD);
        JLabel title2 = styledLabel("   LADDERS", 18, Font.BOLD, GOLD);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        title2.setAlignmentX(Component.CENTER_ALIGNMENT);

        // Dice panel
        dicePanel = new DicePanel();
        dicePanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        dicePanel.setMaximumSize(new Dimension(100, 100));

        // Roll label
        rollLabel = styledLabel("", 15, Font.BOLD, TEXT_MUTED);
        rollLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        // Status
        statusLabel = styledLabel(statusMsg, 12, Font.PLAIN, TEXT_PRIMARY);
        statusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        statusLabel.setHorizontalAlignment(SwingConstants.CENTER);

        // Roll button
        rollButton = new JButton("ROLL DICE");
        styleButton(rollButton, ACCENT, Color.WHITE);
        rollButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        rollButton.addActionListener(e -> doRoll());

        // Scoreboard
        JLabel scoreLbl = styledLabel("SCOREBOARD", 12, Font.BOLD, TEXT_MUTED);
        scoreLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        scorePanel = new JPanel();
        scorePanel.setLayout(new BoxLayout(scorePanel, BoxLayout.Y_AXIS));
        scorePanel.setBackground(PANEL_CARD);
        scorePanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        scorePanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        scorePanel.setMaximumSize(new Dimension(260, 200));
        refreshScorePanel();

        // New game button
        JButton newBtn = new JButton("NEW GAME");
        styleButton(newBtn, new Color(0x2C2C44), TEXT_MUTED);
        newBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        newBtn.addActionListener(e -> {
            frame.dispose();
            players.clear();
            currentTurn = 0;
            lastRoll = 0;
            gameOver = false;
            rolling = false;
            statusMsg = "Press ROLL to begin!";
            showSetupDialog();
        });

        panel.add(title);
        panel.add(title2);
        panel.add(Box.createVerticalStrut(20));
        panel.add(dicePanel);
        panel.add(Box.createVerticalStrut(8));
        panel.add(rollLabel);
        panel.add(Box.createVerticalStrut(12));
        panel.add(statusLabel);
        panel.add(Box.createVerticalStrut(16));
        panel.add(rollButton);
        panel.add(Box.createVerticalStrut(24));
        panel.add(scoreLbl);
        panel.add(Box.createVerticalStrut(8));
        panel.add(scorePanel);
        panel.add(Box.createVerticalGlue());
        panel.add(newBtn);

        return panel;
    }

    // ─── Roll logic ────────────────────────────────────────────────────────────
    void doRoll() {
        if (gameOver || rolling)
            return;
        rolling = true;
        rollButton.setEnabled(false);

        Player current = players.get(currentTurn % players.size());

        // Animate dice
        int[] rolls = new int[10];
        for (int i = 0; i < 10; i++)
            rolls[i] = new Random().nextInt(6) + 1;
        final int finalRoll = new Random().nextInt(6) + 1;

        Timer t = new Timer();
        final int[] step = { 0 };
        t.scheduleAtFixedRate(new TimerTask() {
            public void run() {
                if (step[0] < rolls.length) {
                    dicePanel.setValue(rolls[step[0]++]);
                } else {
                    t.cancel();
                    SwingUtilities.invokeLater(() -> finishRoll(current, finalRoll));
                }
            }
        }, 0, 60);
    }

    void finishRoll(Player current, int roll) {
        lastRoll = roll;
        dicePanel.setValue(roll);
        rollLabel.setText(current.name + " rolled " + roll);
        rollLabel.setForeground(current.color);

        int newPos = current.position + roll;
        if (newPos > BOARD_SIZE) {
            statusMsg = "Too high! " + current.name + " stays at " + current.position + ".";
        } else {
            current.position = newPos;
            if (SNAKES.containsKey(current.position)) {
                int tail = SNAKES.get(current.position);
                statusMsg = "🐍 Snake! " + current.name + " slides " + current.position + " → " + tail;
                current.position = tail;
            } else if (LADDERS.containsKey(current.position)) {
                int top = LADDERS.get(current.position);
                statusMsg = "🪜 Ladder! " + current.name + " climbs " + current.position + " → " + top;
                current.position = top;
            } else {
                statusMsg = current.icon + " " + current.name + " is now at " + current.position;
            }

            if (current.position == BOARD_SIZE) {
                current.wins++;
                statusMsg = "🏆 " + current.name + " WINS THE ROUND!";
                gameOver = true;
                rollButton.setText("PLAY AGAIN");
                rollButton.setBackground(GOLD);
                rollButton.setForeground(BG_DARK);
                rollButton.addActionListener(e2 -> {
                    players.forEach(Player::reset);
                    currentTurn = 0;
                    gameOver = false;
                    rollButton.setText("ROLL DICE");
                    styleButton(rollButton, ACCENT, Color.WHITE);
                    statusMsg = "New round! Press ROLL.";
                    statusLabel.setText(statusMsg);
                    refreshScorePanel();
                    boardPanel.repaint();
                });
                refreshScorePanel();
                rolling = false;
                rollButton.setEnabled(true);
                statusLabel.setText(statusMsg);
                boardPanel.repaint();
                return;
            }
        }

        currentTurn++;
        statusLabel.setText(statusMsg);
        boardPanel.repaint();
        rolling = false;
        rollButton.setEnabled(true);
    }

    void refreshScorePanel() {
        scorePanel.removeAll();
        for (Player p : players) {
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setBackground(PANEL_CARD);
            row.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
            JLabel nameLbl = styledLabel(p.icon + " " + p.name, 12, Font.BOLD, p.color);
            JLabel winsLbl = styledLabel(p.wins + " win" + (p.wins != 1 ? "s" : ""), 12, Font.PLAIN, TEXT_MUTED);
            JLabel posLbl = styledLabel("pos " + p.position, 11, Font.PLAIN, TEXT_MUTED);
            JPanel right = new JPanel(new GridLayout(2, 1));
            right.setBackground(PANEL_CARD);
            right.add(winsLbl);
            right.add(posLbl);
            row.add(nameLbl, BorderLayout.WEST);
            row.add(right, BorderLayout.EAST);
            scorePanel.add(row);
        }
        scorePanel.revalidate();
        scorePanel.repaint();
    }

    // ─── Board Panel ───────────────────────────────────────────────────────────
    class BoardPanel extends JPanel {
        BoardPanel() {
            setBackground(BG_DARK);
        }

        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            drawCells(g2);
            drawSnakes(g2);
            drawLadders(g2);
            drawTokens(g2);
        }

        void drawCells(Graphics2D g2) {
            Font numFont = new Font("Monospaced", Font.BOLD, 10);
            g2.setFont(numFont);

            for (int row = 0; row < BOARD_CELLS; row++) {
                for (int col = 0; col < BOARD_CELLS; col++) {
                    int num = cellNumber(row, col);
                    int[] px = cellPixel(num);
                    int x = px[0], y = px[1];

                    // alternating cell color
                    boolean even = (row + col) % 2 == 0;
                    Color base = even ? CELL_EVEN[0] : CELL_ODD[0];
                    if (SNAKES.containsKey(num))
                        base = new Color(0x3D1A1A);
                    if (LADDERS.containsKey(num))
                        base = new Color(0x1A3D1A);
                    if (num == BOARD_SIZE)
                        base = new Color(0x3D3000);

                    g2.setColor(base);
                    g2.fillRect(x, y, CELL_SIZE, CELL_SIZE);

                    // border
                    g2.setColor(new Color(0x2A3A55));
                    g2.drawRect(x, y, CELL_SIZE, CELL_SIZE);

                    // number
                    g2.setColor(num == BOARD_SIZE ? GOLD : TEXT_MUTED);
                    g2.setFont(new Font("Monospaced", num == BOARD_SIZE ? Font.BOLD : Font.PLAIN,
                            num == BOARD_SIZE ? 13 : 10));
                    g2.drawString(String.valueOf(num), x + 4, y + 14);

                    // special labels
                    if (num == BOARD_SIZE) {
                        g2.setFont(new Font("SansSerif", Font.BOLD, 18));
                        g2.setColor(GOLD);
                        g2.drawString("★", x + CELL_SIZE / 2 - 9, y + CELL_SIZE / 2 + 10);
                    }
                }
            }
        }

        void drawSnakes(Graphics2D g2) {
            g2.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (Map.Entry<Integer, Integer> e : SNAKES.entrySet()) {
                int[] head = cellCenter(e.getKey());
                int[] tail = cellCenter(e.getValue());
                // Draw wavy snake body
                GradientPaint gp = new GradientPaint(head[0], head[1], new Color(0xFF4757), tail[0], tail[1],
                        new Color(0xFF6B81));
                g2.setPaint(gp);
                drawWavyLine(g2, head[0], head[1], tail[0], tail[1], 12);
                // Head circle
                g2.setColor(new Color(0xFF4757));
                g2.fillOval(head[0] - 8, head[1] - 8, 16, 16);
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
                g2.drawString("🐍", head[0] - 7, head[1] + 4);
            }
        }

        void drawLadders(Graphics2D g2) {
            for (Map.Entry<Integer, Integer> e : LADDERS.entrySet()) {
                int[] bottom = cellCenter(e.getKey());
                int[] top = cellCenter(e.getValue());
                // Rails
                int dx = 6;
                g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                GradientPaint gp = new GradientPaint(bottom[0], bottom[1], new Color(0x2ED573), top[0], top[1],
                        new Color(0x7BED9F));
                g2.setPaint(gp);
                g2.drawLine(bottom[0] - dx, bottom[1], top[0] - dx, top[1]);
                g2.drawLine(bottom[0] + dx, bottom[1], top[0] + dx, top[1]);
                // Rungs
                g2.setStroke(new BasicStroke(3f));
                double dist = Math.hypot(top[0] - bottom[0], top[1] - bottom[1]);
                int rungs = Math.max(2, (int) (dist / 28));
                for (int r = 1; r < rungs; r++) {
                    double t = (double) r / rungs;
                    int rx = (int) (bottom[0] + t * (top[0] - bottom[0]));
                    int ry = (int) (bottom[1] + t * (top[1] - bottom[1]));
                    g2.drawLine(rx - dx, ry, rx + dx, ry);
                }
            }
        }

        void drawWavyLine(Graphics2D g2, int x1, int y1, int x2, int y2, int amplitude) {
            Path2D.Double path = new Path2D.Double();
            double dx = x2 - x1, dy = y2 - y1;
            double len = Math.hypot(dx, dy);
            double ux = dx / len, uy = dy / len;
            double nx = -uy, ny = ux;
            int segs = 10;
            path.moveTo(x1, y1);
            for (int i = 1; i <= segs; i++) {
                double t = (double) i / segs;
                double wave = amplitude * Math.sin(i * Math.PI);
                double px = x1 + t * dx + wave * nx;
                double py = y1 + t * dy + wave * ny;
                path.lineTo(px, py);
            }
            g2.draw(path);
        }

        void drawTokens(Graphics2D g2) {
            // Group players on same cell
            Map<Integer, List<Player>> grouped = new LinkedHashMap<>();
            for (Player p : players) {
                grouped.computeIfAbsent(p.position, k -> new ArrayList<>()).add(p);
            }
            for (Map.Entry<Integer, List<Player>> e : grouped.entrySet()) {
                int pos = e.getKey();
                List<Player> ps = e.getValue();
                int[] center = pos == 0 ? new int[] { CELL_SIZE / 2, BOARD_PX - CELL_SIZE / 2 + 10 } : cellCenter(pos);
                int total = ps.size();
                for (int i = 0; i < total; i++) {
                    Player p = ps.get(i);
                    int ox = (total > 1) ? (i - total / 2) * 14 : 0;
                    int cx = center[0] + ox;
                    int cy = center[1];
                    // Shadow
                    g2.setColor(new Color(0, 0, 0, 80));
                    g2.fillOval(cx - 11, cy - 9, 22, 22);
                    // Token
                    g2.setColor(p.color);
                    g2.fillOval(cx - 11, cy - 11, 22, 22);
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawOval(cx - 11, cy - 11, 22, 22);
                    // Icon
                    g2.setFont(new Font("SansSerif", Font.BOLD, 11));
                    FontMetrics fm = g2.getFontMetrics();
                    int tw = fm.stringWidth(p.icon);
                    g2.drawString(p.icon, cx - tw / 2, cy + 4);
                }
            }
        }

        // Convert board number to pixel center
        int[] cellCenter(int num) {
            int[] px = cellPixel(num);
            return new int[] { px[0] + CELL_SIZE / 2, px[1] + CELL_SIZE / 2 };
        }

        // Cell number given grid row/col (row 0 = bottom)
        int cellNumber(int row, int col) {
            // row 0 = bottom row, numbers 1-10 (left to right if row even)
            int base = row * BOARD_CELLS;
            return row % 2 == 0 ? base + col + 1 : base + (BOARD_CELLS - col);
        }

        // Top-left pixel for a board number
        int[] cellPixel(int num) {
            int row = (num - 1) / BOARD_CELLS; // 0 = bottom
            int col;
            if (row % 2 == 0)
                col = (num - 1) % BOARD_CELLS;
            else
                col = BOARD_CELLS - 1 - (num - 1) % BOARD_CELLS;
            int px = col * CELL_SIZE;
            int py = (BOARD_CELLS - 1 - row) * CELL_SIZE;
            return new int[] { px, py };
        }
    }

    // ─── Dice Panel ────────────────────────────────────────────────────────────
    class DicePanel extends JPanel {
        int value = 1;

        DicePanel() {
            setOpaque(false);
            setPreferredSize(new Dimension(90, 90));
        }

        void setValue(int v) {
            value = v;
            repaint();
        }

        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int s = 80, ox = 5, oy = 5;
            // Body
            g2.setColor(new Color(0x1E2D4A));
            g2.fillRoundRect(ox, oy, s, s, 18, 18);
            g2.setColor(ACCENT);
            g2.setStroke(new BasicStroke(2));
            g2.drawRoundRect(ox, oy, s, s, 18, 18);
            // Dots
            drawDots(g2, value, ox + s / 2, oy + s / 2, s);
        }

        void drawDots(Graphics2D g2, int v, int cx, int cy, int s) {
            int r = 7;
            int sp = 20;
            int[][] positions = {
                    {},
                    { 0, 0 },
                    { -1, -1, 1, 1 },
                    { -1, -1, 0, 0, 1, 1 },
                    { -1, -1, 1, -1, -1, 1, 1, 1 },
                    { -1, -1, 1, -1, 0, 0, -1, 1, 1, 1 },
                    { -1, -1, 1, -1, -1, 0, 1, 0, -1, 1, 1, 1 }
            };
            int[] pos = positions[v];
            g2.setColor(GOLD);
            for (int i = 0; i < pos.length; i += 2) {
                int dx = pos[i] * sp, dy = pos[i + 1] * sp;
                g2.fillOval(cx + dx - r, cy + dy - r, r * 2, r * 2);
            }
        }
    }

    // ─── Style Helpers ─────────────────────────────────────────────────────────
    static JLabel styledLabel(String text, int size, int style, Color color) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(new Font("SansSerif", style, size));
        lbl.setForeground(color);
        return lbl;
    }

    static void styleButton(JButton btn, Color bg, Color fg) {
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFont(new Font("SansSerif", Font.BOLD, 14));
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setOpaque(true);
        btn.setBorder(BorderFactory.createEmptyBorder(12, 28, 12, 28));
        btn.setMaximumSize(new Dimension(240, 48));
    }

    static void styleTextField(JTextField field, Color accent, String icon) {
        field.setBackground(new Color(0x1A1A2E));
        field.setForeground(TEXT_PRIMARY);
        field.setCaretColor(TEXT_PRIMARY);
        field.setFont(new Font("SansSerif", Font.PLAIN, 13));
        field.setBorder(new CompoundBorder(
                new LineBorder(accent, 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
    }

    static void styleSpinner(JSpinner spinner) {
        spinner.setBackground(new Color(0x1A1A2E));
        spinner.setForeground(TEXT_PRIMARY);
        spinner.setFont(new Font("SansSerif", Font.BOLD, 14));
        spinner.setBorder(new LineBorder(ACCENT, 1, true));
        JComponent editor = spinner.getEditor();
        if (editor instanceof JSpinner.DefaultEditor) {
            JTextField tf = ((JSpinner.DefaultEditor) editor).getTextField();
            tf.setBackground(new Color(0x1A1A2E));
            tf.setForeground(TEXT_PRIMARY);
            tf.setHorizontalAlignment(SwingConstants.CENTER);
        }
    }
}
