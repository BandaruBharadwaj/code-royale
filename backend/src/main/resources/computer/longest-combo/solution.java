import java.util.*;

class Solution {

    int longestCombo(String moves) {
        boolean[] used = new boolean[128];
        int start = 0;
        int longest = 0;
        for (int end = 0; end < moves.length(); end++) {
            char move = moves.charAt(end);
            // Drop attacks from the beginning until this one is new
            while (used[move]) {
                used[moves.charAt(start++)] = false;
            }
            used[move] = true;
            longest = Math.max(longest, end - start + 1);
        }
        return longest;
    }
}
