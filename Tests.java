public class Tests {
    public void main(String[] args){
        /*
        * Auxiliary file for running tests outside the main application.
        * To execute a test, simply change its boolean flag
        * in the declaration block below.
        */

        boolean 
        test1 = false,
        test2 = false,
        test3 = true;

        //importing intern classes from ChessSimulator:
        ChessSimulator sim = new ChessSimulator();
        
        /* test 1 ======================= test for isInBoard ======================
        //create basic ticktac toe board to test piece creation an placement:*/
        if(test1){
            ChessSimulator.Board tictactoe = sim.new Board("tictactoe", 3, 3);
            tictactoe.printBoard_pname(false);
            //test for isInBoard: 
            for(int i = -2; i <  4; i++){
                for(int j = -2; j < 4; j++){
                    System.out.printf("\n "+i+"| "+j+": "+tictactoe.isInBoard(i, j));
                }
            }
        }


        /*  test 2================ test for piece placing: =========================
        creating pieces:*/
        //create basic ticktac toe board to test piece creation an placement:
        if(test2){
            ChessSimulator.Board tictactoe = sim.new Board("tictactoe", 3, 3);
            tictactoe.printBoard_pname(false);

            
            ChessSimulator.Piece player1 = sim.new Piece("player_1", 'X');
            

            ChessSimulator.Piece player2 = sim.new Piece("player_2", 'G');

            System.out.print("\nPlacing player 2 in row 2 colum 2: ");
            tictactoe.placePiece(player2, 2, 2, false);

            System.out.printf("\nPlacing player 2 in row 0 colum 0: ");
            tictactoe.placePiece(player2, 0, 0, false);

            System.out.print("\nTesting integration with .inBoard method:\n");
            for(int i = -2; i <  4; i++){
                for(int j = -2; j < 4; j++){
                    tictactoe.placePiece(player1, i, j, false);
                }
            }
            System.out.print("\nBoard Result:");
            tictactoe.printBoard_pname(false);
        }
        if(test3){
            ChessSimulator.Board n = sim.new Board("n", 3, 2);
            int[][] s = {{}};
            ChessSimulator.Piece a = sim.new Piece("name", 'Q');
            n.printBoard_pname(false);
            n.placePiece(a, 0, 1, false);
            n.movePiece(0,1,1,0);
            // 0 0 , 1 2, -1 -2, 1 2 , se dely =0|| delx=0 || x = y && n.isboard(1,2)  
        }
    }
}
