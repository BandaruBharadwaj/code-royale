import java.util.*;

class Solution {

    int fewestMoves(String[] maze) {
        boolean[][] seen = new boolean[maze.length][maze[0].length()];
        for (int row = 0; row < maze.length; row++) {
            if (maze[row].indexOf('S') >= 0) {
                return walk(maze, seen, row, maze[row].indexOf('S'), 0);
            }
        }
        return -1;
    }

    int walk(String[] maze, boolean[][] seen, int row, int column, int moves) {
        if (row < 0 || row >= maze.length || column < 0 || column >= maze[0].length() || seen[row][column]
                || maze[row].charAt(column) == '#') {
            return -1;
        }
        if (maze[row].charAt(column) == 'E') {
            return moves;
        }
        seen[row][column] = true;
        for (int[] step : new int[][] { { 0, 1 }, { 1, 0 }, { 0, -1 }, { -1, 0 } }) {
            int found = walk(maze, seen, row + step[0], column + step[1], moves + 1);
            if (found >= 0) {
                return found;
            }
        }
        return -1;
    }
}
