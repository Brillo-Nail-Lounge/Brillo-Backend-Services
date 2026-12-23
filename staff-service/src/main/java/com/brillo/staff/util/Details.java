package com.brillo.staff.util;

import java.util.LinkedHashMap;
import java.util.Map;

/** Small helper for ordered maps that may contain null values. */
public final class Details {

    private Details() {
    }

    public static Map<String, Object> of(Object... pairs) {
        if (pairs.length % 2 != 0) {
            throw new IllegalArgumentException("Details require key/value pairs.");
        }
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
