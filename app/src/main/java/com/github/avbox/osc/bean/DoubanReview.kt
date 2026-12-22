package com.github.avbox.osc.bean

internal data class DoubanReview(
    val author: String, val date: String, val votes: String, val stars: Int?,
    val title: String, val text: String, val link: String?
)
