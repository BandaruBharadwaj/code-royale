import java.util.*;

class Solution {

    boolean isBalanced(String code) {
        int round = 0;
        int square = 0;
        int curly = 0;
        for (char sign : code.toCharArray()) {
            round += (sign == '(') ? 1 : (sign == ')') ? -1 : 0;
            square += (sign == '[') ? 1 : (sign == ']') ? -1 : 0;
            curly += (sign == '{') ? 1 : (sign == '}') ? -1 : 0;
        }
        return round == 0 && square == 0 && curly == 0;
    }
}
