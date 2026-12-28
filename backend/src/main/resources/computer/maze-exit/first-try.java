import java.util.*;

class Solution {

    int fewestMoves(String[] maze) {
        int[] start = find(maze, 'S');
        int[] exit = find(maze, 'E');
        return Math.abs(start[0] - exit[0]) + Math.abs(start[1] - exit[1]);
    }

    int[] find(String[] maze, char sign) {
        for (int row = 0; row < maze.length; row++) {
            if (maze[row].indexOf(sign) >= 0) {
                return new int[] { row, maze[row].indexOf(sign) };
            }
        }
        return null;
    }
}
