import java.util.*;

class Solution {

    boolean isMirror(String tag) {
        String signs = tag.toLowerCase().replace(" ", "");
        return new StringBuilder(signs).reverse().toString().equals(signs);
    }
}
