import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Camada de Interface Desktop (Windows / Swing).
 * Cuida de telas (Menu, Configs, Tabuleiro), hitboxes/hover, espelhamento visual,
 * animacoes de deslize e taxa de atualizacao. Nao contem regras de xadrez.
 */
public class UI {

    public static final String GITHUB_URL = "https://github.com/Diogo2424162";
    public static final String LINKEDIN_URL = "https://www.linkedin.com/in/diogo-barros-406649441/";

    public interface UIListener {
        void onCreateRoomRequested();
        void onUndoRequested();
        void onRedoRequested();
        void onRestartRequested();
        void onMoveAttempt(int initX, int initY, int finalX, int finalY);
        void onSettingsChanged(int refreshRateHz, int width, int height, String serverRegion);
    }

    private final UIListener listener;
    private final JFrame frame;
    private final CardLayout cardLayout;
    private final JPanel rootPanel;

    private final BoardCanvas boardCanvas;
    private final JLabel statusLabel;
    private final JLabel roomCodeLabel;
    private final JLabel connStatsLabel;

    private int refreshRateHz = 60;
    private int windowWidth = 1024;
    private int windowHeight = 720;
    private String serverRegion = "Auto (Default)";

    private Timer renderTimer;
    private boolean flipBoardForBlack = false;

    private static final String SCREEN_MENU = "MENU";
    private static final String SCREEN_GAME = "GAME";

    public UI(UIListener listener) {
        this.listener = Objects.requireNonNull(listener, "UIListener nao pode ser nulo.");

        this.frame = new JFrame("Chess Simulator");
        this.frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        this.frame.setMinimumSize(new Dimension(760, 540));
        this.frame.setSize(windowWidth, windowHeight);
        this.frame.setLocationRelativeTo(null);

        this.cardLayout = new CardLayout();
        this.rootPanel = new JPanel(cardLayout);
        this.rootPanel.setBackground(new Color(18, 20, 26));

        this.statusLabel = new JLabel("Modo Sandbox", SwingConstants.LEFT);
        this.roomCodeLabel = new JLabel("Sala: Offline", SwingConstants.CENTER);
        this.connStatsLabel = new JLabel("FPS alvo: 60Hz | Ping: -", SwingConstants.RIGHT);
        this.boardCanvas = new BoardCanvas();

        rootPanel.add(buildMainMenuScreen(), SCREEN_MENU);
        rootPanel.add(buildGameScreen(), SCREEN_GAME);

        frame.setContentPane(rootPanel);
        setupRenderLoop();
        cardLayout.show(rootPanel, SCREEN_MENU);
    }

    public void showWindow() {
        SwingUtilities.invokeLater(() -> frame.setVisible(true));
    }

    public void showMainMenu() {
        SwingUtilities.invokeLater(() -> cardLayout.show(rootPanel, SCREEN_MENU));
    }

    public void showGameScreen(ChessSimulator.Board board, String roomCode, boolean flipBoardForBlack) {
        this.flipBoardForBlack = flipBoardForBlack;
        SwingUtilities.invokeLater(() -> {
            roomCodeLabel.setText(roomCode != null && !roomCode.isBlank() ? "Sala: " + roomCode : "Modo: Sandbox / Local");
            boardCanvas.setBoard(board, flipBoardForBlack);
            updateStatusFromBoard(board);
            cardLayout.show(rootPanel, SCREEN_GAME);
            frame.requestFocusInWindow();
        });
    }

    public void refreshBoard(ChessSimulator.Board board, ChessSimulator.MoveCommand animatedMove) {
        SwingUtilities.invokeLater(() -> {
            boardCanvas.setBoard(board, flipBoardForBlack);
            if (animatedMove != null) {
                boardCanvas.startSlideAnimation(animatedMove);
            }
            updateStatusFromBoard(board);
        });
    }

    public void setConnectionInfo(String modeText, String roomCode, String statsText, boolean flipForBlack) {
        this.flipBoardForBlack = flipForBlack;
        SwingUtilities.invokeLater(() -> {
            if (modeText != null) statusLabel.setText(modeText);
            if (roomCode != null) roomCodeLabel.setText(roomCode);
            if (statsText != null) connStatsLabel.setText(statsText);
            boardCanvas.setFlipBoard(flipForBlack);
        });
    }

    public void showError(String title, String message) {
        SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(frame, message, title, JOptionPane.WARNING_MESSAGE));
    }

    public boolean askUndoConsent() {
        final boolean[] agreed = {false};
        try {
            SwingUtilities.invokeAndWait(() -> {
                int opt = JOptionPane.showConfirmDialog(
                        frame,
                        "O outro jogador solicitou desfazer a ultima jogada. Aceitar?",
                        "Solicitacao de Undo",
                        JOptionPane.YES_NO_OPTION
                );
                agreed[0] = (opt == JOptionPane.YES_OPTION);
            });
        } catch (Exception ignored) {
            return false;
        }
        return agreed[0];
    }

    private void updateStatusFromBoard(ChessSimulator.Board board) {
        if (board == null) return;
        statusLabel.setText("Modo: " + board.getMode()
                + " | Turno: " + board.getCurrentTurn()
                + " | Lance #" + board.getMoveCount());
    }

    private void setupRenderLoop() {
        int delayMs = Math.max(1, 1000 / Math.max(1, refreshRateHz));
        if (renderTimer != null) {
            renderTimer.stop();
        }
        renderTimer = new Timer(delayMs, e -> {
            if (frame.isActive() || frame.isFocused()) {
                boardCanvas.tickAnimation();
                boardCanvas.repaint();
            }
        });
        renderTimer.start();
        connStatsLabel.setText("Taxa: " + refreshRateHz + "Hz | Servidor: " + serverRegion);
    }

    private JPanel buildMainMenuScreen() {
        JPanel menu = new JPanel(new BorderLayout());
        menu.setBackground(new Color(18, 20, 26));
        menu.setBorder(BorderFactory.createEmptyBorder(28, 32, 24, 32));

        // Centro: Logo + 2 botoes principais
        JPanel centerBox = new JPanel();
        centerBox.setOpaque(false);
        centerBox.setLayout(new BoxLayout(centerBox, BoxLayout.Y_AXIS));

        JLabel logoLabel = new JLabel("CHESS SIMULATOR", SwingConstants.CENTER);
        logoLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        logoLabel.setFont(new Font("Segoe UI", Font.BOLD, 38));
        logoLabel.setForeground(new Color(238, 241, 246));

        JLabel subtitleLabel = new JLabel("Sandbox Offline & Salas Online", SwingConstants.CENTER);
        subtitleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        subtitleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        subtitleLabel.setForeground(new Color(152, 162, 179));

        JButton createRoomBtn = createStyledButton("Criar Sala", new Color(46, 125, 246));
        createRoomBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        createRoomBtn.addActionListener(e -> {
            if (listener != null) listener.onCreateRoomRequested();
        });

        JButton configsBtn = createStyledButton("Configs", new Color(52, 58, 70));
        configsBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        configsBtn.addActionListener(e -> openSettingsDialog());

        centerBox.add(Box.createVerticalGlue());
        centerBox.add(logoLabel);
        centerBox.add(Box.createVerticalStrut(6));
        centerBox.add(subtitleLabel);
        centerBox.add(Box.createVerticalStrut(36));
        centerBox.add(createRoomBtn);
        centerBox.add(Box.createVerticalStrut(14));
        centerBox.add(configsBtn);
        centerBox.add(Box.createVerticalGlue());

        // Inferior esquerdo: GitHub e LinkedIn
        JPanel bottomLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        bottomLeft.setOpaque(false);

        JButton githubBtn = createCompactLinkButton("GitHub");
        githubBtn.addActionListener(e -> openExternalUrl(GITHUB_URL));

        JButton linkedinBtn = createCompactLinkButton("LinkedIn");
        linkedinBtn.addActionListener(e -> openExternalUrl(LINKEDIN_URL));

        bottomLeft.add(githubBtn);
        bottomLeft.add(linkedinBtn);

        JPanel bottomBar = new JPanel(new BorderLayout());
        bottomBar.setOpaque(false);
        bottomBar.add(bottomLeft, BorderLayout.WEST);

        menu.add(centerBox, BorderLayout.CENTER);
        menu.add(bottomBar, BorderLayout.SOUTH);
        return menu;
    }

    private JPanel buildGameScreen() {
        JPanel gamePanel = new JPanel(new BorderLayout(12, 12));
        gamePanel.setBackground(new Color(18, 20, 26));
        gamePanel.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        // Barra superior: status, codigo da sala e estatisticas
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setOpaque(false);
        statusLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        statusLabel.setForeground(new Color(230, 235, 242));

        roomCodeLabel.setFont(new Font("Consolas", Font.BOLD, 13));
        roomCodeLabel.setForeground(new Color(110, 175, 255));

        connStatsLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        connStatsLabel.setForeground(new Color(152, 162, 179));

        topBar.add(statusLabel, BorderLayout.WEST);
        topBar.add(roomCodeLabel, BorderLayout.CENTER);
        topBar.add(connStatsLabel, BorderLayout.EAST);

        // Barra inferior: acoes de partida e configs
        JPanel controlsBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        controlsBar.setOpaque(false);

        JButton undoBtn = createCompactLinkButton("Desfazer");
        undoBtn.addActionListener(e -> {
            if (listener != null) listener.onUndoRequested();
        });

        JButton redoBtn = createCompactLinkButton("Avancar");
        redoBtn.addActionListener(e -> {
            if (listener != null) listener.onRedoRequested();
        });

        JButton restartBtn = createCompactLinkButton("Reiniciar");
        restartBtn.addActionListener(e -> {
            if (listener != null) listener.onRestartRequested();
        });

        JButton cfgBtn = createCompactLinkButton("Configs");
        cfgBtn.addActionListener(e -> openSettingsDialog());

        JButton menuBtn = createCompactLinkButton("Menu");
        menuBtn.addActionListener(e -> showMainMenu());

        controlsBar.add(undoBtn);
        controlsBar.add(redoBtn);
        controlsBar.add(restartBtn);
        controlsBar.add(cfgBtn);
        controlsBar.add(menuBtn);

        gamePanel.add(topBar, BorderLayout.NORTH);
        gamePanel.add(boardCanvas, BorderLayout.CENTER);
        gamePanel.add(controlsBar, BorderLayout.SOUTH);
        return gamePanel;
    }

    private void openSettingsDialog() {
        JDialog dialog = new JDialog(frame, "Configuracoes", true);
        dialog.setSize(380, 250);
        dialog.setLocationRelativeTo(frame);
        dialog.setLayout(new BorderLayout(12, 12));

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(BorderFactory.createEmptyBorder(16, 20, 8, 20));

        Integer[] rates = {30, 60, 120, 144, 240};
        JComboBox<Integer> rateCombo = new JComboBox<>(rates);
        rateCombo.setSelectedItem(refreshRateHz);

        String[] resolutions = {"1024x720", "1280x720", "1600x900"};
        JComboBox<String> resCombo = new JComboBox<>(resolutions);
        resCombo.setSelectedItem(windowWidth + "x" + windowHeight);

        String[] servers = {"Auto (Default)", "BR-South (Futuro)", "US-East (Futuro)", "EU-Central (Futuro)"};
        JComboBox<String> serverCombo = new JComboBox<>(servers);
        serverCombo.setSelectedItem(serverRegion);

        form.add(labeledRow("Taxa de Atualizacao (Hz):", rateCombo));
        form.add(Box.createVerticalStrut(10));
        form.add(labeledRow("Resolucao:", resCombo));
        form.add(Box.createVerticalStrut(10));
        form.add(labeledRow("Servidor:", serverCombo));

        JButton saveBtn = createCompactLinkButton("Aplicar");
        saveBtn.addActionListener(e -> {
            int chosenRate = (Integer) rateCombo.getSelectedItem();
            String chosenRes = (String) resCombo.getSelectedItem();
            String chosenServer = (String) serverCombo.getSelectedItem();

            int w = windowWidth;
            int h = windowHeight;
            if (chosenRes != null && chosenRes.contains("x")) {
                String[] parts = chosenRes.split("x");
                w = Integer.parseInt(parts[0]);
                h = Integer.parseInt(parts[1]);
            }

            this.refreshRateHz = chosenRate;
            this.windowWidth = w;
            this.windowHeight = h;
            this.serverRegion = chosenServer;

            frame.setSize(windowWidth, windowHeight);
            setupRenderLoop();
            boardCanvas.recalculateHitboxes();
            boardCanvas.repaint();

            if (listener != null) {
                listener.onSettingsChanged(refreshRateHz, windowWidth, windowHeight, serverRegion);
            }
            dialog.dispose();
        });

        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        south.add(saveBtn);

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(south, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private JPanel labeledRow(String labelText, JComponent input) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        JLabel lbl = new JLabel(labelText);
        lbl.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        row.add(lbl, BorderLayout.WEST);
        row.add(input, BorderLayout.EAST);
        return row;
    }

    private JButton createStyledButton(String text, Color baseColor) {
        JButton btn = new JButton(text) {
            private float hoverProgress = 0f;

            {
                setFocusPainted(false);
                setBorderPainted(false);
                setContentAreaFilled(false);
                setForeground(Color.WHITE);
                setFont(new Font("Segoe UI", Font.BOLD, 16));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setPreferredSize(new Dimension(240, 48));
                setMaximumSize(new Dimension(240, 48));

                Timer hoverTimer = new Timer(16, ev -> {
                    boolean hovered = getModel().isRollover();
                    float target = hovered ? 1f : 0f;
                    hoverProgress += (target - hoverProgress) * 0.28f;
                    repaint();
                });
                hoverTimer.start();
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                Color hoverTint = baseColor.brighter();
                int r = (int) (baseColor.getRed() + (hoverTint.getRed() - baseColor.getRed()) * hoverProgress);
                int gr = (int) (baseColor.getGreen() + (hoverTint.getGreen() - baseColor.getGreen()) * hoverProgress);
                int b = (int) (baseColor.getBlue() + (hoverTint.getBlue() - baseColor.getBlue()) * hoverProgress);

                g2.setColor(new Color(r, gr, b));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));

                g2.setColor(getForeground());
                g2.setFont(getFont());
                var fm = g2.getFontMetrics();
                int tx = (getWidth() - fm.stringWidth(getText())) / 2;
                int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(getText(), tx, ty);
                g2.dispose();
            }
        };
        return btn;
    }

    private JButton createCompactLinkButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        btn.setForeground(new Color(220, 226, 235));
        btn.setBackground(new Color(34, 39, 49));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                btn.setBackground(new Color(50, 58, 72));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                btn.setBackground(new Color(34, 39, 49));
            }
        });
        return btn;
    }

    private void openExternalUrl(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            } else {
                showError("Navegador indisponivel", "Acesse manualmente: " + url);
            }
        } catch (Exception ex) {
            showError("Erro ao abrir link", "Nao foi possivel abrir: " + url);
        }
    }

    /**
     * Canvas do tabuleiro 8x8 com:
     * - Calculo de aspect ratio (maior quadrado possivel sem distorcao)
     * - Hitboxes por casa com tag (x, y)
     * - Espelhamento visual para as Pretas jogarem baixo -> cima
     * - Destaque de movimentos possiveis e animacao de deslize
     */
    private class BoardCanvas extends JPanel {
        private ChessSimulator.Board board;
        private boolean flipped;

        private final Rectangle[][] hitboxes = new Rectangle[8][8];
        private int boardOriginX;
        private int boardOriginY;
        private int boardSize;
        private int cellSize;

        private ChessSimulator.Position selectedLogicalPos = null;
        private final Set<ChessSimulator.Position> highlightedTargets = new HashSet<>();
        private ChessSimulator.Position hoveredLogicalPos = null;

        // Estado simples de animacao de deslize
        private boolean animating = false;
        private float animProgress = 0f;
        private char animatedSymbol = ' ';
        private ChessSimulator.PieceColor animatedColor = ChessSimulator.PieceColor.NONE;
        private Point animStartPx;
        private Point animEndPx;

        BoardCanvas() {
            setOpaque(false);

            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    recalculateHitboxes();
                }
            });

            MouseAdapter mouseHandler = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    if (!frame.isActive() || !frame.isFocused()) return;
                    hoveredLogicalPos = findLogicalSquareAt(e.getPoint());
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    if (!frame.isActive() || !frame.isFocused() || board == null) return;
                    if (!SwingUtilities.isLeftMouseButton(e)) return;

                    ChessSimulator.Position clickedLogical = findLogicalSquareAt(e.getPoint());
                    if (clickedLogical == null) {
                        clearSelection();
                        return;
                    }

                    // Se ja ha uma peca selecionada e clicou numa casa destacada -> tenta mover
                    if (selectedLogicalPos != null && highlightedTargets.contains(clickedLogical)) {
                        int fromX = selectedLogicalPos.x();
                        int fromY = selectedLogicalPos.y();
                        int toX = clickedLogical.x();
                        int toY = clickedLogical.y();
                        clearSelection();
                        if (listener != null) {
                            listener.onMoveAttempt(fromX, fromY, toX, toY);
                        }
                        return;
                    }

                    // Se clicou na mesma peca selecionada ou em outra peca -> recalcula
                    selectSquare(clickedLogical);
                }
            };

            addMouseListener(mouseHandler);
            addMouseMotionListener(mouseHandler);
        }

        void setBoard(ChessSimulator.Board board, boolean flipped) {
            this.board = board;
            this.flipped = flipped;
            clearSelection();
            recalculateHitboxes();
            repaint();
        }

        void setFlipBoard(boolean flipped) {
            this.flipped = flipped;
            clearSelection();
            recalculateHitboxes();
            repaint();
        }

        void clearSelection() {
            this.selectedLogicalPos = null;
            this.highlightedTargets.clear();
        }

        private void selectSquare(ChessSimulator.Position logicalPos) {
            if (board == null) return;
            ChessSimulator.Piece piece = board.getPieceAt(logicalPos.x(), logicalPos.y());
            if (piece.isEmpty() || piece.getColor() != board.getCurrentTurn()) {
                clearSelection();
                return;
            }
            this.selectedLogicalPos = logicalPos;
            this.highlightedTargets.clear();
            List<ChessSimulator.Position> moves = board.getValidMoves(logicalPos.x(), logicalPos.y());
            if (moves != null) {
                highlightedTargets.addAll(moves);
            }
        }

        void startSlideAnimation(ChessSimulator.MoveCommand cmd) {
            if (cmd == null) return;
            ChessSimulator.Piece moved = board != null
                    ? board.getPieceAt(cmd.finalX(), cmd.finalY())
                    : ChessSimulator.Piece.empty();
            if (moved.isEmpty()) return;

            Rectangle startRect = getHitboxForLogical(cmd.initX(), cmd.initY());
            Rectangle endRect = getHitboxForLogical(cmd.finalX(), cmd.finalY());
            if (startRect == null || endRect == null) return;

            this.animStartPx = new Point(startRect.x, startRect.y);
            this.animEndPx = new Point(endRect.x, endRect.y);
            this.animatedSymbol = moved.getSymbol();
            this.animatedColor = moved.getColor();
            this.animProgress = 0f;
            this.animating = true;
        }

        void tickAnimation() {
            if (!animating) return;
            animProgress += 0.16f;
            if (animProgress >= 1f) {
                animProgress = 1f;
                animating = false;
            }
        }

        void recalculateHitboxes() {
            int availW = Math.max(160, getWidth() - 16);
            int availH = Math.max(160, getHeight() - 16);

            // Mantem proporcao 1:1 (quadrado perfeito) no maior tamanho possivel
            this.boardSize = Math.min(availW, availH);
            this.cellSize = Math.max(1, boardSize / 8);
            this.boardSize = this.cellSize * 8;

            this.boardOriginX = (getWidth() - boardSize) / 2;
            this.boardOriginY = (getHeight() - boardSize) / 2;

            for (int vx = 0; vx < 8; vx++) {
                for (int vy = 0; vy < 8; vy++) {
                    int px = boardOriginX + vy * cellSize;
                    int py = boardOriginY + vx * cellSize;
                    hitboxes[vx][vy] = new Rectangle(px, py, cellSize, cellSize);
                }
            }
        }

        /**
         * Converte coordenada logica (0..7) em hitbox visual na tela,
         * aplicando espelhamento quando flipped == true (Pretas jogam baixo -> cima).
         */
        private Rectangle getHitboxForLogical(int lx, int ly) {
            int vx = flipped ? (7 - lx) : lx;
            int vy = flipped ? (7 - ly) : ly;
            if (vx < 0 || vx >= 8 || vy < 0 || vy >= 8) return null;
            return hitboxes[vx][vy];
        }

        /**
         * Valida hitboxes e converte ponto do mouse em coordenada logica do tabuleiro.
         */
        private ChessSimulator.Position findLogicalSquareAt(Point pt) {
            for (int vx = 0; vx < 8; vx++) {
                for (int vy = 0; vy < 8; vy++) {
                    Rectangle box = hitboxes[vx][vy];
                    if (box != null && box.contains(pt)) {
                        int lx = flipped ? (7 - vx) : vx;
                        int ly = flipped ? (7 - vy) : vy;
                        return new ChessSimulator.Position(lx, ly);
                    }
                }
            }
            return null;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (hitboxes[0][0] == null) {
                recalculateHitboxes();
            }

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Color lightSquare = new Color(235, 236, 208);
            Color darkSquare = new Color(119, 149, 86);

            for (int vx = 0; vx < 8; vx++) {
                for (int vy = 0; vy < 8; vy++) {
                    Rectangle box = hitboxes[vx][vy];
                    boolean isLight = ((vx + vy) % 2 == 0);
                    g2.setColor(isLight ? lightSquare : darkSquare);
                    g2.fillRect(box.x, box.y, box.width, box.height);

                    int lx = flipped ? (7 - vx) : vx;
                    int ly = flipped ? (7 - vy) : vy;
                    ChessSimulator.Position logicalPos = new ChessSimulator.Position(lx, ly);

                    // Hover visual
                    if (logicalPos.equals(hoveredLogicalPos)) {
                        g2.setColor(new Color(255, 255, 255, 45));
                        g2.fillRect(box.x, box.y, box.width, box.height);
                    }

                    // Peca selecionada
                    if (logicalPos.equals(selectedLogicalPos)) {
                        g2.setColor(new Color(246, 246, 105, 130));
                        g2.fillRect(box.x, box.y, box.width, box.height);
                    }

                    // Desenha peca do board (exceto a que esta deslizando no destino durante animacao)
                    if (board != null) {
                        PieceToDraw pDraw = getPieceToDraw(lx, ly);
                        if (pDraw != null) {
                            drawPieceGlyph(g2, box, pDraw.symbol, pDraw.color);
                        }
                    }

                    // Destaque de movimentos possiveis
                    if (highlightedTargets.contains(logicalPos)) {
                        g2.setColor(new Color(30, 30, 30, 110));
                        int dotSize = Math.max(10, cellSize / 4);
                        int dx = box.x + (box.width - dotSize) / 2;
                        int dy = box.y + (box.height - dotSize) / 2;
                        g2.fillOval(dx, dy, dotSize, dotSize);
                    }
                }
            }

            // Desenha peca animando por cima
            if (animating && animStartPx != null && animEndPx != null) {
                float t = 1f - (float) Math.pow(1f - animProgress, 3);
                int curX = Math.round(animStartPx.x + (animEndPx.x - animStartPx.x) * t);
                int curY = Math.round(animStartPx.y + (animEndPx.y - animStartPx.y) * t);
                Rectangle animBox = new Rectangle(curX, curY, cellSize, cellSize);
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.95f));
                drawPieceGlyph(g2, animBox, animatedSymbol, animatedColor);
            }

            // Borda do tabuleiro
            g2.setColor(new Color(45, 50, 60));
            g2.setStroke(new BasicStroke(2f));
            g2.drawRect(boardOriginX, boardOriginY, boardSize, boardSize);

            g2.dispose();
        }

        private record PieceToDraw(char symbol, ChessSimulator.PieceColor color) {}

        private PieceToDraw getPieceToDraw(int lx, int ly) {
            if (animating && animEndPx != null) {
                Rectangle endBox = getHitboxForLogical(lx, ly);
                if (endBox != null && endBox.x == animEndPx.x && endBox.y == animEndPx.y) {
                    return null;
                }
            }
            ChessSimulator.Piece p = board.getPieceAt(lx, ly);
            if (p == null || p.isEmpty()) return null;
            return new PieceToDraw(p.getSymbol(), p.getColor());
        }

        private void drawPieceGlyph(Graphics2D g2, Rectangle box, char symbol, ChessSimulator.PieceColor color) {
            int fontSize = Math.max(14, (int) (cellSize * 0.56f));
            g2.setFont(new Font("Segoe UI", Font.BOLD, fontSize));

            String text = String.valueOf(symbol);
            var fm = g2.getFontMetrics();
            int tx = box.x + (box.width - fm.stringWidth(text)) / 2;
            int ty = box.y + (box.height - fm.getHeight()) / 2 + fm.getAscent();

            // Contorno para legibilidade em casas claras e escuras
            g2.setColor(color == ChessSimulator.PieceColor.WHITE ? new Color(25, 25, 25) : new Color(245, 245, 245));
            g2.drawString(text, tx - 1, ty);
            g2.drawString(text, tx + 1, ty);
            g2.drawString(text, tx, ty - 1);
            g2.drawString(text, tx, ty + 1);

            g2.setColor(color == ChessSimulator.PieceColor.WHITE ? Color.WHITE : new Color(28, 28, 32));
            g2.drawString(text, tx, ty);
        }
    }
}