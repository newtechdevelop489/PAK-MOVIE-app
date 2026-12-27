package com.example.ui.util

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ZpwWindowClass(val label: String) {
    Compact("Compact (Mobile)"),
    Medium("Medium (Tablet / Foldable)"),
    Expanded("Expanded (Desktop / Large Tablet)")
}

fun windowClassForWidth(maxWidth: Dp): ZpwWindowClass = when {
    maxWidth < 600.dp -> ZpwWindowClass.Compact
    maxWidth < 840.dp -> ZpwWindowClass.Medium
    else -> ZpwWindowClass.Expanded
}

fun horizontalContentPadding(windowClass: ZpwWindowClass): Dp = when (windowClass) {
    ZpwWindowClass.Compact -> 16.dp
    ZpwWindowClass.Medium -> 24.dp
    ZpwWindowClass.Expanded -> 36.dp
}

fun adaptiveGridColumns(windowClass: ZpwWindowClass): Int = when (windowClass) {
    ZpwWindowClass.Compact -> 2
    ZpwWindowClass.Medium -> 3
    ZpwWindowClass.Expanded -> 5
}

fun adaptivePosterColumns(windowClass: ZpwWindowClass): Int = when (windowClass) {
    ZpwWindowClass.Compact -> 3
    ZpwWindowClass.Medium -> 4
    ZpwWindowClass.Expanded -> 5
}
