package com.mypetlog.common.core.util;

import java.util.Arrays;

public class EnumUtils {

    public static <T extends Enum<T>> T fromName(Class<T> enumType, String name) {
        return Arrays.stream(enumType.getEnumConstants())
                .filter(e -> e.name().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    public static <T extends Enum<T>> T fromValue(Class<T> enumType, String value) {
        return Arrays.stream(enumType.getEnumConstants())
                .filter(e -> e.toString().equalsIgnoreCase(value))
                .findFirst()
                .orElse(null);
    }
}