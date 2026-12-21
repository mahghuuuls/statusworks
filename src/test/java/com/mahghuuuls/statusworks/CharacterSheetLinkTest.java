package com.mahghuuuls.statusworks;

import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A sheet that does not fit costs one warning, never the game. */
class CharacterSheetLinkTest {

    private final List<Object> warned = new ArrayList<>();
    private final CharacterSheetLink link = new CharacterSheetLink((Logger) Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class<?>[]{Logger.class}, (proxy, method, arguments) -> {
                assertEquals("warn", method.getName());
                warned.add(arguments[1]);
                return null;
            }));
    private int told;

    @Test
    void aSheetThatFitsIsToldOfEveryNewTable() {
        link.register(() -> () -> told++);
        link.tableChanged();
        link.tableChanged();
        assertEquals(2, told);
        assertEquals(Collections.emptyList(), warned);
    }

    @Test
    void withoutTheSheetNothingHappens() {
        link.tableChanged();
        assertEquals(Collections.emptyList(), warned);
    }

    @Test
    void aMissingClassOrMethodAtRegistrationIsOneWarning() {
        LinkageError missing = new NoClassDefFoundError("com/mahghuuuls/yourcharactersheet/api/StatSource");
        link.register(() -> {
            throw missing;
        });
        link.tableChanged();
        assertEquals(Collections.singletonList(missing), warned);
    }

    @Test
    void aRefusalAtRegistrationIsOneWarning() {
        RuntimeException refused = new IllegalStateException("closed");
        link.register(() -> {
            throw refused;
        });
        link.tableChanged();
        assertEquals(Collections.singletonList(refused), warned);
    }

    @Test
    void aFailureAtANewTableIsOneWarningAndTheSheetIsNotToldAgain() {
        LinkageError missing = new NoSuchMethodError("sourceChanged");
        link.register(() -> () -> {
            told++;
            throw missing;
        });
        link.tableChanged();
        link.tableChanged();
        assertEquals(1, told);
        assertEquals(Collections.singletonList(missing), warned);
    }
}
