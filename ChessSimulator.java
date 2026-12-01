import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * Core rules and validations for Chess (Engine).
 * Total independation from UI (Swing/JavaFX) and Network (WebSocket).
 */
public class ChessSimulator {

    public enum GameMode {
        SANDBOX, // Free Undo and Redo
        SOLO,    // Create room and waits for oponnent; engine ready
        ONLINE   // 1v1 Matcc by WebSocket; strict turns and consensual undo
    }

    //PieceColor for control of the possible moves and turns
    public enum PieceColor {
        WHITE,
        BLACK,
        NONE;

        public PieceColor opposite() {
            if (this == WHITE) return BLACK;
            if (this == BLACK) return WHITE;
            return NONE;
        }
    }

    //Tipes of pieces
    public enum PieceType {
        KING, QUEEN, ROOK, BISHOP, KNIGHT, PAWN, EMPTY
    }

    public record Position(int x, int y) {
        public boolean isValid(int rows, int cols) {
            return x >= 0 && x < rows && y >= 0 && y < cols;
        }
    }

    /**
     * Comando canônico trafegado entre App, UI e Rede (WebSocket).
     */
    public record MoveCommand(
            int initX,
            int initY,
            int finalX,
            int finalY,
            int moveNumber
    ) {}

    /**
     * Resposta estruturada da Engine para a UI e para a camada de Rede.
     */
    public record MoveResult(
            boolean success,
            String reason,
            MoveCommand appliedCommand,
            Piece capturedPiece
    ) {
        public static MoveResult ok(MoveCommand cmd, Piece captured) {
            return new MoveResult(true, "OK", cmd, captured);
        }

        public static MoveResult fail(String reason) {
            return new MoveResult(false, reason, null, null);
        }
    }

    @FunctionalInterface
    public interface MoveRule {
        boolean canMove(int delx, int dely, Piece piece, Board board, Position from, Position to);
    }

    public static class Piece {
        private final String name;
        private final char symbol;
        private final PieceColor color;
        private final PieceType type;
        private final MoveRule moveRule;
        private boolean hasMoved;

        public Piece(String name, char symbol, PieceColor color, PieceType type, MoveRule moveRule) {
            this.name = name;
            this.symbol = symbol;
            this.color = color;
            this.type = type;
            this.moveRule = moveRule; // Corrigido: antes não era atribuído
            this.hasMoved = false;
        }

        public static Piece empty() {
            return new Piece("Clear", ' ', PieceColor.NONE, PieceType.EMPTY, (dx, dy, p, b, f, t) -> false);
        }

        public boolean isEmpty() {
            return this.type == PieceType.EMPTY || this.color == PieceColor.NONE;
        }

        public boolean canMoveTo(int delx, int dely, Board board, Position from, Position to) {
            if (moveRule == null) return false;
            return moveRule.canMove(delx, dely, this, board, from, to);
        }

        public String getName() { return name; }
        public char getSymbol() { return symbol; }
        public PieceColor getColor() { return color; }
        public PieceType getType() { return type; }
        public boolean hasMoved() { return hasMoved; }
        public void setHasMoved(boolean hasMoved) { this.hasMoved = hasMoved; }
    }

    /**
     * Snapshot imutável de estado para suportar Undo/Redo e sincronização por contador.
     */
    private static class BoardSnapshot {
        final Piece[][] gridCopy;
        final PieceColor turn;
        final int moveCount;

        BoardSnapshot(Piece[][] grid, PieceColor turn, int moveCount) {
            this.gridCopy = new Piece[grid.length][grid[0].length];
            for (int i = 0; i < grid.length; i++) {
                System.arraycopy(grid[i], 0, this.gridCopy[i], 0, grid[i].length);
            }
            this.turn = turn;
            this.moveCount = moveCount;
        }
    }

    public static class Board {
        private final Piece[][] grid;
        private final int rows;
        private final int cols;
        private final String name;

        private GameMode mode;
        private PieceColor currentTurn;
        private int moveCount;

        private final Deque<BoardSnapshot> undoStack = new ArrayDeque<>();
        private final Deque<BoardSnapshot> redoStack = new ArrayDeque<>();

        public Board(String name, int rows, int cols, GameMode mode) {
            this.name = name;
            this.rows = rows;
            this.cols = cols;
            this.mode = Objects.requireNonNullElse(mode, GameMode.SANDBOX);
            this.grid = new Piece[rows][cols];
            clearBoard();
        }

        public void clearBoard() {
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < cols; j++) {
                    this.grid[i][j] = Piece.empty();
                }
            }
            this.currentTurn = PieceColor.WHITE;
            this.moveCount = 0;
            this.undoStack.clear();
            this.redoStack.clear();
        }

        public boolean isInBoard(int x, int y) {
            return x >= 0 && x < this.rows && y >= 0 && y < this.cols;
        }

        public Piece getPieceAt(int x, int y) {
            if (!isInBoard(x, y)) return Piece.empty();
            return this.grid[x][y];
        }

        public void placePiece(Piece piece, int row, int col) {
            if (!isInBoard(row, col)) {
                throw new IllegalArgumentException("Coordenada fora do tabuleiro: (" + row + "," + col + ")");
            }
            this.grid[row][col] = (piece == null) ? Piece.empty() : piece;
        }

        /**
         * Retorna todas as casas válidas para a peça na posição (x, y).
         * Usado pela UI para destacar movimentos possíveis ao clicar/selecionar.
         */
        public List<Position> getValidMoves(int x, int y) {
            if (!isInBoard(x, y)) return Collections.emptyList();
            Piece piece = getPieceAt(x, y);
            if (piece.isEmpty()) return Collections.emptyList();

            // Em modo ONLINE ou padrão, apenas peças do turno atual podem se mover
            if (piece.getColor() != currentTurn) {
                return Collections.emptyList();
            }

            List<Position> validTargets = new ArrayList<>();
            Position from = new Position(x, y);

            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    if (r == x && c == y) continue;
                    Position to = new Position(r, c);
                    if (isLegalMove(from, to)) {
                        validTargets.add(to);
                    }
                }
            }
            return validTargets;
        }

        /**
         * Validação central de movimento local.
         */
        public boolean isLegalMove(Position from, Position to) {
            if (!isInBoard(from.x(), from.y()) || !isInBoard(to.x(), to.y())) return false;
            if (from.equals(to)) return false;

            Piece moving = getPieceAt(from.x(), from.y());
            if (moving.isEmpty()) return false;
            if (moving.getColor() != currentTurn) return false;

            Piece target = getPieceAt(to.x(), to.y());
            if (!target.isEmpty() && target.getColor() == moving.getColor()) {
                return false; // Não captura peça da mesma cor
            }

            // Preserva o sinal de deslocamento (essencial para direção de peões)
            int delx = to.x() - from.x();
            int dely = to.y() - from.y();

            if (!moving.canMoveTo(delx, dely, this, from, to)) {
                return false;
            }

            // Verifica caminho livre para peças deslizantes (Torre, Bispo, Rainha)
            if (isSlidingPiece(moving.getType()) && !isPathClear(from, to)) {
                return false;
            }

            return true;
        }

        /**
         * Executa um movimento local e retorna um MoveResult pronto para UI e Rede.
         */
        public MoveResult movePiece(int initX, int initY, int finalX, int finalY) {
            Position from = new Position(initX, initY);
            Position to = new Position(finalX, finalY);

            if (!isInBoard(initX, initY) || !isInBoard(finalX, finalY)) {
                return MoveResult.fail("Coordenada fora dos limites do tabuleiro.");
            }

            Piece moving = getPieceAt(initX, initY);
            if (moving.isEmpty()) {
                return MoveResult.fail("Nenhuma peça na casa de origem.");
            }

            if (moving.getColor() != currentTurn) {
                return MoveResult.fail("Não é o turno de " + moving.getColor() + ".");
            }

            if (!isLegalMove(from, to)) {
                return MoveResult.fail("Movimento inválido para " + moving.getName() + ".");
            }

            // Salva snapshot antes de mutar o estado (para Undo)
            undoStack.push(new BoardSnapshot(this.grid, this.currentTurn, this.moveCount));
            redoStack.clear();

            Piece captured = getPieceAt(finalX, finalY);
            this.grid[finalX][finalY] = moving;
            this.grid[initX][initY] = Piece.empty();
            moving.setHasMoved(true);

            this.moveCount++;
            this.currentTurn = this.currentTurn.opposite();

            MoveCommand cmd = new MoveCommand(initX, initY, finalX, finalY, this.moveCount);
            return MoveResult.ok(cmd, captured);
        }

        /**
         * Aplica um comando vindo da Rede (WebSocket), respeitando a regra de maior contador.
         */
        public MoveResult applyRemoteMove(MoveCommand remoteCmd) {
            if (remoteCmd == null) {
                return MoveResult.fail("Comando remoto nulo.");
            }
            // Regra definida na arquitetura: pacote atrasado ou menor/igual ao contador atual é descartado
            if (remoteCmd.moveNumber() <= this.moveCount) {
                return MoveResult.fail("Estado remoto atrasado (recebido=" + remoteCmd.moveNumber()
                        + ", atual=" + this.moveCount + ").");
            }
            return movePiece(remoteCmd.initX(), remoteCmd.initY(), remoteCmd.finalX(), remoteCmd.finalY());
        }

        /**
         * Desfaz a última jogada.
         * No modo SANDBOX é livre; no modo ONLINE exige consentimento mútuo.
         */
        public boolean undo(boolean peerAgreed) {
            if (undoStack.isEmpty()) return false;
            if (this.mode == GameMode.ONLINE && !peerAgreed) {
                return false;
            }
            redoStack.push(new BoardSnapshot(this.grid, this.currentTurn, this.moveCount));
            restoreSnapshot(undoStack.pop());
            return true;
        }

        /**
         * Avança jogada desfeita (principalmente no modo SANDBOX).
         */
        public boolean redo() {
            if (redoStack.isEmpty()) return false;
            if (this.mode == GameMode.ONLINE) {
                return false; // No online, avanço livre não é permitido sem novo lance
            }
            undoStack.push(new BoardSnapshot(this.grid, this.currentTurn, this.moveCount));
            restoreSnapshot(redoStack.pop());
            return true;
        }

        private void restoreSnapshot(BoardSnapshot snap) {
            for (int i = 0; i < rows; i++) {
                System.arraycopy(snap.gridCopy[i], 0, this.grid[i], 0, cols);
            }
            this.currentTurn = snap.turn;
            this.moveCount = snap.moveCount;
        }

        private boolean isSlidingPiece(PieceType type) {
            return type == PieceType.ROOK || type == PieceType.BISHOP || type == PieceType.QUEEN;
        }

        private boolean isPathClear(Position from, Position to) {
            int stepX = Integer.compare(to.x(), from.x());
            int stepY = Integer.compare(to.y(), from.y());

            int currX = from.x() + stepX;
            int currY = from.y() + stepY;

            while (currX != to.x() || currY != to.y()) {
                if (!getPieceAt(currX, currY).isEmpty()) {
                    return false;
                }
                currX += stepX;
                currY += stepY;
            }
            return true;
        }

        // Getters para UI, App e Rede
        public int getRows() { return rows; }
        public int getCols() { return cols; }
        public String getName() { return name; }
        public GameMode getMode() { return mode; }
        public void setMode(GameMode mode) { this.mode = mode; }
        public PieceColor getCurrentTurn() { return currentTurn; }
        public int getMoveCount() { return moveCount; }
    }

    /**
     * Fábrica simples de tabuleiro padrão 8x8 para facilitar a inicialização pela App.
     */
    public static Board createStandardBoard(GameMode mode) {
        Board board = new Board("Standard Chess", 8, 8, mode);

        MoveRule rookRule = (dx, dy, p, b, f, t) -> (dx == 0 && dy != 0) || (dy == 0 && dx != 0);
        MoveRule bishopRule = (dx, dy, p, b, f, t) -> Math.abs(dx) == Math.abs(dy) && dx != 0;
        MoveRule queenRule = (dx, dy, p, b, f, t) -> rookRule.canMove(dx, dy, p, b, f, t) || bishopRule.canMove(dx, dy, p, b, f, t);
        MoveRule knightRule = (dx, dy, p, b, f, t) -> (Math.abs(dx) == 2 && Math.abs(dy) == 1) || (Math.abs(dx) == 1 && Math.abs(dy) == 2);
        MoveRule kingRule = (dx, dy, p, b, f, t) -> Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && (dx != 0 || dy != 0);

        // Brancas na linha 7 (embaixo na visão do Host) andando para cima (dx < 0)
        MoveRule whitePawnRule = (dx, dy, p, b, f, t) -> {
            Piece target = b.getPieceAt(t.x(), t.y());
            if (dy == 0 && target.isEmpty()) {
                if (dx == -1) return true;
                if (dx == -2 && !p.hasMoved() && b.getPieceAt(f.x() - 1, f.y()).isEmpty()) return true;
            }
            return Math.abs(dy) == 1 && dx == -1 && !target.isEmpty() && target.getColor() == PieceColor.BLACK;
        };

        // Pretas na linha 0 (em cima na visão do Host) andando para baixo (dx > 0)
        MoveRule blackPawnRule = (dx, dy, p, b, f, t) -> {
            Piece target = b.getPieceAt(t.x(), t.y());
            if (dy == 0 && target.isEmpty()) {
                if (dx == 1) return true;
                if (dx == 2 && !p.hasMoved() && b.getPieceAt(f.x() + 1, f.y()).isEmpty()) return true;
            }
            return Math.abs(dy) == 1 && dx == 1 && !target.isEmpty() && target.getColor() == PieceColor.WHITE;
        };

        // Posiciona Pretas (linhas 0 e 1)
        board.placePiece(new Piece("Rook", 'r', PieceColor.BLACK, PieceType.ROOK, rookRule), 0, 0);
        board.placePiece(new Piece("Knight", 'n', PieceColor.BLACK, PieceType.KNIGHT, knightRule), 0, 1);
        board.placePiece(new Piece("Bishop", 'b', PieceColor.BLACK, PieceType.BISHOP, bishopRule), 0, 2);
        board.placePiece(new Piece("Queen", 'q', PieceColor.BLACK, PieceType.QUEEN, queenRule), 0, 3);
        board.placePiece(new Piece("King", 'k', PieceColor.BLACK, PieceType.KING, kingRule), 0, 4);
        board.placePiece(new Piece("Bishop", 'b', PieceColor.BLACK, PieceType.BISHOP, bishopRule), 0, 5);
        board.placePiece(new Piece("Knight", 'n', PieceColor.BLACK, PieceType.KNIGHT, knightRule), 0, 6);
        board.placePiece(new Piece("Rook", 'r', PieceColor.BLACK, PieceType.ROOK, rookRule), 0, 7);
        for (int col = 0; col < 8; col++) {
            board.placePiece(new Piece("Pawn", 'p', PieceColor.BLACK, PieceType.PAWN, blackPawnRule), 1, col);
        }

        // Posiciona Brancas (linhas 6 e 7)
        for (int col = 0; col < 8; col++) {
            board.placePiece(new Piece("Pawn", 'P', PieceColor.WHITE, PieceType.PAWN, whitePawnRule), 6, col);
        }
        board.placePiece(new Piece("Rook", 'R', PieceColor.WHITE, PieceType.ROOK, rookRule), 7, 0);
        board.placePiece(new Piece("Knight", 'N', PieceColor.WHITE, PieceType.KNIGHT, knightRule), 7, 1);
        board.placePiece(new Piece("Bishop", 'B', PieceColor.WHITE, PieceType.BISHOP, bishopRule), 7, 2);
        board.placePiece(new Piece("Queen", 'Q', PieceColor.WHITE, PieceType.QUEEN, queenRule), 7, 3);
        board.placePiece(new Piece("King", 'K', PieceColor.WHITE, PieceType.KING, kingRule), 7, 4);
        board.placePiece(new Piece("Bishop", 'B', PieceColor.WHITE, PieceType.BISHOP, bishopRule), 7, 5);
        board.placePiece(new Piece("Knight", 'N', PieceColor.WHITE, PieceType.KNIGHT, knightRule), 7, 6);
        board.placePiece(new Piece("Rook", 'R', PieceColor.WHITE, PieceType.ROOK, rookRule), 7, 7);

        return board;
    }
}