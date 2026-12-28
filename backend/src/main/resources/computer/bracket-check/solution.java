import java.util.*;

class Solution {

    boolean isBalanced(String code) {
        char[] open = new char[code.length()];
        int depth = 0;
        for (char sign : code.toCharArray()) {
            if (sign == '(' || sign == '[' || sign == '{') {
                open[depth++] = sign;
            }
            else if (sign == ')' || sign == ']' || sign == '}') {
                char partner = (sign == ')') ? '(' : (sign == ']') ? '[' : '{';
                if (depth == 0 || open[--depth] != partner) {
                    return false;
                }
            }
        }
        return depth == 0;
    }
}
