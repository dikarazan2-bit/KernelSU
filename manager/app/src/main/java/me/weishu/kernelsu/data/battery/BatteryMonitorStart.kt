package me.weishu.kernelsu.data.battery

// startForegroundService and the later Service.startForeground are separate
// policy checks. Android 12's ForegroundServiceStartNotAllowedException is an
// IllegalStateException; catching its parent also works on Android 10 and 11.
internal inline fun tryMonitorStart(
    onDenied: (RuntimeException) -> Unit,
    start: () -> Unit,
): Boolean {
    try {
        start()
        return true
    } catch (e: IllegalStateException) {
        onDenied(e)
    } catch (e: SecurityException) {
        onDenied(e)
    }
    return false
}
