package edu.lastavengers.resume;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountRequestLimitTest {
    @Test
    void separatesClientsAndActionsAndExpiresCounts() {
        Clock clock = mock(Clock.class);
        var limit = new AccountRequestLimit(clock);
        for (int n = 0; n < 15; n++) assertTrue(limit.allow("one", "/login"));
        assertFalse(limit.allow("one", "/login"));
        assertTrue(limit.allow("two", "/login"));
        assertTrue(limit.allow("one", "/account/recover"));
        when(clock.millis()).thenReturn(60001L);
        assertTrue(limit.allow("one", "/login"));
    }
}
