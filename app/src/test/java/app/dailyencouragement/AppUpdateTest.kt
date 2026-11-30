package app.dailyencouragement

import org.junit.Assert.assertEquals
import org.junit.Test

class AppUpdateTest {
    @Test fun reportsOnlyNewerReleasesAsUpdates() {
        assertEquals(AppUpdate.Available, compareReleaseVersions("0.1.0", "v0.1.1"))
        assertEquals(AppUpdate.Available, compareReleaseVersions("0.9.9", "v0.10.0"))
        assertEquals(AppUpdate.UpToDate, compareReleaseVersions("0.1.0", "v0.1.0"))
        assertEquals(AppUpdate.UpToDate, compareReleaseVersions("0.2.0", "v0.1.9"))
    }

    @Test fun unrecognizedVersionsDoNotProduceAnUpdateResult() {
        assertEquals(AppUpdate.Unavailable, compareReleaseVersions("0.1.0", ""))
        assertEquals(AppUpdate.Unavailable, compareReleaseVersions("0.1.0", "v0.1.1-beta"))
        assertEquals(AppUpdate.Unavailable, compareReleaseVersions("unknown", "v0.1.1"))
    }
}
