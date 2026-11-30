package com.hicesse.activerepetition;

import static org.junit.Assert.assertEquals;

import com.hicesse.activerepetition.update.UpdatePolicy;

import org.junit.Test;

public class UpdatePolicyTest {

    @Test
    public void evaluate_nullOrZeroConfig_isUpToDate() {
        assertEquals(UpdatePolicy.Status.UP_TO_DATE, UpdatePolicy.evaluate(5, null));
        UpdatePolicy.Config empty = new UpdatePolicy.Config(0, 0, "", "", "");
        assertEquals(UpdatePolicy.Status.UP_TO_DATE, UpdatePolicy.evaluate(5, empty));
    }

    @Test
    public void evaluate_belowMinVersion_isForceUpdate() {
        UpdatePolicy.Config config = new UpdatePolicy.Config(6, 7, "2.5.0", null, null);
        assertEquals(UpdatePolicy.Status.FORCE_UPDATE, UpdatePolicy.evaluate(5, config));

        UpdatePolicy.Config minOnly = new UpdatePolicy.Config(6, 0, "2.4.0", null, null);
        assertEquals(UpdatePolicy.Status.FORCE_UPDATE, UpdatePolicy.evaluate(5, minOnly));
    }

    @Test
    public void evaluate_atOrAboveMinButBelowLatest_isOptionalUpdate() {
        UpdatePolicy.Config config = new UpdatePolicy.Config(5, 6, "2.4.0", null, null);
        assertEquals(UpdatePolicy.Status.OPTIONAL_UPDATE, UpdatePolicy.evaluate(5, config));

        UpdatePolicy.Config latestOnly = new UpdatePolicy.Config(0, 6, "2.4.0", null, null);
        assertEquals(UpdatePolicy.Status.OPTIONAL_UPDATE, UpdatePolicy.evaluate(5, latestOnly));
    }

    @Test
    public void evaluate_equalOrAheadOfLatest_isUpToDate() {
        UpdatePolicy.Config config = new UpdatePolicy.Config(5, 5, "2.3.0", null, null);
        assertEquals(UpdatePolicy.Status.UP_TO_DATE, UpdatePolicy.evaluate(5, config));
        assertEquals(UpdatePolicy.Status.UP_TO_DATE, UpdatePolicy.evaluate(6, config));
    }

    @Test
    public void sanitizeUpdateUrl_allowsOfficialGitHubRepoHttpsUrls() {
        String latest = "https://github.com/hicesse/ActiveRepetition/releases/latest";
        String tag = "https://github.com/hicesse/ActiveRepetition/releases/tag/v2.4.0";
        String root = "https://github.com/hicesse/ActiveRepetition";

        assertEquals(latest, UpdatePolicy.sanitizeUpdateUrl(latest));
        assertEquals(tag, UpdatePolicy.sanitizeUpdateUrl(tag));
        assertEquals(root, UpdatePolicy.sanitizeUpdateUrl(root));
    }

    @Test
    public void sanitizeUpdateUrl_rejectsUntrustedOrMalformedUrls() {
        String[] unsafe = new String[] {
                null,
                "",
                "   ",
                "http://github.com/hicesse/ActiveRepetition/releases/latest",
                "https://evil.com/hicesse/ActiveRepetition/releases/latest",
                "https://github.com.evil.com/hicesse/ActiveRepetition/releases/latest",
                "https://github.com/someoneelse/ActiveRepetition/releases/latest",
                "https://github.com/hicesse/ActiveRepetitionFake/releases/latest",
                "https://attacker@github.com/hicesse/ActiveRepetition/releases/latest",
                "https://github.com:444/hicesse/ActiveRepetition/releases/latest",
                "https://github.com/hicesse/ActiveRepetition/../other/repo",
                "javascript:alert(1)"
        };

        for (String url : unsafe) {
            assertEquals(
                    "Expected fallback for: " + url,
                    UpdatePolicy.DEFAULT_RELEASES_URL,
                    UpdatePolicy.sanitizeUpdateUrl(url)
            );
        }
    }

    @Test
    public void parseVersionCode_handlesFirestoreTypesSafely() {
        assertEquals(5L, UpdatePolicy.parseVersionCode(5L));
        assertEquals(5L, UpdatePolicy.parseVersionCode(5));
        assertEquals(5L, UpdatePolicy.parseVersionCode(5.0));
        assertEquals(5L, UpdatePolicy.parseVersionCode(" 5 "));
        assertEquals(0L, UpdatePolicy.parseVersionCode(-3L));
        assertEquals(0L, UpdatePolicy.parseVersionCode(Double.NaN));
        assertEquals(0L, UpdatePolicy.parseVersionCode(null));
        assertEquals(0L, UpdatePolicy.parseVersionCode("abc"));
    }

    @Test
    public void formatVersionLabel_normalizesPrefix() {
        assertEquals("v2.4.0", UpdatePolicy.formatVersionLabel("2.4.0"));
        assertEquals("v2.4.0", UpdatePolicy.formatVersionLabel("v2.4.0"));
        assertEquals("v2.4.0", UpdatePolicy.formatVersionLabel("V2.4.0"));
        assertEquals("", UpdatePolicy.formatVersionLabel("   "));
        assertEquals("", UpdatePolicy.formatVersionLabel(null));
    }
}
