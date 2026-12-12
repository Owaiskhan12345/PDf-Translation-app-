package com.example.data.model

data class ReaderBook(
    val id: String,
    val title: String,
    val author: String,
    val category: String,
    val level: String,
    val description: String,
    val sourceType: BookSourceType,
    val pages: List<String>,
    val coverColorHex: Long,
    val sourceLocation: String = ""
)
