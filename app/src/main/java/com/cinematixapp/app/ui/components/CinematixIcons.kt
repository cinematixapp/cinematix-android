package com.cinematixapp.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * iOS SF Symbols style icons for Cinematix app navigation and UI.
 * Designed with Apple SF Symbols design system principles:
 * smooth rounded joins, thin elegant strokes, and precise filled/outlined variants.
 */
object CinematixIcons {

    private fun defaultBuilder(name: String): ImageVector.Builder = ImageVector.Builder(
        name = "CinematixIcons.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    )

    // --- 1. House / Home (Enlarged & Shifted Down Towards Text) ---
    val House: ImageVector by lazy {
        defaultBuilder("House").apply {
            // Part 1: Floating Roof with clean non-overlapping chimney
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Chimney on right (Starts exactly at roof angle without piercing through)
                moveTo(16.8f, 7.8f)
                lineTo(16.8f, 4.6f)
                lineTo(19.4f, 4.6f)
                lineTo(19.4f, 9.8f)

                // Floating Chevron Roof
                moveTo(2.0f, 12.0f)
                lineTo(12.0f, 4.2f)
                lineTo(22.0f, 12.0f)
            }

            // Part 2: Detached House Body with Door (Shifted Down)
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Body Walls & Floor
                moveTo(4.4f, 13.0f)
                lineTo(4.4f, 21.8f)
                curveTo(4.4f, 22.8f, 5.2f, 23.6f, 6.4f, 23.6f)
                lineTo(9.6f, 23.6f)

                // Door Loop
                lineTo(9.6f, 16.2f)
                curveTo(9.6f, 15.2f, 10.4f, 14.5f, 11.4f, 14.5f)
                lineTo(12.6f, 14.5f)
                curveTo(13.6f, 14.5f, 14.4f, 15.2f, 14.4f, 16.2f)
                lineTo(14.4f, 23.6f)

                // Right Bottom Floor & Wall
                lineTo(17.6f, 23.6f)
                curveTo(18.8f, 23.6f, 19.6f, 22.8f, 19.6f, 21.8f)
                lineTo(19.6f, 13.0f)
            }
        }.build()
    }

    val HouseFill: ImageVector by lazy {
        defaultBuilder("HouseFill").apply {
            // Part 1: Floating Roof + Attached Chimney (Larger & Shifted Down)
            path(fill = SolidColor(Color.White)) {
                // Chimney attached to roof cleanly
                moveTo(16.8f, 4.5f)
                curveTo(16.8f, 3.8f, 17.3f, 3.4f, 18.0f, 3.4f)
                lineTo(19.6f, 3.4f)
                curveTo(20.3f, 3.4f, 20.8f, 3.8f, 20.8f, 4.5f)
                lineTo(20.8f, 10.8f)
                lineTo(16.8f, 7.6f)
                close()

                // Floating Rounded Overhang Roof
                moveTo(10.8f, 3.4f)
                curveTo(11.5f, 2.8f, 12.5f, 2.8f, 13.2f, 3.4f)
                lineTo(23.0f, 11.4f)
                curveTo(23.7f, 12.0f, 23.7f, 12.9f, 23.1f, 13.6f)
                curveTo(22.5f, 14.2f, 21.6f, 14.2f, 20.9f, 13.6f)
                lineTo(12.0f, 6.3f)
                lineTo(3.1f, 13.6f)
                curveTo(2.4f, 14.2f, 1.5f, 14.2f, 0.9f, 13.6f)
                curveTo(0.3f, 12.9f, 0.3f, 12.0f, 1.0f, 11.4f)
                lineTo(10.8f, 3.4f)
                close()
            }

            // Part 2: Detached House Body with Centered Door (Reaches Y=23.6 for zero bottom gap)
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                // Outer Body
                moveTo(12.0f, 9.0f)
                lineTo(20.2f, 15.2f)
                lineTo(20.2f, 21.8f)
                curveTo(20.2f, 23.0f, 19.0f, 23.6f, 17.4f, 23.6f)
                lineTo(6.6f, 23.6f)
                curveTo(5.0f, 23.6f, 3.8f, 23.0f, 3.8f, 21.8f)
                lineTo(3.8f, 15.2f)
                lineTo(12.0f, 9.0f)
                close()

                // Centered Door / Window Cutout
                moveTo(9.4f, 16.0f)
                curveTo(9.4f, 14.9f, 10.2f, 14.0f, 11.2f, 14.0f)
                lineTo(12.8f, 14.0f)
                curveTo(13.8f, 14.0f, 14.6f, 14.9f, 14.6f, 16.0f)
                lineTo(14.6f, 21.2f)
                curveTo(14.6f, 22.0f, 13.8f, 22.6f, 12.8f, 22.6f)
                lineTo(11.2f, 22.6f)
                curveTo(10.2f, 22.6f, 9.4f, 22.0f, 9.4f, 21.2f)
                close()
            }
        }.build()
    }

    // --- 2. Movies / Modern Cinema Clapperboard (iOS SF Symbol: clapperboard / movieclapper) ---
    val Film: ImageVector by lazy {
        defaultBuilder("Film").apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Lower Main Board
                moveTo(4f, 9.5f)
                lineTo(20f, 9.5f)
                curveTo(21.1f, 9.5f, 22f, 10.4f, 22f, 11.5f)
                lineTo(22f, 18.5f)
                curveTo(22f, 19.6f, 21.1f, 20.5f, 20f, 20.5f)
                lineTo(4f, 20.5f)
                curveTo(2.9f, 20.5f, 2f, 19.6f, 2f, 18.5f)
                lineTo(2f, 11.5f)
                curveTo(2f, 10.4f, 2.9f, 9.5f, 4f, 9.5f)
                close()

                // Top Clapper Bar
                moveTo(2f, 8.5f)
                lineTo(22f, 8.5f)
                moveTo(2f, 4.5f)
                lineTo(22f, 4.5f)

                // Stripes on Top Clapper
                moveTo(7f, 4.5f)
                lineTo(5f, 8.5f)
                moveTo(13f, 4.5f)
                lineTo(11f, 8.5f)
                moveTo(19f, 4.5f)
                lineTo(17f, 8.5f)

                // Center Play Symbol
                moveTo(10.5f, 12.5f)
                lineTo(15f, 15f)
                lineTo(10.5f, 17.5f)
                close()
            }
        }.build()
    }

    val FilmFill: ImageVector by lazy {
        defaultBuilder("FilmFill").apply {
            // Main Board Body with Play Button Cutout
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                // Lower Clapper Body
                moveTo(4f, 9.5f)
                lineTo(20f, 9.5f)
                curveTo(21.1f, 9.5f, 22f, 10.4f, 22f, 11.5f)
                lineTo(22f, 18.5f)
                curveTo(22f, 19.6f, 21.1f, 20.5f, 20f, 20.5f)
                lineTo(4f, 20.5f)
                curveTo(2.9f, 20.5f, 2f, 19.6f, 2f, 18.5f)
                lineTo(2f, 11.5f)
                curveTo(2f, 10.4f, 2.9f, 9.5f, 4f, 9.5f)
                close()

                // Play Button Cutout
                moveTo(10.2f, 12.2f)
                lineTo(15.2f, 15f)
                lineTo(10.2f, 17.8f)
                close()
            }

            // Upper Clapper Bar with Diagonal Stripes
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 4f)
                lineTo(20.5f, 4f)
                curveTo(21.3f, 4f, 22f, 4.7f, 22f, 5.5f)
                lineTo(22f, 8f)
                lineTo(2f, 8f)
                lineTo(2f, 5.5f)
                curveTo(2f, 4.7f, 2.7f, 4f, 3.5f, 4f)
                close()

                // Diagonal cut lines
                moveTo(7.5f, 4f)
                lineTo(5.5f, 8f)
                moveTo(13.5f, 4f)
                lineTo(11.5f, 8f)
                moveTo(19.5f, 4f)
                lineTo(17.5f, 8f)
            }
        }.build()
    }

    // --- 3. Tv / Series (iOS SF Symbol: tv / tv.fill) ---
    val Tv: ImageVector by lazy {
        defaultBuilder("Tv").apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // TV Screen
                moveTo(5f, 5f)
                lineTo(19f, 5f)
                curveTo(20.7f, 5f, 22f, 6.3f, 22f, 8f)
                lineTo(22f, 15f)
                curveTo(22f, 16.7f, 20.7f, 18f, 19f, 18f)
                lineTo(5f, 18f)
                curveTo(3.3f, 18f, 2f, 16.7f, 2f, 15f)
                lineTo(2f, 8f)
                curveTo(2f, 6.3f, 3.3f, 5f, 5f, 5f)
                close()

                // TV Feet / Stand
                moveTo(8f, 21f)
                lineTo(16f, 21f)
            }
        }.build()
    }

    val TvFill: ImageVector by lazy {
        defaultBuilder("TvFill").apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(5f, 4.5f)
                lineTo(19f, 4.5f)
                curveTo(20.9f, 4.5f, 22.5f, 6.1f, 22.5f, 8f)
                lineTo(22.5f, 15f)
                curveTo(22.5f, 16.9f, 20.9f, 18.5f, 19f, 18.5f)
                lineTo(5f, 18.5f)
                curveTo(3.1f, 18.5f, 1.5f, 16.9f, 1.5f, 15f)
                lineTo(1.5f, 8f)
                curveTo(1.5f, 6.1f, 3.1f, 4.5f, 5f, 4.5f)
                close()
            }
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(8.5f, 21f)
                lineTo(15.5f, 21f)
            }
        }.build()
    }

    // --- 4. Search / Magnifying Glass (iOS SF Symbol: magnifyingglass) ---
    val MagnifyingGlass: ImageVector by lazy {
        defaultBuilder("MagnifyingGlass").apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10.5f, 4f)
                curveTo(14.1f, 4f, 17f, 6.9f, 17f, 10.5f)
                curveTo(17f, 14.1f, 14.1f, 17f, 10.5f, 17f)
                curveTo(6.9f, 17f, 4f, 14.1f, 4f, 10.5f)
                curveTo(4f, 6.9f, 6.9f, 4f, 10.5f, 4f)
                close()

                // Handle
                moveTo(15.2f, 15.2f)
                lineTo(20f, 20f)
            }
        }.build()
    }

    val MagnifyingGlassBold: ImageVector by lazy {
        defaultBuilder("MagnifyingGlassBold").apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10.5f, 4f)
                curveTo(14.1f, 4f, 17f, 6.9f, 17f, 10.5f)
                curveTo(17f, 14.1f, 14.1f, 17f, 10.5f, 17f)
                curveTo(6.9f, 17f, 4f, 14.1f, 4f, 10.5f)
                curveTo(4f, 6.9f, 6.9f, 4f, 10.5f, 4f)
                close()

                moveTo(15.2f, 15.2f)
                lineTo(20f, 20f)
            }
        }.build()
    }

    // --- 5. Person Crop Circle / Account (iOS SF Symbol: person.crop.circle / person.crop.circle.fill) ---
    val PersonCropCircle: ImageVector by lazy {
        defaultBuilder("PersonCropCircle").apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Outer circle
                moveTo(12f, 2.5f)
                curveTo(17.2f, 2.5f, 21.5f, 6.8f, 21.5f, 12f)
                curveTo(21.5f, 17.2f, 17.2f, 21.5f, 12f, 21.5f)
                curveTo(6.8f, 21.5f, 2.5f, 17.2f, 2.5f, 12f)
                curveTo(2.5f, 6.8f, 6.8f, 2.5f, 12f, 2.5f)
                close()

                // Head
                moveTo(12f, 7f)
                curveTo(13.4f, 7f, 14.5f, 8.1f, 14.5f, 9.5f)
                curveTo(14.5f, 10.9f, 13.4f, 12f, 12f, 12f)
                curveTo(10.6f, 12f, 9.5f, 10.9f, 9.5f, 9.5f)
                curveTo(9.5f, 8.1f, 10.6f, 7f, 12f, 7f)
                close()

                // Shoulders
                moveTo(6.8f, 18.2f)
                curveTo(7.8f, 15.7f, 9.7f, 14.5f, 12f, 14.5f)
                curveTo(14.3f, 14.5f, 16.2f, 15.7f, 17.2f, 18.2f)
            }
        }.build()
    }

    val PersonCropCircleFill: ImageVector by lazy {
        defaultBuilder("PersonCropCircleFill").apply {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                // Outer Circle
                moveTo(12f, 2f)
                curveTo(17.5f, 2f, 22f, 6.5f, 22f, 12f)
                curveTo(22f, 17.5f, 17.5f, 22f, 12f, 22f)
                curveTo(6.5f, 22f, 2f, 17.5f, 2f, 12f)
                curveTo(2f, 6.5f, 6.5f, 2f, 12f, 2f)
                close()

                // Cutout Head
                moveTo(12f, 6.8f)
                curveTo(10.5f, 6.8f, 9.2f, 8.1f, 9.2f, 9.6f)
                curveTo(9.2f, 11.1f, 10.5f, 12.4f, 12f, 12.4f)
                curveTo(13.5f, 12.4f, 14.8f, 11.1f, 14.8f, 9.6f)
                curveTo(14.8f, 8.1f, 13.5f, 6.8f, 12f, 6.8f)
                close()

                // Cutout Shoulders
                moveTo(6.5f, 18.5f)
                curveTo(7.6f, 15.6f, 9.6f, 14.2f, 12f, 14.2f)
                curveTo(14.4f, 14.2f, 16.4f, 15.6f, 17.5f, 18.5f)
                curveTo(16f, 19.8f, 14.1f, 20.5f, 12f, 20.5f)
                curveTo(9.9f, 20.5f, 8f, 19.8f, 6.5f, 18.5f)
                close()
            }
        }.build()
    }

    // --- 6. Moon Stars / Ramadan (iOS SF Symbol: moon.stars) ---
    val MoonStars: ImageVector by lazy {
        defaultBuilder("MoonStars").apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Crescent Moon
                moveTo(12.5f, 3.5f)
                curveTo(7.5f, 3.5f, 3.5f, 7.5f, 3.5f, 12.5f)
                curveTo(3.5f, 17.5f, 7.5f, 21.5f, 12.5f, 21.5f)
                curveTo(15.8f, 21.5f, 18.7f, 19.7f, 20.2f, 17f)
                curveTo(15.5f, 17f, 11.8f, 13.3f, 11.8f, 8.6f)
                curveTo(11.8f, 6.6f, 12.5f, 4.8f, 13.7f, 3.4f)
                curveTo(13.3f, 3.4f, 12.9f, 3.5f, 12.5f, 3.5f)
                close()
            }
            // Star 1
            path(fill = SolidColor(Color.White)) {
                moveTo(19f, 3.5f)
                lineTo(19.5f, 4.8f)
                lineTo(20.8f, 5.3f)
                lineTo(19.5f, 5.8f)
                lineTo(19f, 7.1f)
                lineTo(18.5f, 5.8f)
                lineTo(17.2f, 5.3f)
                lineTo(18.5f, 4.8f)
                close()
            }
            // Star 2
            path(fill = SolidColor(Color.White)) {
                moveTo(15f, 9f)
                lineTo(15.4f, 10f)
                lineTo(16.4f, 10.4f)
                lineTo(15.4f, 10.8f)
                lineTo(15f, 11.8f)
                lineTo(14.6f, 10.8f)
                lineTo(13.6f, 10.4f)
                lineTo(14.6f, 10f)
                close()
            }
        }.build()
    }

    // --- 7. Sparkles / Kids (iOS SF Symbol: sparkles / face.smiling) ---
    val Sparkles: ImageVector by lazy {
        defaultBuilder("Sparkles").apply {
            // Main Center Sparkle
            path(fill = SolidColor(Color.White)) {
                moveTo(11.5f, 3.5f)
                curveTo(11.5f, 7.5f, 9.5f, 9.5f, 5.5f, 9.5f)
                curveTo(9.5f, 9.5f, 11.5f, 11.5f, 11.5f, 15.5f)
                curveTo(11.5f, 11.5f, 13.5f, 9.5f, 17.5f, 9.5f)
                curveTo(13.5f, 9.5f, 11.5f, 7.5f, 11.5f, 3.5f)
                close()
            }
            // Small Top Right Sparkle
            path(fill = SolidColor(Color.White)) {
                moveTo(18.5f, 13.5f)
                curveTo(18.5f, 15.5f, 17.5f, 16.5f, 15.5f, 16.5f)
                curveTo(17.5f, 16.5f, 18.5f, 17.5f, 18.5f, 19.5f)
                curveTo(18.5f, 17.5f, 19.5f, 16.5f, 21.5f, 16.5f)
                curveTo(19.5f, 16.5f, 18.5f, 15.5f, 18.5f, 13.5f)
                close()
            }
            // Small Bottom Left Sparkle
            path(fill = SolidColor(Color.White)) {
                moveTo(5f, 16.5f)
                curveTo(5f, 17.8f, 4.2f, 18.5f, 3f, 18.5f)
                curveTo(4.2f, 18.5f, 5f, 19.2f, 5f, 20.5f)
                curveTo(5f, 19.2f, 5.8f, 18.5f, 7f, 18.5f)
                curveTo(5.8f, 18.5f, 5f, 17.8f, 5f, 16.5f)
                close()
            }
        }.build()
    }

    // --- 8. Calendar / Coming Soon (iOS SF Symbol: calendar) ---
    val Calendar: ImageVector by lazy {
        defaultBuilder("Calendar").apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Calendar Outline Box
                moveTo(5f, 5f)
                lineTo(19f, 5f)
                curveTo(20.7f, 5f, 22f, 6.3f, 22f, 8f)
                lineTo(22f, 18f)
                curveTo(22f, 19.7f, 20.7f, 21f, 19f, 21f)
                lineTo(5f, 21f)
                curveTo(3.3f, 21f, 2f, 19.7f, 2f, 18f)
                lineTo(2f, 8f)
                curveTo(2f, 6.3f, 3.3f, 5f, 5f, 5f)
                close()

                // Top Header Line
                moveTo(2f, 9.5f)
                lineTo(22f, 9.5f)

                // Binder rings
                moveTo(7f, 3f)
                lineTo(7f, 6f)
                moveTo(17f, 3f)
                lineTo(17f, 6f)
            }
            // Calendar grid dots
            path(fill = SolidColor(Color.White)) {
                // Dot 1
                moveTo(7.5f, 12f)
                lineTo(9.5f, 12f)
                lineTo(9.5f, 14f)
                lineTo(7.5f, 14f)
                close()
                // Dot 2
                moveTo(11f, 12f)
                lineTo(13f, 12f)
                lineTo(13f, 14f)
                lineTo(11f, 14f)
                close()
                // Dot 3
                moveTo(14.5f, 12f)
                lineTo(16.5f, 12f)
                lineTo(16.5f, 14f)
                lineTo(14.5f, 14f)
                close()
                // Dot 4
                moveTo(7.5f, 15.5f)
                lineTo(9.5f, 15.5f)
                lineTo(9.5f, 17.5f)
                lineTo(7.5f, 17.5f)
                close()
                // Dot 5
                moveTo(11f, 15.5f)
                lineTo(13f, 15.5f)
                lineTo(13f, 17.5f)
                lineTo(11f, 17.5f)
                close()
                // Dot 6
                moveTo(14.5f, 15.5f)
                lineTo(16.5f, 15.5f)
                lineTo(16.5f, 17.5f)
                lineTo(14.5f, 17.5f)
                close()
            }
        }.build()
    }

    // --- 9. Plus Circle / Request Content (iOS SF Symbol: plus.circle) ---
    val PlusCircle: ImageVector by lazy {
        defaultBuilder("PlusCircle").apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Circle
                moveTo(12f, 2.5f)
                curveTo(17.2f, 2.5f, 21.5f, 6.8f, 21.5f, 12f)
                curveTo(21.5f, 17.2f, 17.2f, 21.5f, 12f, 21.5f)
                curveTo(6.8f, 21.5f, 2.5f, 17.2f, 2.5f, 12f)
                curveTo(2.5f, 6.8f, 6.8f, 2.5f, 12f, 2.5f)
                close()

                // Plus Lines
                moveTo(12f, 7.5f)
                lineTo(12f, 16.5f)
                moveTo(7.5f, 12f)
                lineTo(16.5f, 12f)
            }
        }.build()
    }

    // --- 10. Bell / Notifications (iOS SF Symbol: bell) ---
    val Bell: ImageVector by lazy {
        defaultBuilder("Bell").apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Bell Body
                moveTo(12f, 3.5f)
                curveTo(9.2f, 3.5f, 7f, 5.7f, 7f, 8.5f)
                lineTo(7f, 13f)
                curveTo(7f, 14.5f, 5.5f, 15.5f, 4.5f, 16.5f)
                lineTo(19.5f, 16.5f)
                curveTo(18.5f, 15.5f, 17f, 14.5f, 17f, 13f)
                lineTo(17f, 8.5f)
                curveTo(17f, 5.7f, 14.8f, 3.5f, 12f, 3.5f)
                close()

                // Clapper
                moveTo(9.8f, 18.5f)
                curveTo(10.2f, 19.9f, 11f, 20.8f, 12f, 20.8f)
                curveTo(13f, 20.8f, 13.8f, 19.9f, 14.2f, 18.5f)
            }
        }.build()
    }

    // --- 11. Bookmark / Playlist (iOS SF Symbol: bookmark) ---
    val Bookmark: ImageVector by lazy {
        defaultBuilder("Bookmark").apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.5f, 3.5f)
                lineTo(17.5f, 3.5f)
                curveTo(18.6f, 3.5f, 19.5f, 4.4f, 19.5f, 5.5f)
                lineTo(19.5f, 21f)
                lineTo(12f, 16.5f)
                lineTo(4.5f, 21f)
                lineTo(4.5f, 5.5f)
                curveTo(4.5f, 4.4f, 5.4f, 3.5f, 6.5f, 3.5f)
                close()
            }
        }.build()
    }

    // ------------------------------------------------------------------
    // أيقونات الشريط السفلي: أشكال Cupertino Icons مأخوذة من ملف الخط نفسه،
    // لا مرسومة باليد. مسارات TrueType حُوِّلت كما هي إلى pathData بمقياس
    // واحد لكل الأيقونات (22/512 من الـem) ومتمركزة في مربع 24×24، فالفرق
    // بين أيقونة وأخرى هو فرق الخط نفسه.
    //
    // الخط: cupertino_icons 1.0.9 — رخصة MIT، Copyright (c) 2016 Vladimir
    // Kharlampidi. لا اعتماد على الخط في وقت التشغيل: الأشكال هنا مسارات
    // ثابتة، فالملف لا يُحمَّل ولا يُشحن.
    //
    // الشكل المفرّغ لغير المختار، والمصمت للمختار — وهو أسلوب الكروان.
    // ------------------------------------------------------------------
    private fun cupertino(name: String, pathData: String): ImageVector =
        ImageVector.Builder(
            name = "CinematixIcons.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(
            pathData = addPathNodes(pathData),
            fill = SolidColor(Color.Black)
        ).build()

    /** house — U+F447 */
    val NavHouse: ImageVector by lazy { cupertino("NavHouse", "M5.96 21.67Q3.86 21.67 3.86 19.65V11.27L2.7 12.34Q2.4 12.64 2.01 12.64Q1.24 12.64 1.24 11.91Q1.24 11.57 1.49 11.31L10.9 2.76Q11.33 2.33 11.98 2.33Q12.62 2.33 13.1 2.76L16.75 6.11V2.98Q16.75 2.33 17.39 2.33H18.6Q19.28 2.33 19.28 2.98V8.39L22.46 11.31Q22.76 11.61 22.76 11.91Q22.76 12.21 22.53 12.43Q22.29 12.64 21.95 12.64Q21.69 12.64 21.3 12.34L20.1 11.23V19.65Q20.1 21.67 18.04 21.67ZM14.64 14.11V20.21H17.74Q18.64 20.21 18.64 19.26V9.89L12.32 4.14Q12.19 4.01 11.98 4.01Q11.81 4.01 11.68 4.14L5.36 9.89V19.26Q5.36 20.21 6.26 20.21H9.31V14.11Q9.31 13.38 10.04 13.38H13.96Q14.64 13.38 14.64 14.11Z") }

    /** house_fill — U+F6CA */
    val NavHouseFill: ImageVector by lazy { cupertino("NavHouseFill", "M1.24 11.91Q1.24 11.57 1.49 11.31L10.9 2.76Q11.38 2.33 11.98 2.33Q12.67 2.33 13.1 2.76L16.75 6.11V2.98Q16.75 2.33 17.44 2.33H18.64Q19.28 2.33 19.28 2.98V8.43L22.46 11.31Q22.76 11.61 22.76 11.91Q22.76 12.21 22.53 12.43Q22.29 12.64 21.95 12.64Q21.6 12.64 21.3 12.34L12.32 4.14Q12.15 4.01 11.98 4.01Q11.81 4.01 11.68 4.14L2.7 12.34Q2.4 12.64 2.01 12.64Q1.24 12.64 1.24 11.91ZM3.86 19.65V12.95L11.68 5.9Q11.94 5.73 11.98 5.73Q12.15 5.73 12.28 5.86L20.1 12.9V19.65Q20.1 21.67 18.04 21.67H14.34V15.14Q14.34 14.45 13.61 14.45H10.39Q9.66 14.45 9.66 15.14V21.67H5.96Q4.97 21.67 4.42 21.13Q3.86 20.59 3.86 19.65Z") }

    /** film — U+F66B */
    val NavFilm: ImageVector by lazy { cupertino("NavFilm", "M2.38 20.51Q1.13 20.51 1.13 19.22V4.78Q1.13 3.49 2.38 3.49H21.62Q22.87 3.49 22.87 4.78V19.22Q22.87 20.51 21.62 20.51ZM3.06 6.54H4.14Q4.61 6.54 4.61 6.11V5.08Q4.61 4.61 4.14 4.61H3.06Q2.59 4.61 2.59 5.08V6.11Q2.59 6.54 3.06 6.54ZM19.73 6.54H20.85Q21.32 6.54 21.32 6.11V5.08Q21.32 4.61 20.85 4.61H19.73Q19.26 4.61 19.26 5.08V6.11Q19.26 6.54 19.73 6.54ZM6.67 11.31H17.24Q17.76 11.31 17.76 10.8V5.38Q17.76 4.87 17.24 4.87H6.67Q6.16 4.87 6.16 5.38V10.8Q6.16 11.31 6.67 11.31ZM3.06 9.77H4.14Q4.61 9.77 4.61 9.34V8.3Q4.61 7.79 4.14 7.79H3.06Q2.59 7.79 2.59 8.3V9.34Q2.59 9.77 3.06 9.77ZM19.73 9.77H20.85Q21.32 9.77 21.32 9.34V8.3Q21.32 7.79 20.85 7.79H19.73Q19.26 7.79 19.26 8.3V9.34Q19.26 9.77 19.73 9.77ZM3.06 12.99H4.14Q4.61 12.99 4.61 12.52V11.48Q4.61 11.01 4.14 11.01H3.06Q2.59 11.01 2.59 11.48V12.52Q2.59 12.99 3.06 12.99ZM19.73 12.99H20.85Q21.32 12.99 21.32 12.52V11.48Q21.32 11.01 20.85 11.01H19.73Q19.26 11.01 19.26 11.48V12.52Q19.26 12.99 19.73 12.99ZM6.67 19.13H17.24Q17.76 19.13 17.76 18.62V13.25Q17.76 12.73 17.24 12.73H6.67Q6.16 12.73 6.16 13.25V18.62Q6.16 19.13 6.67 19.13ZM3.06 16.21H4.14Q4.61 16.21 4.61 15.74V14.71Q4.61 14.23 4.14 14.23H3.06Q2.59 14.23 2.59 14.71V15.74Q2.59 16.21 3.06 16.21ZM19.73 16.21H20.85Q21.32 16.21 21.32 15.74V14.71Q21.32 14.23 20.85 14.23H19.73Q19.26 14.23 19.26 14.71V15.74Q19.26 16.21 19.73 16.21ZM3.06 19.39H4.14Q4.61 19.39 4.61 18.96V17.93Q4.61 17.46 4.14 17.46H3.06Q2.59 17.46 2.59 17.93V18.96Q2.59 19.39 3.06 19.39ZM19.73 19.39H20.85Q21.32 19.39 21.32 18.96V17.93Q21.32 17.46 20.85 17.46H19.73Q19.26 17.46 19.26 17.93V18.96Q19.26 19.39 19.73 19.39Z") }

    /** film_fill — U+F66C */
    val NavFilmFill: ImageVector by lazy { cupertino("NavFilmFill", "M3.71 20.46Q1.04 20.46 1.04 17.84V6.16Q1.04 3.54 3.71 3.54H20.29Q22.96 3.54 22.96 6.16V17.84Q22.96 20.46 20.29 20.46ZM3.71 19H20.29Q21.5 19 21.5 17.76V6.24Q21.5 5 20.29 5H3.71Q2.5 5 2.5 6.24V17.76Q2.5 19 3.71 19ZM3.75 7.14V6.37Q3.75 5.98 4.18 5.98H5.04Q5.43 5.98 5.43 6.37V7.14Q5.43 7.53 5.04 7.53H4.18Q3.75 7.53 3.75 7.14ZM18.62 7.14V6.37Q18.62 5.98 19 5.98H19.86Q20.25 5.98 20.25 6.37V7.14Q20.25 7.53 19.86 7.53H19Q18.62 7.53 18.62 7.14ZM6.76 10.88V6.46Q6.76 6.03 7.19 6.03H16.81Q17.24 6.03 17.24 6.46V10.88Q17.24 11.31 16.81 11.31H7.19Q6.76 11.31 6.76 10.88ZM3.75 9.77V8.99Q3.75 8.61 4.18 8.61H5.04Q5.43 8.61 5.43 8.99V9.77Q5.43 10.15 5.04 10.15H4.18Q3.75 10.15 3.75 9.77ZM18.62 9.77V8.99Q18.62 8.61 19 8.61H19.86Q20.25 8.61 20.25 8.99V9.77Q20.25 10.15 19.86 10.15H19Q18.62 10.15 18.62 9.77ZM3.75 12.39V11.61Q3.75 11.23 4.18 11.23H5.04Q5.43 11.23 5.43 11.61V12.39Q5.43 12.77 5.04 12.77H4.18Q3.75 12.77 3.75 12.39ZM18.62 12.39V11.61Q18.62 11.23 19 11.23H19.86Q20.25 11.23 20.25 11.61V12.39Q20.25 12.77 19.86 12.77H19Q18.62 12.77 18.62 12.39ZM6.76 17.54V13.16Q6.76 12.73 7.19 12.73H16.81Q17.24 12.73 17.24 13.16V17.54Q17.24 17.97 16.81 17.97H7.19Q6.76 17.97 6.76 17.54ZM3.75 15.01V14.23Q3.75 13.85 4.18 13.85H5.04Q5.43 13.85 5.43 14.23V15.01Q5.43 15.39 5.04 15.39H4.18Q3.75 15.39 3.75 15.01ZM18.62 15.01V14.23Q18.62 13.85 19 13.85H19.86Q20.25 13.85 20.25 14.23V15.01Q20.25 15.39 19.86 15.39H19Q18.62 15.39 18.62 15.01ZM3.75 17.63V16.86Q3.75 16.47 4.18 16.47H5.04Q5.43 16.47 5.43 16.86V17.63Q5.43 18.02 5.04 18.02H4.18Q3.75 18.02 3.75 17.63ZM18.62 17.63V16.86Q18.62 16.47 19 16.47H19.86Q20.25 16.47 20.25 16.86V17.63Q20.25 18.02 19.86 18.02H19Q18.62 18.02 18.62 17.63Z") }

    /** tv — U+F881 */
    val NavTv: ImageVector by lazy { cupertino("NavTv", "M3.15 17.37Q1 17.37 1 15.22V5.68Q1 3.54 3.15 3.54H20.85Q23 3.54 23 5.68V15.22Q23 17.37 20.85 17.37ZM3.15 16.04H20.85Q21.67 16.04 21.67 15.22V5.68Q21.67 4.87 20.85 4.87H3.15Q2.33 4.87 2.33 5.68V15.22Q2.33 16.04 3.15 16.04ZM17.29 20.46H6.71Q6.41 20.46 6.18 20.25Q5.94 20.04 5.94 19.69Q5.94 19.35 6.18 19.13Q6.41 18.92 6.71 18.92H17.29Q17.59 18.92 17.82 19.13Q18.06 19.35 18.06 19.69Q18.06 20.04 17.82 20.25Q17.59 20.46 17.29 20.46Z") }

    /** tv_fill — U+F884 */
    val NavTvFill: ImageVector by lazy { cupertino("NavTvFill", "M3.15 17.37Q1 17.37 1 15.22V5.68Q1 3.54 3.15 3.54H20.85Q23 3.54 23 5.68V15.22Q23 17.37 20.85 17.37ZM17.29 20.46H6.71Q6.41 20.46 6.18 20.25Q5.94 20.04 5.94 19.69Q5.94 19.35 6.18 19.13Q6.41 18.92 6.71 18.92H17.29Q17.59 18.92 17.82 19.13Q18.06 19.35 18.06 19.69Q18.06 20.04 17.82 20.25Q17.59 20.46 17.29 20.46Z") }

    /** search_circle — U+F7CC (الخط لا يحمل عدسة مفرّغة مصمتة؛ الزوج الدائري هو الوحيد، وهو نفس نمط الكروان في تبويبه الخامس) */
    val NavSearch: ImageVector by lazy { cupertino("NavSearch", "M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM6.48 17.54Q8.76 19.82 12.02 19.82Q15.29 19.82 17.56 17.54Q19.84 15.27 19.84 12Q19.84 8.73 17.54 6.46Q15.24 4.18 11.98 4.18Q8.71 4.18 6.46 6.46Q4.2 8.73 4.2 12Q4.2 15.27 6.48 17.54ZM11.03 14.54Q9.57 14.54 8.54 13.48Q7.51 12.43 7.51 10.97Q7.51 9.51 8.54 8.48Q9.57 7.45 11.03 7.45Q12.49 7.45 13.55 8.48Q14.6 9.51 14.6 10.97Q14.6 12.04 13.96 13.03L16.23 15.31Q16.45 15.52 16.45 15.78Q16.45 16.08 16.25 16.28Q16.06 16.47 15.8 16.47Q15.5 16.47 15.24 16.21L13.01 13.93Q12.15 14.54 11.03 14.54ZM9.27 12.75Q10 13.5 11.03 13.5Q12.06 13.5 12.82 12.75Q13.57 12 13.57 10.97Q13.57 9.94 12.82 9.21Q12.06 8.48 11.03 8.48Q10 8.48 9.27 9.21Q8.54 9.94 8.54 10.97Q8.54 12 9.27 12.75Z") }

    /** search_circle_fill — U+F7CD */
    val NavSearchFill: ImageVector by lazy { cupertino("NavSearchFill", "M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM11.03 14.54Q12.11 14.54 12.97 13.93L15.24 16.21Q15.5 16.47 15.8 16.47Q16.06 16.47 16.25 16.28Q16.45 16.08 16.45 15.78Q16.45 15.52 16.23 15.31L13.91 13.03Q14.6 12.13 14.6 10.97Q14.6 9.51 13.55 8.48Q12.49 7.45 11.03 7.45Q9.57 7.45 8.54 8.48Q7.51 9.51 7.51 10.97Q7.51 12.43 8.54 13.48Q9.57 14.54 11.03 14.54ZM9.27 12.75Q8.54 12 8.54 10.97Q8.54 9.94 9.27 9.21Q10 8.48 11.03 8.48Q12.06 8.48 12.82 9.21Q13.57 9.94 13.57 10.97Q13.57 12 12.82 12.75Q12.06 13.5 11.03 13.5Q10 13.5 9.27 12.75Z") }

    /** person — U+F47D */
    val NavPerson: ImageVector by lazy { cupertino("NavPerson", "M14.81 10.73Q13.63 12 12 12Q10.37 12 9.21 10.73Q8.05 9.46 8.05 7.7Q8.05 5.94 9.21 4.72Q10.37 3.49 12 3.49Q13.63 3.49 14.81 4.72Q16 5.94 16 7.7Q16 9.46 14.81 10.73ZM12 10.62Q13.03 10.62 13.76 9.77Q14.49 8.91 14.49 7.7Q14.49 6.5 13.76 5.68Q13.03 4.87 12 4.87Q10.97 4.87 10.24 5.68Q9.51 6.5 9.51 7.7Q9.51 8.91 10.26 9.77Q11.01 10.62 12 10.62ZM6.24 20.51Q3.96 20.51 3.96 19.05Q3.96 17.03 6.24 15.09Q8.52 13.16 12 13.16Q15.48 13.16 17.76 15.09Q20.04 17.03 20.04 19.05Q20.04 20.51 17.8 20.51ZM5.77 19.13H18.23Q18.57 19.13 18.57 18.88Q18.57 17.5 16.73 16.02Q14.88 14.54 12 14.54Q9.12 14.54 7.27 16.02Q5.43 17.5 5.43 18.88Q5.43 19.13 5.77 19.13Z") }

    /** person_fill — U+F47E */
    val NavPersonFill: ImageVector by lazy { cupertino("NavPersonFill", "M15.67 7.7Q15.67 9.42 14.58 10.58Q13.48 11.74 11.98 11.74Q10.47 11.74 9.4 10.56Q8.33 9.38 8.33 7.7Q8.33 6.03 9.4 4.87Q10.47 3.71 11.98 3.71Q13.48 3.71 14.58 4.87Q15.67 6.03 15.67 7.7ZM6.22 20.29Q4.24 20.29 4.24 19.05Q4.24 17.07 6.44 15.24Q8.63 13.42 11.98 13.42Q15.33 13.42 17.54 15.24Q19.76 17.07 19.76 19.05Q19.76 20.29 17.78 20.29Z") }

}
