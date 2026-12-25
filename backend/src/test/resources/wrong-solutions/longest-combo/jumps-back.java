import java.util.*;

class Solution {

    int longestCombo(String moves) {
        Map<Character, Integer> lastSeen = new HashMap<>();
        int start = 0;
        int longest = 0;
        for (int end = 0; end < moves.length(); end++) {
            Integer previous = lastSeen.put(moves.charAt(end), end);
            if (previous != null) {
                start = previous + 1;
            }
            longest = Math.max(longest, end - start + 1);
        }
        return longest;
    }
}
