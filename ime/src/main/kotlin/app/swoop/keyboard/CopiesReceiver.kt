package app.swoop.keyboard

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * R68 (owner 2026-12-31): one press in Optimized, the owner's cleaning app, also erases the copies this keyboard keeps, the pinned ones too: "I want the clipboard completely erased".
 * Optimized sends an ordered broadcast to exactly this class and reads the result code: [NONE] or [SOME] copies are here now; anything else means that nobody answered.
 *
 * Nobody else is heard. Android does not say who sent a broadcast, so the order carries a [PendingIntent], and Android itself vouches for the app that made it. (The two apps have different keys, and both keys are public:
 * a permission bound to a signature would prove nothing more.) No text ever leaves the keyboard this way, only whether there is any. This costs nothing until an order comes: no service, no timer, nothing at the start.
 */
class CopiesReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ERASE && action != LOOK) return
        @Suppress("DEPRECATION")
        val from = try { intent.getParcelableExtra<PendingIntent>(FROM)?.creatorPackage } catch (_: Throwable) { null }       // (whatever a stranger packed in there, a list too long for the memory included)
        if (from != OPTIMIZED) return
        val result = goAsync()
        val answer = { any: Boolean -> result.resultCode = if (any) SOME else NONE; result.finish() }
        try {
            if (action == ERASE) KeysService.eraseCopies(context) { gone -> answer(!gone) } else KeysService.holdsCopies(context, answer)
        } catch (e: Throwable) { CrashLog.caught("copies", e); answer(true) }
    }

    companion object {
        const val OPTIMIZED = "com.tj.optimized"
        const val ERASE = "app.swoop.keyboard.ERASE_COPIES"
        const val LOOK = "app.swoop.keyboard.LOOK_FOR_COPIES"
        const val FROM = "from"
        const val NONE = 1
        const val SOME = 2
    }
}
