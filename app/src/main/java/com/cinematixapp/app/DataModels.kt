package com.cinematixapp.app

import androidx.compose.ui.graphics.Color
import com.cinematixapp.app.ui.theme.CinematixBadgePurple
import com.cinematixapp.app.ui.theme.CinematixBadgeRed

data class Movie(
    val id: Int = 0,
    val title: String = "",
    val posterUrl: String = "",
    val rating: String = "",
    val year: String = "",
    val category: String = "",
    val description: String = "",
    val videoUrl: String = "", // رابط الفيديو
    val isScheduled: Boolean = false, // هل العمل مجدول؟
    val scheduledAt: String = "", // موعد النشر (ISO String)
    val notifyOnPublish: Boolean = false, // هل نرسل إشعار؟
    val badges: List<Badge> = emptyList()
)

data class CountdownState(
    val days: Long = 0,
    val hours: Long = 0,
    val minutes: Long = 0,
    val seconds: Long = 0,
    val isFinished: Boolean = false,
    val progress: Float = 0f // نسبة التقدم للوقت المتبقي
)

data class Badge(
    val text: String,
    val backgroundColor: Color
)

data class MovieSection(
    val title: String,
    val movies: List<Movie>
)

val sampleMovies = listOf(
    Movie(
        id = 1,
        title = "اللعبة",
        posterUrl = "https://image.tmdb.org/t/p/w500/74xTEgt7R36Fpooo50r9T6f4uC3.jpg",
        rating = "3.5",
        year = "2026",
        category = "دراما | كوميديا | عائلي",
        description = "تدور أحداث المسلسل حول شخصية مدير فندق يدعى \"وسيم\" يتعرض خلال عمله للعديد من المواقف الكوميدية مع جهات سياحية وغيرها",
        badges = listOf(Badge("TV-PG", Color.DarkGray))
    ),
    Movie(2, "Inception", "https://image.tmdb.org/t/p/w500/9gk7Fn9sVAsS9Te6B1M1uCcQYmB.jpg", "8.8", "2010", "Sci-Fi"),
    Movie(3, "Interstellar", "https://image.tmdb.org/t/p/w500/gEU2QniE6E77NI6lCU6MxlNBvIx.jpg", "8.6", "2014", "Drama", description = "", badges = listOf(Badge("جديد", CinematixBadgeRed))),
    Movie(4, "Top Gun: Maverick", "https://image.tmdb.org/t/p/w500/62HCnUTziyMC9hXnaqUvI3MkgvV.jpg", "8.3", "2022", "Action", description = "", badges = listOf(Badge("حصرية", CinematixBadgePurple)))
)

val sampleSections = listOf(
    MovieSection("أحدث الإضافات", sampleMovies),
    MovieSection("مسلسلات عربية", sampleMovies.shuffled()),
    MovieSection("أفلام أجنبية", sampleMovies.reversed())
)
