package com.github.avbox.osc.ui

class DetailDisplayTest {
    @org.junit.Test fun ratings() {
        check(tmdbDisplayScore(76.0) == 7.6)
        check(tmdbDisplayScore(8.4) == 8.4)
        check(tmdbDisplayScore(0.0) == null && tmdbDisplayScore(101.0) == null)
    }
    @org.junit.Test fun adjacentCardsStayOffscreenAtRest() {
        for (width in 320..1440) {
            val inset = 16
            val gap = inset + 1
            val card = episodeCardWidthPx(width - 2 * inset, gap, 24)
            check(inset + 2 * (card + gap) >= width)
            check(inset - gap <= 0)
        }
    }
    @org.junit.Test fun twoCompleteCardsFitOneRow() {
        for (width in listOf(288, 425, 1024, 1149, 2560)) {
            check(episodeCardWidthPx(width, 35, 1) == width)
            for (count in listOf(2, 3, 24, 101)) {
                val card = episodeCardWidthPx(width, 35, count)
                check(width - (2 * card + 35) in 0..1)
            }
        }
    }
}
