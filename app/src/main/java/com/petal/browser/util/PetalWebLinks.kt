package com.petal.browser.util

/**
 * Single source of truth for the project links used inside the app.
 * Freetal has no website of its own: everything points to the GitHub repository.
 */
object PetalWebLinks {
    const val BASE_URL = "https://github.com/dorfandiysoftware-glitch/Freetal-Browser"
    private const val BLOB = "$BASE_URL/blob/main"

    const val WEBSITE = BASE_URL
    const val DOWNLOAD = "$BASE_URL/releases"
    const val FAQ = "$BASE_URL#readme"
    const val SUPPORT = "$BASE_URL/issues"
    const val PRIVACY_POLICY = "$BLOB/PRIVACY_POLICY.md"
    const val TERMS = "$BLOB/LICENSE"
    const val LICENSES = "$BLOB/THIRD_PARTY_NOTICES.md"
    const val CHANGELOG = "$BLOB/CHANGELOG.md"
    const val DESIGN = "$BLOB/design.md"
    const val ARCHITECTURE = "$BLOB/architecture.md"
    const val PRD = BASE_URL
    const val CODE_OF_CONDUCT = BASE_URL
    const val GPL = "$BLOB/LICENSE"
}
