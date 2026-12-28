import java.util.*;

class Solution {

    boolean isMirror(String tag) {
        StringBuilder signs = new StringBuilder();
        for (char sign : tag.toCharArray()) {
            if (Character.isLetterOrDigit(sign)) {
                signs.append(Character.toLowerCase(sign));
            }
        }
        String forwards = signs.toString();
        return forwards.equals(signs.reverse().toString());
    }
}
