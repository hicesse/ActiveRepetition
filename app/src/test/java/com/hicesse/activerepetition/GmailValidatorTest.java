package com.hicesse.activerepetition;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.hicesse.activerepetition.ui.auth.GmailValidator;

import org.junit.Test;

import java.util.Locale;

public class GmailValidatorTest {

    @Test
    public void standardGmail_isAllowed() {
        assertTrue(GmailValidator.isAllowedGmail("learner@gmail.com"));
        assertTrue(GmailValidator.isAllowedGmail("first.last@gmail.com"));
    }

    @Test
    public void uppercase_isTrimmedLowercasedAndAllowed() {
        assertTrue(GmailValidator.isAllowedGmail("LEARNER@GMAIL.COM"));
        assertTrue(GmailValidator.isAllowedGmail("Alice.Smith@Gmail.Com"));
    }

    @Test
    public void uppercaseUnderTurkishLocale_isStillAllowed() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            assertTrue(GmailValidator.isAllowedGmail("USER@GMAIL.COM"));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    public void leadingAndTrailingSpaces_areTrimmedAndAllowed() {
        assertTrue(GmailValidator.isAllowedGmail("  learner@gmail.com  "));
        assertTrue(GmailValidator.isAllowedGmail("\tlearner@gmail.com\n"));
    }

    @Test
    public void internalSpaces_areRejected() {
        assertFalse(GmailValidator.isAllowedGmail("first last@gmail.com"));
        assertFalse(GmailValidator.isAllowedGmail("learner @gmail.com"));
        assertFalse(GmailValidator.isAllowedGmail("learner@ gmail.com"));
        assertFalse(GmailValidator.isAllowedGmail("learner@gmail. com"));
    }

    @Test
    public void plusAddressing_isAllowed() {
        assertTrue(GmailValidator.isAllowedGmail("learner+test@gmail.com"));
        assertTrue(GmailValidator.isAllowedGmail("Learner.One+active-rep@GMAIL.COM"));
    }

    @Test
    public void lookalikeDomain_gmailComEvilCom_isRejected() {
        assertFalse(GmailValidator.isAllowedGmail("learner@gmail.com.evil.com"));
        assertFalse(GmailValidator.isAllowedGmail("learner@sub.gmail.com"));
        assertFalse(GmailValidator.isAllowedGmail("learner@notgmail.com"));
    }

    @Test
    public void googlemailDomain_isRejected() {
        assertFalse(GmailValidator.isAllowedGmail("learner@googlemail.com"));
        assertFalse(GmailValidator.isAllowedGmail("LEARNER@GOOGLEMAIL.COM"));
    }

    @Test
    public void emptyBlankOrNull_isRejected() {
        assertFalse(GmailValidator.isAllowedGmail(null));
        assertFalse(GmailValidator.isAllowedGmail(""));
        assertFalse(GmailValidator.isAllowedGmail("   "));
        assertFalse(GmailValidator.isAllowedGmail("\t\n"));
    }

    @Test
    public void missingAtSignOrInvalidStructure_isRejected() {
        assertFalse(GmailValidator.isAllowedGmail("learnergmail.com"));
        assertFalse(GmailValidator.isAllowedGmail("gmail.com"));
        assertFalse(GmailValidator.isAllowedGmail("@gmail.com"));
        assertFalse(GmailValidator.isAllowedGmail("a@b@gmail.com"));
    }
}
