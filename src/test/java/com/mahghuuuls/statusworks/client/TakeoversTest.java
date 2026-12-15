package com.mahghuuuls.statusworks.client;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TakeoversTest {

    @Test
    void nothingIsGrantedBeforeAPassAndAfterItsEnd() {
        Takeovers t = new Takeovers();
        assertFalse(t.isOpen());
        assertFalse(t.take("a", "1|"));
        t.begin();
        assertTrue(t.isOpen());
        assertTrue(t.take("a", "1|"));
        assertEquals(new HashSet<>(Arrays.asList("1|")), t.end());
        assertFalse(t.isOpen());
        assertFalse(t.take("a", "1|"));
        assertTrue(t.end().isEmpty());
    }

    @Test
    void theFirstModKeepsAnEntryAndMayAskAgain() {
        Takeovers t = new Takeovers();
        t.begin();
        assertTrue(t.take("a", "1|"));
        assertFalse(t.take("b", "1|"));
        assertTrue(t.take("b", "2|"));
        assertTrue(t.take("a", "1|"));
        assertFalse(t.take("a", "2|"));
        assertEquals(new HashSet<>(Arrays.asList("1|", "2|")), t.end());
    }

    @Test
    void aTakeoverNeverReachesTheNextPass() {
        Takeovers t = new Takeovers();
        t.begin();
        assertTrue(t.take("a", "1|"));
        t.end();
        t.begin();
        assertTrue(t.take("b", "1|"));
        // A pass that was never ended, then a new one: the first mod holds nothing any more.
        t.begin();
        assertTrue(t.take("a", "1|"));
        t.begin();
        assertTrue(t.end().isEmpty());
    }
}
