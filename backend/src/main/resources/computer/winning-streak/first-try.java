import java.util.*;

class Solution {

    int longestStreak(int[] ratings) {
        int longest = 1;
        int current = 1;
        for (int i = 1; i < ratings.length; i++) {
            if (ratings[i] > ratings[i - 1]) {
                current++;
            }
            else {
                longest = Math.max(longest, current);
                current = 1;
            }
        }
        return longest;
    }
}
