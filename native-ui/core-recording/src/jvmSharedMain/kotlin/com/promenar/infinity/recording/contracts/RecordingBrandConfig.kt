package com.promenar.infinity.recording.contracts

public data class RecordingBrandConfig(
    val displayName: String = DEFAULT_DISPLAY_NAME,
    val deepLinkScheme: String = DEFAULT_DEEP_LINK_SCHEME,
    val openAction: String = DEFAULT_OPEN_ACTION,
) {
    val openUri: String get() = "${deepLinkScheme}://$OPEN_PATH"

    companion object {
        const val DEFAULT_DISPLAY_NAME = "Infinity Deck"
        const val DEFAULT_DEEP_LINK_SCHEME = "infinitydeck"
        const val DEFAULT_OPEN_ACTION = "com.promenar.infinity.action.OPEN_RECORDING"
        private const val OPEN_PATH = "recording/open"
        const val DEFAULT_OPEN_URI = "$DEFAULT_DEEP_LINK_SCHEME://$OPEN_PATH"
    }
}
