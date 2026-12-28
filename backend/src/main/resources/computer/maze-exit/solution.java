import java.util.*;

class Solution {

    int fewestMoves(String[] maze) {
        int width = maze[0].length();
        String fields = String.join("", maze);
        boolean[] seen = new boolean[fields.length()];
        List<Integer> reached = List.of(fields.indexOf('S'));
        seen[reached.get(0)] = true;
        for (int moves = 0; !reached.isEmpty(); moves++) {
            // Everything that is exactly one move further away
            List<Integer> next = new ArrayList<>();
            for (int field : reached) {
                if (fields.charAt(field) == 'E') {
                    return moves;
                }
                for (int neighbour : new int[] { field - width, field + width, field - 1, field + 1 }) {
                    boolean sameRow = neighbour / width == field / width;
                    boolean sameColumn = Math.abs(neighbour - field) == width;
                    if (neighbour >= 0 && neighbour < seen.length && (sameRow || sameColumn) && !seen[neighbour]
                            && fields.charAt(neighbour) != '#') {
                        seen[neighbour] = true;
                        next.add(neighbour);
                    }
                }
            }
            reached = next;
        }
        return -1;
    }
}
