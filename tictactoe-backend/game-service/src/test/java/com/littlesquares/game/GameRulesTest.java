package com.littlesquares.game;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GameRulesTest {
    @Test
    void detectsWinnerAndDraw() {
        assertEquals("X_WON", GameRules.status("XXXOO...."));
        assertEquals("DRAW", GameRules.status("XOXOXOOXO"));
        assertEquals("ACTIVE", GameRules.status("X........"));
    }

    @Test
    void computerTakesWinBeforeBlocking() {
        assertEquals("OOOXX....", GameRules.computerMove("OO.XX...."));
        assertEquals("XXO.O....", GameRules.computerMove("XX..O...."));
    }
}
