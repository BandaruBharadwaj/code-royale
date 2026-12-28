import java.util.*;

class Solution {

    int fewestEdits(String from, String to) {
        // edits[i][j]: from the first i letters of one word to the first j letters of the other
        int[][] edits = new int[from.length() + 1][to.length() + 1];
        for (int i = 0; i <= from.length(); i++) {
            for (int j = 0; j <= to.length(); j++) {
                if (i == 0 || j == 0) {
                    edits[i][j] = i + j;
                }
                else if (from.charAt(i - 1) == to.charAt(j - 1)) {
                    edits[i][j] = edits[i - 1][j - 1];
                }
                else {
                    edits[i][j] = 1 + Math.min(edits[i - 1][j - 1], Math.min(edits[i - 1][j], edits[i][j - 1]));
                }
            }
        }
        return edits[from.length()][to.length()];
    }
}
