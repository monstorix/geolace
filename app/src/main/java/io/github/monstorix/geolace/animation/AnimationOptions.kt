package io.github.monstorix.geolace.animation

/** Playback order preset for the animation preview and export. */
enum class AnimationOrder(val key: String) {
    SEQUENTIAL("sequential"),
    SIMULTANEOUS("simultaneous");

    companion object {
        fun fromKey(key: String?): AnimationOrder =
            entries.firstOrNull { it.key == key } ?: SEQUENTIAL
    }
}

/** Output frame preset for preview and video export. */
enum class AnimationAspect(val key: String, val aspect: Float?) {
    ORIGINAL("original", null),
    SQUARE("square", 1f),
    LANDSCAPE("landscape", 16f / 9f),
    PORTRAIT("portrait", 9f / 16f);

    companion object {
        fun fromKey(key: String?): AnimationAspect =
            entries.firstOrNull { it.key == key } ?: ORIGINAL
    }
}
