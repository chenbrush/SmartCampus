package com.chenbrush.smartcampus.util;

import org.jspecify.annotations.Nullable;

/**
 * 将用户输入的步数文本转换为非负整数。
 */
public final class StepCountParser {

    private StepCountParser() {
    }

    /**
     * @throws IllegalArgumentException 输入为空、包含非数字字符或超出 {@code int} 范围
     */
    public static int parse(@Nullable String rawInput) {
        if (rawInput == null) {
            throw new IllegalArgumentException("Step count must not be null");
        }

        String input = rawInput.trim();
        if (input.isEmpty()) {
            throw new IllegalArgumentException("Step count must not be empty");
        }

        for (int index = 0; index < input.length(); index++) {
            char current = input.charAt(index);
            if (current < '0' || current > '9') {
                throw new IllegalArgumentException("Step count must contain digits only");
            }
        }

        try {
            return Integer.parseInt(input);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Step count is out of range", exception);
        }
    }
}
