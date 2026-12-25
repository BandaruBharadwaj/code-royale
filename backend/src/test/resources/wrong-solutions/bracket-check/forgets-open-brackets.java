import java.util.*;

class Solution {

    boolean isBalanced(String code) {
        Deque<Character> open = new ArrayDeque<>();
        for (char sign : code.toCharArray()) {
            if ("([{".indexOf(sign) >= 0) {
                open.push(sign);
            }
            else if (")]}".indexOf(sign) >= 0) {
                if (open.isEmpty() || "([{".indexOf(open.pop()) != ")]}".indexOf(sign)) {
                    return false;
                }
            }
        }
        return true;
    }
}
