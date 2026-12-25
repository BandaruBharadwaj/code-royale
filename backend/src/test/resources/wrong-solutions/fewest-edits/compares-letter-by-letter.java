import java.util.*;

class Solution {

    int fewestEdits(String from, String to) {
        int edits = Math.abs(from.length() - to.length());
        for (int i = 0; i < Math.min(from.length(), to.length()); i++) {
            if (from.charAt(i) != to.charAt(i)) {
                edits++;
            }
        }
        return edits;
    }
}
