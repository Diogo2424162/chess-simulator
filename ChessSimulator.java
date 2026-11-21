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
        private int[][] defaulpieceatkpatter = {{}};
        Piece StarterPiece = new Piece("Clear", ' ',defaulpieceatkpatter);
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
        
        public @Override String toString(){
            return String.valueOf(this.grid);
        }
    }
    class Piece{
        public String name;
        private char simbol;
        int[][] movementPattern;
        int[] relativePosition = {0,0};
        Piece(String name, char simbol, int[][]movementPattern){
            this.name = name;
            this.simbol = simbol;
            this.movementPattern = movementPattern;
        }
    }
}