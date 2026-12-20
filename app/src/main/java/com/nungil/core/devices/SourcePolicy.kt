package com.nungil.core.devices

/** Where a camera screen takes its pictures from. */
enum class Source { GLASSES, PHONE }

/**
 * Glasses or phone, while glasses are set up. Wi-Fi from a pair of glasses comes and goes: a person must not be left
 * with a picture that stands still, so the phone's camera takes over after [LOST_MS] without one, and the glasses come
 * back only once they have sent pictures for [STEADY_MS], or the two would keep changing places.
 *
 * @param first what the last screen ended with: glasses left at home must not cost five dark seconds on every screen.
 */
class SourcePolicy(startedAt: Long, first: Source = Source.GLASSES) {
    var source = first
        private set
    private var lastFrame = startedAt
    private var steadySince = -1L

    /** A picture has come from the glasses. */
    var seen = false
        private set

    fun onFrame(now: Long) {
        if (steadySince < 0 || now - lastFrame > GAP_MS) steadySince = now
        lastFrame = now
        seen = true
    }

    /** The source to use from [now] on. */
    fun tick(now: Long): Source {
        val quiet = now - lastFrame
        source = when (source) {
            Source.GLASSES -> if (quiet >= if (seen) LOST_MS else FIRST_MS) Source.PHONE else Source.GLASSES
            Source.PHONE -> if (steadySince >= 0 && quiet < GAP_MS && now - steadySince >= STEADY_MS) Source.GLASSES else Source.PHONE
        }
        return source
    }

    companion object {
        /** The first picture may take this long: the connection has to be made. */
        const val FIRST_MS = 5_000L
        const val LOST_MS = 3_000L
        const val STEADY_MS = 3_000L

        /** Pictures further apart than this are not steady. */
        const val GAP_MS = 1_500L
    }
}
