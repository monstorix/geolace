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

/** Pacing/rhythm preset controlling overlap, hold and easing. */
enum class AnimationTempo(val key: String) {
    GENTLE("gentle"),
    STANDARD("standard"),
    CRISP("crisp");

    companion object {
        fun fromKey(key: String?): AnimationTempo =
            entries.firstOrNull { it.key == key } ?: STANDARD
    }
}

/** Background used for preview and export. */
enum class AnimationBackground(val key: String) {
    ORIGINAL("original"),
    APP("app");

    companion object {
        fun fromKey(key: String?): AnimationBackground =
            entries.firstOrNull { it.key == key } ?: ORIGINAL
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

/** How the preview loops and how one complete exported cycle is composed. */
enum class AnimationLoopMode(val key: String) {
    NONE("none"),
    FORWARD("forward"),
    PING_PONG("ping_pong"),
    FORWARD_ERASE("forward_erase");

    companion object {
        fun fromKey(key: String?): AnimationLoopMode =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

/** Export resolution preset (short side and long-side cap). */
enum class AnimationVideoQuality(val key: String, val shortSide: Int, val maxLongSide: Int) {
    HD_720("720p", 720, 1280),
    FHD_1080("1080p", 1080, 1920);

    companion object {
        fun fromKey(key: String?): AnimationVideoQuality =
            entries.firstOrNull { it.key == key } ?: HD_720
    }
}

/** Export frame rate preset. */
enum class AnimationFrameRate(val key: String, val fps: Int) {
    FPS_30("30", 30),
    FPS_60("60", 60);

    companion object {
        fun fromKey(key: String?): AnimationFrameRate =
            entries.firstOrNull { it.key == key } ?: FPS_30
    }
}
