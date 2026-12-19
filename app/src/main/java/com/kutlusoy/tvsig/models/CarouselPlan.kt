package com.kutlusoy.tvsig.models

/**
 * Plays only the images in a loop for at least [limitMs], then all videos once, then the images again.
 * Without a limit, or when the list holds only images or only videos, it is the plain order of the list.
 */
class CarouselPlan(private val files: List<MediaFile>, private val limitMs: Long) {

    private val images = files.indices.filter { files[it].isImage() }
    private val videos = files.indices.filter { files[it].isVideo() }
    private val active = limitMs > 0 && images.isNotEmpty() && videos.isNotEmpty()
    private var startedAt = -1L

    fun matches(other: List<MediaFile>, otherLimitMs: Long) = other === files && otherLimitMs == limitMs

    fun onShown(index: Int, now: Long) {
        if (active && startedAt < 0 && index in images) startedAt = now
    }

    fun next(current: Int, now: Long): Int {
        if (!active) return (current + 1) % files.size
        if (current in videos) {
            val following = videos.firstOrNull { it > current }
            if (following != null) return following
            startedAt = -1L
            return images.first()
        }
        if (startedAt >= 0 && now - startedAt >= limitMs) return videos.first()
        return images.firstOrNull { it > current } ?: images.first()
    }
}
