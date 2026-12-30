package com.abolfazl.bookwriter.update

import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparisonTest {
    @Test
    fun comparesNumericVersionParts() {
        assertTrue(GithubUpdater.compareVersions("0.10.0", "0.9.9") > 0)
        assertTrue(GithubUpdater.compareVersions("0.2.0", "0.2.0") == 0)
        assertTrue(GithubUpdater.compareVersions("1.0", "0.99.99") > 0)
    }
}
