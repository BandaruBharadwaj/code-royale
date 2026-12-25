import java.util.*;

class Solution {

    int longestCombo(String moves) {
        Set<Character> used = new HashSet<>();
        int longest = 0;
        for (char move : moves.toCharArray()) {
            if (!used.add(move)) {
                used.clear();
                used.add(move);
            }
            longest = Math.max(longest, used.size());
        }
        return longest;
    }
}
