package dev.cadence.app

import androidx.activity.ComponentActivity

/**
 * An empty host for the screenshot tests, in the debug source set only.
 *
 * The app's own activity sets its content in onCreate, so a test that wants to
 * put a single screen on screen needs a blank one to set content on.
 */
class ScreenshotActivity : ComponentActivity()
