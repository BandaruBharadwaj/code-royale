import java.util.*;

class Solution {

    int longestCombo(String moves) {
        Set<Character> combo = new HashSet<>();
        int longest = 0;
        for (char move : moves.toCharArray()) {
            if (combo.contains(move)) {
                combo.clear();
            }
            combo.add(move);
            longest = Math.max(longest, combo.size());
        }
        return longest;
    }
}
