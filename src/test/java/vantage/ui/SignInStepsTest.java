package vantage.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class SignInStepsTest {
    /** The order the switcher goes through when a saved sign-in has run out. */
    @Test void neverGoesBack() {
        int at = 0;
        for (String s : new String[]{"initializing", "decrypting", "mcaToMcp", "msrToMsaMsr", "msaToXbl", "xblToXsts", "xstsToMca", "mcaToMcp", "encrypting", "finalizing", "services"}) {
            int now = SignInSteps.of("ias.login." + s);
            assertEquals(Math.max(at, now), now, s);
            at = now;
        }
        assertEquals(SignInSteps.READY, at);
        assertEquals(SignInSteps.CHECK, SignInSteps.of("ias.login.somethingNew"));
    }

    @Test void everyProblemHasWords() {
        String other = SignInSteps.wrong(null);
        assertEquals(other, SignInSteps.wrong("ias.error"));
        for (String s : new String[]{"connect", "decrypt", "world", "noXbox", "xboxAvailable", "xboxAdult", "noProfile"}) assertNotEquals(other, SignInSteps.wrong("ias.error." + s), s);
    }
}
