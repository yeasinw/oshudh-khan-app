package com.yeasinx.oshudhkhan.ui.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfilePresentationTest {
    @Test fun sharedEmailIsShownOnceIgnoringCaseAndOuterSpaces() {
        assertEquals("Same as sign-in", profileEmailLabel(" alex@example.com ", "Alex@Example.com"))
    }

    @Test fun aSeparateProfileEmailStaysVisible() {
        assertEquals("profile@example.com", profileEmailLabel("profile@example.com", "alex@example.com"))
    }

    @Test fun aSignedOutProfileCanStillShowItsOwnEmail() {
        assertEquals("profile@example.com", profileEmailLabel("profile@example.com", null))
    }

    @Test fun missingProfileEmailIsNotAClaimAboutTheSignInAccount() {
        assertEquals("Not set", profileEmailLabel(" ", "alex@example.com"))
    }

    @Test fun initialsSkipMiddleNamesAndExtraSpaces() {
        assertEquals("AR", profileInitials(" Alex  A. Rahman "))
    }

    @Test fun singleAndMissingNamesHaveOneBadgeCharacter() {
        assertEquals("A", profileInitials("Alex"))
        assertEquals("?", profileInitials(" "))
    }
}
