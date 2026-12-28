import java.util.*;

class Solution {

    int fewestEdits(String from, String to) {
        int same = 0;
        int shorter = Math.min(from.length(), to.length());
        for (int i = 0; i < shorter; i++) {
            if (from.charAt(i) == to.charAt(i)) {
                same++;
            }
        }
        return Math.max(from.length(), to.length()) - same;
    }
}
