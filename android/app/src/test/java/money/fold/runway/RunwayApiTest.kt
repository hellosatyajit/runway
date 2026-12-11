package money.fold.runway

import org.junit.Assert.*
import org.junit.Test

class RunwayApiTest {
    @Test fun onlyOpensFoldAuthorization() {
        assertTrue(RunwayApi.isFoldAuthorizationUrl("https://mcp.fold.money/oauth/authorize?state=test"))
        listOf("http://mcp.fold.money/oauth/authorize", "https://mcp.fold.money.evil.com/oauth/authorize",
            "https://evil.com/oauth/authorize", "https://mcp.fold.money@evil.com/oauth/authorize",
            "https://mcp.fold.money:8443/oauth/authorize", "https://mcp.fold.money/other", "invalid url")
            .forEach { assertFalse(it, RunwayApi.isFoldAuthorizationUrl(it)) }
    }

    @Test fun flagsOldOrMissingSnapshots() {
        val now = java.time.Instant.parse("2026-12-11T15:00:00Z")
        assertFalse(RunwayStore.isStale("2026-12-11T14:00:00Z", now))
        assertTrue(RunwayStore.isStale("2026-09-27T00:00:00Z", now))
        assertTrue(RunwayStore.isStale(null, now))
        assertTrue(RunwayStore.isStale("invalid", now))
    }

    @Test fun distinguishesAppAccessFromFoldFailure() {
        assertTrue(RunwayApi.errorMessage(401).contains("API configuration"))
        assertTrue(RunwayApi.errorMessage(502).contains("Reconnect Fold"))
        assertTrue(RunwayApi.errorMessage(503).contains("Reconnect Fold"))
        assertTrue(RunwayApi.errorMessage(429).contains("try again later"))
    }
}
