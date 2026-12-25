import java.util.*;

class Solution {

    int longestCombo(String moves) {
        return (int) moves.chars().distinct().count();
    }
}
