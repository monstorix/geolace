package io.github.monstorix.geolace.animation

/** One phase inside a complete loop cycle. */
enum class RevealPhase { DRAW, REVERSE, ERASE }

data class RevealSample(
    val phase: RevealPhase,
    val phaseIndex: Int,
    val phaseProgress: Float,
    /** Timeline progress passed to the renderer for [phase]. */
    val progress: Float
)

/**
 * Pure description of one complete animation cycle for a pass duration. Exported
 * videos render exactly one cycle; preview repeats it when [loopMode] is not NONE.
 */
class RevealCycle(
    passDurationMs: Long,
    val loopMode: AnimationLoopMode
) {
    val passDurationMs: Long = passDurationMs.coerceAtLeast(1L)
    val phases: List<RevealPhase> = when (loopMode) {
        AnimationLoopMode.PING_PONG -> listOf(RevealPhase.DRAW, RevealPhase.REVERSE)
        AnimationLoopMode.FORWARD_ERASE -> listOf(RevealPhase.DRAW, RevealPhase.ERASE)
        AnimationLoopMode.NONE, AnimationLoopMode.FORWARD -> listOf(RevealPhase.DRAW)
    }
    val totalDurationMs: Long = passDurationMs * phases.size

    fun isLooping(): Boolean = loopMode != AnimationLoopMode.NONE

    /** Clamps to one cycle; the last sample is always the end of the final phase. */
    fun sampleAt(elapsedMs: Long): RevealSample {
        val t = elapsedMs.coerceIn(0L, totalDurationMs)
        val index = if (t >= totalDurationMs) {
            phases.lastIndex
        } else {
            (t / passDurationMs).toInt().coerceIn(0, phases.lastIndex)
        }
        val phase = phases[index]
        val phaseStart = index * passDurationMs
        val phaseFraction = if (passDurationMs <= 1L) {
            1f
        } else {
            ((t - phaseStart).toFloat() / passDurationMs.toFloat()).coerceIn(0f, 1f)
        }
        val progress = when (phase) {
            RevealPhase.DRAW -> phaseFraction
            RevealPhase.REVERSE -> 1f - phaseFraction
            RevealPhase.ERASE -> phaseFraction
        }
        return RevealSample(
            phase = phase,
            phaseIndex = index,
            phaseProgress = phaseFraction,
            progress = progress
        )
    }

    /** Wraps elapsed time for preview looping, then samples the cycle. */
    fun sampleLooped(elapsedMs: Long): RevealSample {
        val wrapped = Math.floorMod(elapsedMs, totalDurationMs)
        return sampleAt(wrapped)
    }
}
