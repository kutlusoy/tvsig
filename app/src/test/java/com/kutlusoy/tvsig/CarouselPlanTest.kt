package com.kutlusoy.tvsig

import com.kutlusoy.tvsig.models.CarouselPlan
import com.kutlusoy.tvsig.models.MediaFile
import org.junit.Assert.assertEquals
import org.junit.Test

class CarouselPlanTest {

    private fun file(name: String) = MediaFile(name, "https://h.com/$name")

    private val mixed = listOf(file("a.jpg"), file("b.jpg"), file("v1.mp4"), file("c.jpg"), file("v2.mp4"))

    @Test
    fun withoutLimitItFollowsTheList() {
        val plan = CarouselPlan(mixed, 0)
        assertEquals(1, plan.next(0, 0))
        assertEquals(3, plan.next(2, 0))
        assertEquals(0, plan.next(4, 0))
    }

    @Test
    fun onlyImagesOrOnlyVideosFollowTheList() {
        val images = listOf(file("a.jpg"), file("b.jpg"))
        assertEquals(1, CarouselPlan(images, 60_000).next(0, 0))
        assertEquals(0, CarouselPlan(images, 60_000).next(1, 0))
        val videos = listOf(file("a.mp4"), file("b.mp4"))
        assertEquals(1, CarouselPlan(videos, 60_000).next(0, 0))
    }

    @Test
    fun imagesLoopUntilTheTimeIsOverThenAllVideosRun() {
        val plan = CarouselPlan(mixed, 100_000)
        plan.onShown(0, 0)
        assertEquals(1, plan.next(0, 10_000))
        assertEquals(3, plan.next(1, 20_000))
        assertEquals(0, plan.next(3, 30_000))
        assertEquals(2, plan.next(1, 100_000))
        assertEquals(4, plan.next(2, 150_000))
        assertEquals(0, plan.next(4, 200_000))
    }

    @Test
    fun theTimeStartsAgainAfterTheVideos() {
        val plan = CarouselPlan(mixed, 100_000)
        plan.onShown(0, 0)
        plan.next(4, 200_000)
        plan.onShown(0, 200_000)
        assertEquals(1, plan.next(0, 250_000))
        assertEquals(2, plan.next(1, 300_000))
    }
}
