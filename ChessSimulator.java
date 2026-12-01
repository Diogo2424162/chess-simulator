public class ChessSimulator {
    /**
     * Create an board from board name and a two integers;
     * 
     * Board
     * 
     */

    public class Board{
        private Piece[][] grid;
        private int x;
        private int y;
        private String name;
        Piece StarterPiece = new Piece("Clear", ' ');
        private boolean printName = true;

        Board(String name, int rows, int colums){
            this.grid = new Piece[rows][colums];
            this.name = name;
            this.x = rows;
            this.y = colums;
            for(int i = 0; i < rows; i++){
                for(int j = 0; j < colums; j++){
                    this.grid[i][j] = StarterPiece;
                }
            }
        }
        /**
         * Print an entyre board based into its objects
         * 
         * @param a boolean defines board display (ex: true|Clear / false|C)
         */
        void printBoard_pname(boolean a){
            this.printName = a;
            System.out.printf("\nBoard Name: "+this.name);
            for(int i = 0; i < this.x; i++){
                System.out.print("\n|");
                for(int j = 0; j < this.y; j++){
                    System.out.print(this.printName?this.grid[i][j].name+"|":this.grid[i][j].simbol+"|");
                }
            }
            System.out.print("\n");
        }

        boolean isInBoard(int a, int b){
            return a >= 0 && a < this.x && b >= 0 && b < this.y;
        }
        
        void placePiece( Piece piece, int row, int colum, boolean display){
            if(!this.isInBoard(row, colum)){
                System.out.printf("\n[fail] Failed to place "+ piece.name +" into "+this.name+" row "+row+" colum "+colum+"\nCheck row and colums\n");
                return;
            }
            this.grid[row][colum] = piece;
            System.out.printf("\n[sucess] Placed piece "+piece.simbol+" in "+ this.name+ " on row|colum: "+ row+ " "+colum);
            this.printBoard_pname(display);
        }
        void movePiece(int init_x, int init_y, int final_x, int final_y){
            System.out.print("\n[request] Move piece in "+init_x+" "+init_y+" to "+final_x+" "+final_y);
            if(!this.isInBoard(init_x, init_y)||!this.isInBoard(final_x, final_y)){
                System.out.print("The requested movement wasn't valid by not respecting Board("+this.name+") range.");
                return;
            }
            int delx = Math.abs(final_x) - Math.abs(init_x);
            int dely = Math.abs(final_y) - Math.abs(init_y);

            if(this.grid[init_x][init_y].moves(Math.abs(delx), Math.abs(dely))){
                this.placePiece(this.grid[init_x][init_y], final_x, final_y, false);
                this.placePiece(StarterPiece, init_x, init_y, false);
            } else {
                System.out.println("The requested movement disrespected piece movement rules");
            }
            System.out.print("[request] Finished\n");
        }
        
        public @Override String toString(){
            return String.valueOf(this.grid);
        }
    }
    @FunctionalInterface 
    interface MoveRule{
        boolean canMove(int delx, int dely);
    }

    class Piece{
        public String name;
        private char simbol;
        private MoveRule moveRule;

        /**
         * Creates a piece with the follow parameters;
         * @param name a name for the priece (ex: "Queen", "Knight", "Bishop")
         * @param simbol a char for the board representention (ex: 'Q', 'K', 'B');
         * @param moveRule a lamvda funcion defining moverules (ex: (delx, dely) -> delx === dely)
         */
        Piece(String name, char simbol, MoveRule moveRule){
            this.name = name;
            this.simbol = simbol;
        }
        boolean moves(int delx, int dely){
            return moveRule.canMove(delx, dely);
        }
    }
}