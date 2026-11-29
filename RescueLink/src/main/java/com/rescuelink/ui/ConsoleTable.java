package com.rescuelink.ui;

import java.util.ArrayList;
import java.util.List;

/** Renders bounded, aligned plain-text tables for terminal output. */
final class ConsoleTable {
    private static final int MIN_COLUMN_WIDTH = 7;
    private static final int MAX_COLUMN_WIDTH = 30;
    private static final int MAX_TABLE_WIDTH = 116;

    private ConsoleTable() { }

    static void print(List<String> headers, List<? extends List<?>> rows) {
        for (String line : render(headers, rows)) {
            System.out.println(line);
        }
    }

    static List<String> render(List<String> headers, List<? extends List<?>> rows) {
        if (headers == null || headers.isEmpty()) {
            throw new IllegalArgumentException("A table needs at least one column.");
        }
        List<String> safeHeaders = headers.stream().map(ConsoleTable::clean).toList();
        List<List<String>> safeRows = new ArrayList<>();
        if (rows != null) {
            for (List<?> row : rows) {
                List<String> values = new ArrayList<>(safeHeaders.size());
                for (int i = 0; i < safeHeaders.size(); i++) {
                    Object value = row != null && i < row.size() ? row.get(i) : "";
                    values.add(clean(value == null ? "" : value.toString()));
                }
                safeRows.add(values);
            }
        }

        int[] widths = new int[safeHeaders.size()];
        for (int column = 0; column < widths.length; column++) {
            int width = safeHeaders.get(column).length();
            for (List<String> row : safeRows) {
                width = Math.max(width, row.get(column).length());
            }
            widths[column] = Math.max(MIN_COLUMN_WIDTH, Math.min(MAX_COLUMN_WIDTH, width));
        }
        shrinkToTableLimit(widths);

        List<String> output = new ArrayList<>();
        output.add(border(widths, '-'));
        output.add(row(safeHeaders, widths));
        output.add(border(widths, '='));
        for (List<String> values : safeRows) {
            output.add(row(values, widths));
        }
        output.add(border(widths, '-'));
        return output;
    }

    private static void shrinkToTableLimit(int[] widths) {
        while (tableWidth(widths) > MAX_TABLE_WIDTH) {
            int widest = -1;
            for (int i = 0; i < widths.length; i++) {
                if (widths[i] > MIN_COLUMN_WIDTH && (widest < 0 || widths[i] > widths[widest])) {
                    widest = i;
                }
            }
            if (widest < 0) {
                return;
            }
            widths[widest]--;
        }
    }

    private static int tableWidth(int[] widths) {
        int result = 1;
        for (int width : widths) {
            result += width + 3;
        }
        return result;
    }

    private static String border(int[] widths, char fill) {
        StringBuilder result = new StringBuilder("+");
        for (int width : widths) {
            result.append(String.valueOf(fill).repeat(width + 2)).append('+');
        }
        return result.toString();
    }

    private static String row(List<String> values, int[] widths) {
        StringBuilder result = new StringBuilder("|");
        for (int i = 0; i < widths.length; i++) {
            String value = clip(values.get(i), widths[i]);
            result.append(' ').append(value).append(" ".repeat(widths[i] - value.length() + 1)).append('|');
        }
        return result.toString();
    }

    private static String clip(String value, int width) {
        if (value.length() <= width) {
            return value;
        }
        if (width <= 3) {
            return value.substring(0, width);
        }
        return value.substring(0, width - 3) + "...";
    }

    /** Remove control characters and collapse whitespace so stored text cannot break the table layout. */
    private static String clean(String value) {
        StringBuilder result = new StringBuilder(value.length());
        value.codePoints().forEach(codePoint -> {
            if (Character.isISOControl(codePoint) || Character.getType(codePoint) == Character.LINE_SEPARATOR
                    || Character.getType(codePoint) == Character.PARAGRAPH_SEPARATOR) {
                result.append(' ');
            } else {
                result.appendCodePoint(codePoint);
            }
        });
        return result.toString().replaceAll("\\s+", " ").trim();
    }
}
