package com.cinematixapp.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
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
}
