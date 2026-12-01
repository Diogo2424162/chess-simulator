import javax.swing.SwingUtilities;

/**
 * Ponto de entrada e orquestrador da aplicacao (modo offline/local enquanto Network.java nao existe).
 * Conecta a UI ao estado/engine do ChessSimulator sem embutir regras de xadrez ou codigo grafico aqui.
 */
public class App implements UI.UIListener {

    private ChessSimulator.Board board;
    private UI ui;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            App app = new App();
            app.start();
        });
    }

    public void start() {
        this.board = ChessSimulator.createStandardBoard(ChessSimulator.GameMode.SANDBOX);
        this.ui = new UI(this);
        this.ui.showWindow();
    }

    @Override
    public void onCreateRoomRequested() {
        // Sem Network.java ainda: simula falha ao criar sala publica e faz fallback direto para Sandbox
        this.board = ChessSimulator.createStandardBoard(ChessSimulator.GameMode.SANDBOX);
        ui.showError(
                "Sala indisponivel (MVP Offline)",
                "Nao foi possivel criar uma sala publica no momento (Network.java ainda nao integrado). Iniciando no modo Sandbox."
        );
        ui.showGameScreen(this.board, null, false);
    }

    @Override
    public void onUndoRequested() {
        if (board == null) return;
        // No modo SANDBOX, desfazer e livre (peerAgreed = true)
        boolean undone = board.undo(true);
        if (undone) {
            ui.refreshBoard(board, null);
        }
    }

    @Override
    public void onRedoRequested() {
        if (board == null) return;
        boolean redone = board.redo();
        if (redone) {
            ui.refreshBoard(board, null);
        }
    }

    @Override
    public void onRestartRequested() {
        ChessSimulator.GameMode currentMode = (board != null)
                ? board.getMode()
                : ChessSimulator.GameMode.SANDBOX;
        this.board = ChessSimulator.createStandardBoard(currentMode);
        ui.refreshBoard(board, null);
    }

    @Override
    public void onMoveAttempt(int initX, int initY, int finalX, int finalY) {
        if (board == null) return;
        ChessSimulator.MoveResult result = board.movePiece(initX, initY, finalX, finalY);
        if (result.success()) {
            ui.refreshBoard(board, result.appliedCommand());
        } else {
            ui.refreshBoard(board, null);
        }
    }

    @Override
    public void onSettingsChanged(int refreshRateHz, int width, int height, String serverRegion) {
        // Quando Network.java entrar, o serverRegion podera ser repassado para o cliente de rede
        if (board != null) {
            ui.setConnectionInfo(
                    "Modo: " + board.getMode() + " | Turno: " + board.getCurrentTurn() + " | Lance #" + board.getMoveCount(),
                    null,
                    "Taxa: " + refreshRateHz + "Hz | Servidor: " + serverRegion,
                    false
            );
        }
    }
}