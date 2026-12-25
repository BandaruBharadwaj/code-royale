import java.util.*;

class Solution {

    int fewestMoves(String[] maze) {
        int startRow = 0, startColumn = 0, exitRow = 0, exitColumn = 0;
        for (int row = 0; row < maze.length; row++) {
            for (int column = 0; column < maze[row].length(); column++) {
                if (maze[row].charAt(column) == 'S') {
                    startRow = row;
                    startColumn = column;
                }
                if (maze[row].charAt(column) == 'E') {
                    exitRow = row;
                    exitColumn = column;
                }
            }
        }
        return Math.abs(startRow - exitRow) + Math.abs(startColumn - exitColumn);
    }
}
