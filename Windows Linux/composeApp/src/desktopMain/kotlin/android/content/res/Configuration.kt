package android.content.res

/** Screen metrics in dp; provided by the Compose window in `AppRoot`. */
class Configuration(
    var screenWidthDp: Int = 1280,
    var screenHeightDp: Int = 800,
) {
    var orientation: Int =
        if (screenWidthDp >= screenHeightDp) ORIENTATION_LANDSCAPE else ORIENTATION_PORTRAIT

    companion object {
        const val ORIENTATION_PORTRAIT = 1
        const val ORIENTATION_LANDSCAPE = 2
    }
}
