import java.util.*;

class Solution {

    int fewestEdits(String from, String to) {
        int[][] same = new int[from.length() + 1][to.length() + 1];
        for (int i = 1; i <= from.length(); i++) {
            for (int j = 1; j <= to.length(); j++) {
                same[i][j] = (from.charAt(i - 1) == to.charAt(j - 1)) ? same[i - 1][j - 1] + 1
                        : Math.max(same[i - 1][j], same[i][j - 1]);
            }
        }
        return Math.max(from.length(), to.length()) - same[from.length()][to.length()];
    }
}
