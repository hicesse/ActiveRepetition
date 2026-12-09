package com.hicesse.activerepetition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.hicesse.activerepetition.ui.auth.GmailValidator;

import org.junit.Test;

import java.util.Locale;

public class GmailValidatorTest {

    @Test
    public void standardGmail_isAllowed() {
        assertTrue(GmailValidator.isAllowedGoogleEmail("learner@gmail.com"));
        assertTrue(GmailValidator.isAllowedGoogleEmail("first.last@gmail.com"));
        assertTrue(GmailValidator.isAllowedGmail("learner@gmail.com"));
    }

    @Test
    public void uppercase_isTrimmedLowercasedAndAllowed() {
        assertTrue(GmailValidator.isAllowedGoogleEmail("LEARNER@GMAIL.COM"));
        assertTrue(GmailValidator.isAllowedGoogleEmail("Alice.Smith@Gmail.Com"));
    }

    @Test
    public void googlemailAndUniversityWorkspaceDomains_areAllowed() {
        assertTrue(GmailValidator.isAllowedGoogleEmail("learner@googlemail.com"));
        assertTrue(GmailValidator.isAllowedGoogleEmail("LEARNER@GOOGLEMAIL.COM"));
        assertTrue(GmailValidator.isAllowedGoogleEmail("student@kampus.ac.id"));
        assertTrue(GmailValidator.isAllowedGoogleEmail("alice@cs.stanford.edu"));
        assertTrue(GmailValidator.isAllowedGoogleEmail("prof@company.co.id"));
    }

    @Test
    public void uppercaseUnderTurkishLocale_acceptsValidAndRejectsDisposable() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            assertTrue(GmailValidator.isAllowedGoogleEmail("USER@GMAIL.COM"));
            assertTrue(GmailValidator.isAllowedGoogleEmail("USER@KAMPUS.AC.ID"));
            assertFalse(GmailValidator.isAllowedGoogleEmail("USER@MAILINATOR.COM"));
            assertFalse(GmailValidator.isAllowedGoogleEmail("USER@SUB.MAILINATOR.COM"));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    public void leadingAndTrailingSpaces_areTrimmedAndAllowed() {
        assertTrue(GmailValidator.isAllowedGoogleEmail("  learner@gmail.com  "));
        assertTrue(GmailValidator.isAllowedGoogleEmail("\tstudent@kampus.ac.id\n"));
    }

    @Test
    public void internalSpaces_areRejected() {
        assertFalse(GmailValidator.isAllowedGoogleEmail("first last@gmail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("learner @gmail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("learner@ gmail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("learner@gmail. com"));
    }

    @Test
    public void plusAddressing_isAllowed() {
        assertTrue(GmailValidator.isAllowedGoogleEmail("learner+test@gmail.com"));
        assertTrue(GmailValidator.isAllowedGoogleEmail("Learner.One+active-rep@KAMPUS.AC.ID"));
    }

    @Test
    public void disposableDomainsAndSubdomains_areRejected() {
        assertEquals(29, GmailValidator.DISPOSABLE_DOMAINS.size());
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@mailinator.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@sub.mailinator.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@a.b.mailinator.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@yopmail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@10minutemail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@temp-mail.org"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@guerrillamail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@sharklasers.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@trashmail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@burnermail.io"));
        for (String blocked : GmailValidator.DISPOSABLE_DOMAINS) {
            assertFalse(GmailValidator.isAllowedGoogleEmail("burner@" + blocked));
            assertFalse(GmailValidator.isAllowedGoogleEmail("burner@mx." + blocked));
        }
    }

    @Test
    public void emptyBlankOrNull_isRejected() {
        assertFalse(GmailValidator.isAllowedGoogleEmail(null));
        assertFalse(GmailValidator.isAllowedGoogleEmail(""));
        assertFalse(GmailValidator.isAllowedGoogleEmail("   "));
        assertFalse(GmailValidator.isAllowedGoogleEmail("\t\n"));
    }

    @Test
    public void invalidSyntaxAndDomainLabels_areRejected() {
        assertFalse(GmailValidator.isAllowedGoogleEmail("learnergmail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("gmail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("@gmail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("a@b@gmail.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@localhost"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@domain..com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@-bad.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@bad-.com"));
        assertFalse(GmailValidator.isAllowedGoogleEmail("user@.com"));

        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i < 246; i++) {
            tooLong.append('a');
        }
        tooLong.append("@gmail.com"); // 256 chars (> 254)
        assertFalse(GmailValidator.isAllowedGoogleEmail(tooLong.toString()));
    }
}
