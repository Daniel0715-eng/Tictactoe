package com.littlesquares.game;

import java.util.ArrayList;
import java.util.List;

public final class GameRules {
    private static final int[][] LINES = {
            {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
            {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
            {0, 4, 8}, {2, 4, 6}
    };

    private GameRules() {
    }

    public static String status(String board) {
        for (int[] line : LINES) {
            char mark = board.charAt(line[0]);
            if (mark != '.' && mark == board.charAt(line[1]) && mark == board.charAt(line[2])) {
                return mark == 'X' ? "X_WON" : "O_WON";
            }
        }
        return board.indexOf('.') < 0 ? "DRAW" : "ACTIVE";
    }

    public static String computerMove(String board) {
        int cell = winningMove(board, 'O');
        if (cell < 0) cell = winningMove(board, 'X');
        if (cell < 0 && board.charAt(4) == '.') cell = 4;
        if (cell < 0) {
            for (int corner : new int[]{0, 2, 6, 8}) {
                if (board.charAt(corner) == '.') {
                    cell = corner;
                    break;
                }
            }
        }
        if (cell < 0) {
            for (int index = 0; index < board.length(); index++) {
                if (board.charAt(index) == '.') {
                    cell = index;
                    break;
                }
            }
        }
        if (cell < 0) return board;
        return withMove(board, cell, 'O');
    }

    private static int winningMove(String board, char mark) {
        for (int[] line : LINES) {
            int count = 0;
            int empty = -1;
            for (int index : line) {
                if (board.charAt(index) == mark) count++;
                else if (board.charAt(index) == '.') empty = index;
            }
            if (count == 2 && empty >= 0) return empty;
        }
        return -1;
    }

    public static String withMove(String board, int cell, char mark) {
        List<Character> cells = new ArrayList<>(board.length());
        for (char character : board.toCharArray()) cells.add(character);
        cells.set(cell, mark);
        StringBuilder next = new StringBuilder(board.length());
        cells.forEach(next::append);
        return next.toString();
    }
}
