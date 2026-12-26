package com.cinematixapp.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * أيقونات التطبيق بأسلوب Cupertino Icons، مأخوذة من ملف الخط نفسه لا مرسومة
 * باليد: مسارات TrueType حُوِّلت كما هي إلى pathData، بمقياس واحد لكل الأيقونات
 * (22/512 من الـem) وكل أيقونة متمركزة في مربع 24×24.
 *
 * الخط: cupertino_icons 1.0.9 — رخصة MIT، Copyright (c) 2016 Vladimir
 * Kharlampidi. لا يُحمَّل الخط في وقت التشغيل ولا يُشحن: الأشكال هنا مسارات
 * ثابتة، فالحجم كله بضعة كيلوبايت من المصدر.
 *
 * الأسماء هنا هي أسماء أيقونات Material التي تحلّ محلها، فالاستبدال في الشاشات
 * كان تبديل اسم لا إعادة تصميم. والأيقونات الاتجاهية (رجوع، مشاركة، قائمة…)
 * تحمل autoMirror فتنقلب في العربية كما كانت AutoMirrored تفعل.
 */
object CupIcons {

    /** AccountCircle — person_crop_circle_fill */
    val AccountCircle: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.AccountCircle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM8.84 10.11Q8.84 11.57 9.77 12.58Q10.69 13.59 12.02 13.59Q13.35 13.59 14.26 12.58Q15.16 11.57 15.16 10.11Q15.16 8.73 14.26 7.72Q13.35 6.71 12.02 6.71Q10.69 6.71 9.77 7.72Q8.84 8.73 8.84 10.11ZM17.61 17.46Q16.96 16.51 15.48 15.82Q14 15.14 12.02 15.14Q10.04 15.14 8.56 15.82Q7.08 16.51 6.39 17.46L6.35 17.59Q8.58 19.95 12.02 19.95Q15.42 19.95 17.65 17.59Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Add — plus */
    val Add: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Add",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M11.18 18.96V12.82H5.21Q4.91 12.82 4.65 12.58Q4.39 12.34 4.39 12Q4.39 11.66 4.65 11.42Q4.91 11.18 5.21 11.18H11.18V5.04Q11.18 4.74 11.42 4.5Q11.66 4.27 12 4.27Q12.34 4.27 12.58 4.5Q12.82 4.74 12.82 5.04V11.18H18.75Q19.09 11.18 19.35 11.44Q19.61 11.7 19.61 12Q19.61 12.3 19.35 12.56Q19.09 12.82 18.75 12.82H12.82V18.96Q12.82 19.26 12.58 19.5Q12.34 19.73 12 19.73Q11.66 19.73 11.42 19.5Q11.18 19.26 11.18 18.96Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Apps — square_grid_twoxtwo_fill */
    val Apps: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Apps",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M14.51 11.23Q12.75 11.23 12.75 9.42V5.34Q12.75 3.54 14.51 3.54H18.72Q20.49 3.54 20.49 5.34V9.42Q20.49 11.23 18.72 11.23ZM5.28 11.23Q3.51 11.23 3.51 9.42V5.34Q3.51 3.54 5.28 3.54H9.49Q11.25 3.54 11.25 5.34V9.42Q11.25 11.23 9.49 11.23ZM5.28 20.46Q3.51 20.46 3.51 18.66V14.54Q3.51 12.77 5.28 12.77H9.49Q11.25 12.77 11.25 14.54V18.66Q11.25 20.46 9.49 20.46ZM14.51 20.46Q12.75 20.46 12.75 18.66V14.54Q12.75 12.77 14.51 12.77H18.72Q20.49 12.77 20.49 14.54V18.66Q20.49 20.46 18.72 20.46Z"), fill = SolidColor(Color.Black)).build()
    }

    /** ArrowBack — chevron_left */
    val ArrowBack: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.ArrowBack",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M15.05 19.73 7.75 12.6Q7.49 12.34 7.49 12Q7.49 11.61 7.75 11.4L15.05 4.27Q15.31 4.01 15.65 4.01Q16 4.01 16.25 4.27Q16.51 4.52 16.51 4.87Q16.51 5.12 16.25 5.47L9.55 12L16.25 18.57Q16.51 18.92 16.51 19.18Q16.51 19.52 16.25 19.76Q16 19.99 15.65 19.99Q15.31 19.99 15.05 19.73Z"), fill = SolidColor(Color.Black)).build()
    }

    /** ArrowDownward — arrow_down */
    val ArrowDownward: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.ArrowDownward",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M11.98 3.32Q12.84 3.32 12.84 4.09V16.25L12.75 18.19L15.5 15.18L17.61 13.12Q17.82 12.9 18.17 12.9Q18.51 12.9 18.75 13.14Q18.98 13.38 18.98 13.72Q18.98 14.02 18.72 14.28L12.62 20.42Q12.37 20.68 11.98 20.68Q11.63 20.68 11.38 20.42L5.28 14.28Q5.02 14.02 5.02 13.72Q5.02 13.38 5.25 13.14Q5.49 12.9 5.79 12.9Q6.18 12.9 6.39 13.12L8.5 15.18L11.25 18.23L11.16 16.25V4.09Q11.16 3.32 11.98 3.32Z"), fill = SolidColor(Color.Black)).build()
    }

    /** ArrowForward — chevron_right */
    val ArrowForward: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.ArrowForward",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M7.49 19.13Q7.49 18.92 7.75 18.57L14.45 12L7.75 5.43Q7.49 5.08 7.49 4.82Q7.49 4.48 7.75 4.24Q8 4.01 8.35 4.01Q8.69 4.01 8.95 4.27L16.21 11.4Q16.51 11.7 16.51 12Q16.51 12.3 16.21 12.6L8.95 19.73Q8.69 19.99 8.35 19.99Q8 19.99 7.75 19.73Q7.49 19.48 7.49 19.13Z"), fill = SolidColor(Color.Black)).build()
    }

    /** ArrowUpward — arrow_up */
    val ArrowUpward: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.ArrowUpward",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M11.98 20.68Q11.16 20.68 11.16 19.91V7.75L11.25 5.77L8.5 8.82L6.39 10.88Q6.18 11.1 5.79 11.1Q5.49 11.1 5.25 10.86Q5.02 10.62 5.02 10.28Q5.02 9.98 5.28 9.72L11.38 3.58Q11.63 3.32 11.98 3.32Q12.37 3.32 12.62 3.58L18.72 9.72Q18.98 9.98 18.98 10.28Q18.98 10.62 18.75 10.86Q18.51 11.1 18.17 11.1Q17.82 11.1 17.61 10.88L15.5 8.82L12.75 5.81L12.84 7.75V19.91Q12.84 20.68 11.98 20.68Z"), fill = SolidColor(Color.Black)).build()
    }

    /** AspectRatio — rectangle_arrow_up_right_arrow_down_left */
    val AspectRatio: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.AspectRatio",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.75 11.31V4.39Q5.75 3.36 6.41 2.72Q7.08 2.07 8.2 2.07H15.8Q16.92 2.07 17.59 2.72Q18.25 3.36 18.25 4.39V5.34H16.88V4.61Q16.88 3.41 15.59 3.41H8.41Q7.17 3.41 7.17 4.61V11.31ZM14.6 6.46H18.42Q19.15 6.46 19.15 7.23V11.05Q19.15 11.61 18.6 11.61Q17.99 11.61 17.99 11.01V9.55L18.04 8.48L17.05 9.51L15.63 10.97Q15.46 11.14 15.16 11.14Q14.47 11.14 14.47 10.45Q14.47 10.24 14.69 10.02L16.1 8.56L17.18 7.57L16.06 7.66H14.64Q14.04 7.66 14.04 7.06Q14.04 6.46 14.6 6.46ZM5.62 17.54Q4.85 17.54 4.85 16.77V12.95Q4.85 12.34 5.45 12.34Q6.05 12.34 6.05 12.99V14.45L5.96 15.52L6.95 14.49L8.41 13.03Q8.58 12.86 8.84 12.86Q9.53 12.86 9.53 13.55Q9.53 13.8 9.36 13.98L7.9 15.44L6.82 16.43L7.94 16.34H9.36Q10 16.34 10 16.94Q10 17.54 9.4 17.54ZM8.24 21.93Q7.12 21.93 6.44 21.26Q5.75 20.59 5.75 19.56V18.66H7.17V19.39Q7.17 20.59 8.41 20.59H15.59Q16.88 20.59 16.88 19.39V12.69H18.25V19.56Q18.25 20.59 17.59 21.26Q16.92 21.93 15.8 21.93Z"), fill = SolidColor(Color.Black)).build()
    }

    /** AutoAwesome — sparkles */
    val AutoAwesome: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.AutoAwesome",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M11.48 5.98Q11.4 5.98 11.31 5.81Q11.1 4.65 10.86 4.42Q10.62 4.18 9.42 3.92Q9.25 3.92 9.25 3.75Q9.25 3.54 9.42 3.54Q10.58 3.32 10.82 3.06Q11.05 2.8 11.31 1.64Q11.4 1.52 11.48 1.52Q11.66 1.52 11.7 1.64Q11.96 2.85 12.17 3.08Q12.39 3.32 13.55 3.54Q13.72 3.54 13.72 3.75Q13.72 3.92 13.55 3.92Q12.39 4.14 12.15 4.37Q11.91 4.61 11.7 5.81Q11.61 5.98 11.48 5.98ZM7.06 12.3Q6.71 12.3 6.71 12Q6.5 10.15 6.11 9.77Q5.73 9.38 3.84 9.08Q3.49 8.99 3.49 8.78Q3.49 8.56 3.79 8.48Q5.73 8.13 6.11 7.72Q6.5 7.32 6.71 5.51Q6.71 5.25 7.06 5.25Q7.36 5.25 7.36 5.51Q7.62 7.4 8.03 7.81Q8.43 8.22 10.32 8.48Q10.58 8.56 10.58 8.78Q10.58 8.99 10.32 9.08Q8.39 9.42 8 9.83Q7.62 10.24 7.36 12.04Q7.36 12.3 7.06 12.3ZM13.29 22.48Q12.86 22.48 12.82 22.1Q12.3 18.32 11.25 17.24Q10.2 16.17 6.46 15.7Q6.03 15.61 6.03 15.27Q6.03 14.88 6.46 14.79Q10.2 14.36 11.27 13.29Q12.34 12.21 12.82 8.43Q12.9 8 13.29 8Q13.63 8 13.72 8.43Q14.19 12.21 15.27 13.29Q16.34 14.36 20.08 14.79Q20.51 14.88 20.51 15.27Q20.51 15.61 20.08 15.7Q16.34 16.12 15.27 17.22Q14.19 18.32 13.72 22.1Q13.63 22.48 13.29 22.48Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Backspace — delete_left */
    val Backspace: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Backspace",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M19.09 20.46H11.1Q9.46 20.46 8.35 19.35L2.89 13.72Q2.03 12.86 2.03 12Q2.03 11.1 2.89 10.24L8.35 4.61Q9.38 3.54 11.1 3.54H19.09Q21.97 3.54 21.97 6.37V17.63Q21.97 20.46 19.09 20.46ZM19.09 19Q20.51 19 20.51 17.54V6.46Q20.51 5 19.09 5H11.05Q10.02 5 9.42 5.6L4.05 11.18Q3.66 11.61 3.66 12Q3.66 12.34 4.05 12.77L9.46 18.32Q10.11 19 11.05 19ZM16.77 15.78Q16.51 15.78 16.3 15.57L13.68 12.99L11.1 15.57Q10.88 15.78 10.62 15.78Q10.32 15.78 10.11 15.57Q9.89 15.35 9.89 15.05Q9.89 14.79 10.11 14.58L12.69 12L10.11 9.42Q9.89 9.21 9.89 8.91Q9.89 8.61 10.11 8.39Q10.32 8.18 10.62 8.18Q10.88 8.18 11.1 8.39L13.68 11.01L16.25 8.39Q16.47 8.18 16.77 8.18Q17.07 8.18 17.29 8.39Q17.5 8.61 17.5 8.91Q17.5 9.16 17.24 9.42L14.66 12L17.24 14.58Q17.5 14.84 17.5 15.05Q17.5 15.35 17.29 15.57Q17.07 15.78 16.77 15.78Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Block — nosign */
    val Block: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Block",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM11.98 4.18Q9.1 4.18 6.95 5.98L17.99 17.03Q19.84 14.84 19.84 12Q19.84 8.73 17.54 6.46Q15.24 4.18 11.98 4.18ZM12.02 19.82Q14.81 19.82 17.05 18.02L6.01 6.97Q4.2 9.21 4.2 12Q4.2 15.27 6.48 17.54Q8.76 19.82 12.02 19.82Z"), fill = SolidColor(Color.Black)).build()
    }

    /** BookmarkBorder — bookmark */
    val BookmarkBorder: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.BookmarkBorder",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.73 21.88Q4.7 21.88 4.7 20.68V5Q4.7 2.12 7.53 2.12H16.43Q19.3 2.12 19.3 5V20.68Q19.3 21.88 18.27 21.88Q17.76 21.88 16.6 20.72L12.13 16.25Q12.04 16.17 12 16.17Q11.96 16.17 11.87 16.25L7.4 20.72Q6.24 21.88 5.73 21.88ZM6.41 19.65 11.53 14.58Q11.74 14.36 12 14.36Q12.26 14.36 12.47 14.58L17.59 19.65Q17.8 19.86 17.8 19.56V5.04Q17.8 3.58 16.38 3.58H7.62Q6.16 3.58 6.16 5.04V19.56Q6.16 19.91 6.41 19.65Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Build — hammer_fill */
    val Build: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Build",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M16.46 3.56 19.08 6.22Q19.81 6.95 19.64 7.64L19.21 9.1L19.9 9.74L20.88 9.66Q21.44 9.57 21.87 10L22.52 10.65Q23.12 11.33 22.6 11.85L19.85 14.6Q19.29 15.16 18.65 14.51L18 13.87Q17.57 13.44 17.66 12.88L17.75 11.89L17.1 11.25L15.68 11.55Q14.87 11.72 14.31 11.16L12.33 9.19Q11.6 8.41 11.95 7.42L12.68 5.49Q10.91 4.2 7.82 5.15Q7.35 5.28 7 4.93Q6.4 4.33 7.05 3.73Q9.07 1.79 11.9 1.82Q14.74 1.84 16.46 3.56ZM1.81 17.99 11.09 9.74 13.62 12.28 5.37 21.52Q4.25 22.81 3.05 21.6L1.72 20.27Q0.56 19.11 1.81 17.99Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Cached — arrow_two_circlepath */
    val Cached: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Cached",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M22.18 11.05Q22.66 11.05 22.79 11.33Q22.91 11.61 22.66 12L20.68 14.79Q20.21 15.48 19.65 14.79L17.67 12Q17.41 11.66 17.54 11.36Q17.67 11.05 18.14 11.05H19.48Q19.13 8.22 17.01 6.35Q14.88 4.48 12 4.48Q8.56 4.48 6.33 7.06Q5.81 7.66 5.25 7.23Q4.65 6.76 5.21 6.11Q7.92 2.98 12 2.98Q15.48 2.98 18.06 5.32Q20.64 7.66 20.98 11.05ZM1.82 12.95Q1.34 12.95 1.21 12.67Q1.09 12.39 1.34 12.04L3.32 9.21Q3.79 8.52 4.31 9.21L6.33 12.04Q6.59 12.39 6.46 12.67Q6.33 12.95 5.86 12.95H4.52Q4.87 15.78 6.99 17.65Q9.12 19.52 12 19.52Q15.48 19.52 17.67 16.98Q18.19 16.38 18.75 16.81Q19.35 17.24 18.83 17.89Q16.12 21.02 12 21.02Q8.56 21.02 5.96 18.68Q3.36 16.34 3.02 12.95Z"), fill = SolidColor(Color.Black)).build()
    }

    /** CalendarMonth — calendar */
    val CalendarMonth: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.CalendarMonth",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.71 20.46Q2.83 20.46 2.83 17.63V6.37Q2.83 3.54 5.71 3.54H18.29Q21.17 3.54 21.17 6.37V17.63Q21.17 20.46 18.29 20.46ZM5.58 19H18.42Q19.71 19 19.71 17.71V9.04Q19.71 7.75 18.42 7.75H5.58Q4.29 7.75 4.29 9.04V17.71Q4.29 19 5.58 19ZM10.22 11.05Q9.79 11.05 9.79 10.62V10.07Q9.79 9.64 10.22 9.64H10.73Q11.16 9.64 11.16 10.07V10.62Q11.16 11.05 10.73 11.05ZM13.27 11.05Q12.84 11.05 12.84 10.62V10.07Q12.84 9.64 13.27 9.64H13.78Q14.26 9.64 14.26 10.07V10.62Q14.26 11.05 13.78 11.05ZM16.32 11.05Q15.89 11.05 15.89 10.62V10.07Q15.89 9.64 16.32 9.64H16.88Q17.31 9.64 17.31 10.07V10.62Q17.31 11.05 16.88 11.05ZM7.12 14.06Q6.69 14.06 6.69 13.63V13.07Q6.69 12.69 7.12 12.69H7.68Q8.11 12.69 8.11 13.07V13.63Q8.11 14.06 7.68 14.06ZM10.22 14.06Q9.79 14.06 9.79 13.63V13.07Q9.79 12.69 10.22 12.69H10.73Q11.16 12.69 11.16 13.07V13.63Q11.16 14.06 10.73 14.06ZM13.27 14.06Q12.84 14.06 12.84 13.63V13.07Q12.84 12.69 13.27 12.69H13.78Q14.26 12.69 14.26 13.07V13.63Q14.26 14.06 13.78 14.06ZM16.32 14.06Q15.89 14.06 15.89 13.63V13.07Q15.89 12.69 16.32 12.69H16.88Q17.31 12.69 17.31 13.07V13.63Q17.31 14.06 16.88 14.06ZM7.12 17.07Q6.69 17.07 6.69 16.64V16.08Q6.69 15.7 7.12 15.7H7.68Q8.11 15.7 8.11 16.08V16.64Q8.11 17.07 7.68 17.07ZM10.22 17.07Q9.79 17.07 9.79 16.64V16.08Q9.79 15.7 10.22 15.7H10.73Q11.16 15.7 11.16 16.08V16.64Q11.16 17.07 10.73 17.07ZM13.27 17.07Q12.84 17.07 12.84 16.64V16.08Q12.84 15.7 13.27 15.7H13.78Q14.26 15.7 14.26 16.08V16.64Q14.26 17.07 13.78 17.07Z"), fill = SolidColor(Color.Black)).build()
    }

    /** CalendarToday — calendar */
    val CalendarToday: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.CalendarToday",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.71 20.46Q2.83 20.46 2.83 17.63V6.37Q2.83 3.54 5.71 3.54H18.29Q21.17 3.54 21.17 6.37V17.63Q21.17 20.46 18.29 20.46ZM5.58 19H18.42Q19.71 19 19.71 17.71V9.04Q19.71 7.75 18.42 7.75H5.58Q4.29 7.75 4.29 9.04V17.71Q4.29 19 5.58 19ZM10.22 11.05Q9.79 11.05 9.79 10.62V10.07Q9.79 9.64 10.22 9.64H10.73Q11.16 9.64 11.16 10.07V10.62Q11.16 11.05 10.73 11.05ZM13.27 11.05Q12.84 11.05 12.84 10.62V10.07Q12.84 9.64 13.27 9.64H13.78Q14.26 9.64 14.26 10.07V10.62Q14.26 11.05 13.78 11.05ZM16.32 11.05Q15.89 11.05 15.89 10.62V10.07Q15.89 9.64 16.32 9.64H16.88Q17.31 9.64 17.31 10.07V10.62Q17.31 11.05 16.88 11.05ZM7.12 14.06Q6.69 14.06 6.69 13.63V13.07Q6.69 12.69 7.12 12.69H7.68Q8.11 12.69 8.11 13.07V13.63Q8.11 14.06 7.68 14.06ZM10.22 14.06Q9.79 14.06 9.79 13.63V13.07Q9.79 12.69 10.22 12.69H10.73Q11.16 12.69 11.16 13.07V13.63Q11.16 14.06 10.73 14.06ZM13.27 14.06Q12.84 14.06 12.84 13.63V13.07Q12.84 12.69 13.27 12.69H13.78Q14.26 12.69 14.26 13.07V13.63Q14.26 14.06 13.78 14.06ZM16.32 14.06Q15.89 14.06 15.89 13.63V13.07Q15.89 12.69 16.32 12.69H16.88Q17.31 12.69 17.31 13.07V13.63Q17.31 14.06 16.88 14.06ZM7.12 17.07Q6.69 17.07 6.69 16.64V16.08Q6.69 15.7 7.12 15.7H7.68Q8.11 15.7 8.11 16.08V16.64Q8.11 17.07 7.68 17.07ZM10.22 17.07Q9.79 17.07 9.79 16.64V16.08Q9.79 15.7 10.22 15.7H10.73Q11.16 15.7 11.16 16.08V16.64Q11.16 17.07 10.73 17.07ZM13.27 17.07Q12.84 17.07 12.84 16.64V16.08Q12.84 15.7 13.27 15.7H13.78Q14.26 15.7 14.26 16.08V16.64Q14.26 17.07 13.78 17.07Z"), fill = SolidColor(Color.Black)).build()
    }

    /** CameraAlt — camera_fill */
    val CameraAlt: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.CameraAlt",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M4.05 20.77Q1.17 20.77 1.17 17.93V8.3Q1.17 5.43 4.05 5.43H6.16Q6.93 5.43 7.49 4.82L8.26 4.01Q8.99 3.23 10.11 3.23H13.8Q15.05 3.23 15.7 4.01L16.43 4.82Q16.98 5.43 17.76 5.43H19.91Q22.83 5.43 22.83 8.3V17.93Q22.83 20.77 19.91 20.77ZM8.43 16.38Q9.89 17.84 12 17.84Q14.11 17.84 15.57 16.38Q17.03 14.92 17.03 12.82Q17.03 10.71 15.57 9.23Q14.11 7.75 12 7.75Q9.89 7.75 8.43 9.23Q6.97 10.71 6.97 12.82Q6.97 14.92 8.43 16.38ZM17.8 10.22Q18.14 10.54 18.62 10.54Q19.09 10.54 19.41 10.22Q19.73 9.89 19.73 9.42Q19.73 8.95 19.41 8.61Q19.09 8.26 18.62 8.26Q18.14 8.26 17.8 8.61Q17.46 8.95 17.46 9.42Q17.46 9.89 17.8 10.22ZM14.56 15.37Q13.5 16.43 12 16.43Q10.5 16.43 9.42 15.37Q8.35 14.32 8.35 12.82Q8.35 11.31 9.42 10.24Q10.5 9.16 12 9.16Q13.5 9.16 14.56 10.24Q15.61 11.31 15.61 12.82Q15.61 14.32 14.56 15.37Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Check — checkmark */
    val Check: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Check",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M10.09 19.86Q9.53 19.86 9.1 19.35L4.33 13.25Q4.07 12.95 4.07 12.56Q4.07 11.7 4.97 11.7Q5.45 11.7 5.75 12.17L10.04 17.76L18.29 4.61Q18.6 4.14 19.11 4.14Q19.93 4.14 19.93 4.95Q19.93 5.3 19.71 5.64L10.99 19.35Q10.69 19.86 10.09 19.86Z"), fill = SolidColor(Color.Black)).build()
    }

    /** CheckCircle — checkmark_circle_fill */
    val CheckCircle: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.CheckCircle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM11.51 16.25 16.19 8.91Q16.45 8.56 16.45 8.3Q16.45 8 16.19 7.79Q15.93 7.57 15.63 7.57Q15.24 7.57 14.99 8L10.69 14.88L8.5 12Q8.24 11.61 7.77 11.61Q7.47 11.61 7.25 11.85Q7.04 12.09 7.04 12.39Q7.04 12.69 7.25 12.99L9.92 16.25Q10.3 16.73 10.73 16.73Q11.16 16.73 11.51 16.25Z"), fill = SolidColor(Color.Black)).build()
    }

    /** ChildCare — smiley_fill */
    val ChildCare: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.ChildCare",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM8.41 10.8Q8.71 11.14 9.14 11.14Q9.57 11.14 9.87 10.8Q10.17 10.45 10.17 9.94Q10.17 9.42 9.87 9.1Q9.57 8.78 9.14 8.78Q8.71 8.78 8.41 9.1Q8.11 9.42 8.11 9.94Q8.11 10.45 8.41 10.8ZM13.93 10.8Q14.21 11.14 14.64 11.14Q15.07 11.14 15.37 10.8Q15.67 10.45 15.67 9.94Q15.67 9.42 15.37 9.1Q15.07 8.78 14.64 8.78Q14.21 8.78 13.93 9.1Q13.65 9.42 13.65 9.94Q13.65 10.45 13.93 10.8ZM11.89 16.55Q13.4 16.55 14.49 15.74Q15.59 14.92 15.59 14.32Q15.59 14.02 15.42 14.19Q14 15.35 11.89 15.35Q9.79 15.35 8.33 14.19Q8.15 14.02 8.15 14.32Q8.15 14.92 9.25 15.74Q10.35 16.55 11.89 16.55Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Clear — xmark_circle_fill */
    val Clear: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Clear",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM8.71 16.08Q9.01 16.08 9.23 15.87L11.98 13.07L14.73 15.87Q14.94 16.08 15.29 16.08Q15.59 16.08 15.82 15.85Q16.06 15.61 16.06 15.31Q16.06 14.96 15.85 14.75L13.1 12L15.85 9.25Q16.1 9.08 16.1 8.69Q16.1 8.39 15.87 8.15Q15.63 7.92 15.29 7.92Q15.03 7.92 14.77 8.18L11.98 10.93L9.23 8.18Q9.01 7.96 8.71 7.96Q8.37 7.96 8.13 8.2Q7.9 8.43 7.9 8.73Q7.9 8.99 8.15 9.25L10.9 12L8.15 14.75Q7.9 15.01 7.9 15.31Q7.9 15.61 8.13 15.85Q8.37 16.08 8.71 16.08Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Close — xmark */
    val Close: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Close",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M4.95 17.89 10.84 12 4.95 6.11Q4.39 5.55 4.95 4.95Q5.51 4.35 6.11 4.95L12 10.84L17.89 4.95Q18.45 4.35 19.05 4.95Q19.65 5.51 19.05 6.11L13.16 12L19.05 17.89Q19.61 18.45 19.05 19.05Q18.45 19.65 17.89 19.05L12 13.16L6.11 19.05Q5.55 19.56 4.95 19.05Q4.35 18.49 4.95 17.89Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Comment — bubble_left_fill */
    val Comment: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Comment",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M7.32 21.54Q6.5 21.54 6.5 20.59V17.93H6.07Q4.01 17.93 2.93 16.83Q1.86 15.74 1.86 13.72V6.67Q1.86 4.65 2.93 3.56Q4.01 2.46 6.07 2.46H17.93Q19.99 2.46 21.07 3.56Q22.14 4.65 22.14 6.67V13.72Q22.14 15.74 21.07 16.83Q19.99 17.93 17.93 17.93H11.7L8.39 20.98Q7.79 21.54 7.32 21.54Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Dashboard — square_grid_twoxtwo */
    val Dashboard: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Dashboard",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.28 11.23Q3.51 11.23 3.51 9.42V5.34Q3.51 3.54 5.28 3.54H9.49Q11.25 3.54 11.25 5.34V9.42Q11.25 11.23 9.49 11.23ZM14.51 11.23Q12.75 11.23 12.75 9.42V5.34Q12.75 3.54 14.51 3.54H18.72Q20.49 3.54 20.49 5.34V9.42Q20.49 11.23 18.72 11.23ZM5.28 9.94H9.44Q9.92 9.94 9.92 9.42V5.34Q9.92 4.82 9.44 4.82H5.28Q4.8 4.82 4.8 5.34V9.42Q4.8 9.94 5.28 9.94ZM14.51 9.94H18.68Q19.15 9.94 19.15 9.42V5.34Q19.15 4.82 18.68 4.82H14.51Q14.04 4.82 14.04 5.34V9.42Q14.04 9.94 14.51 9.94ZM5.28 20.46Q3.51 20.46 3.51 18.66V14.54Q3.51 12.77 5.28 12.77H9.49Q11.25 12.77 11.25 14.54V18.66Q11.25 20.46 9.49 20.46ZM14.51 20.46Q12.75 20.46 12.75 18.66V14.54Q12.75 12.77 14.51 12.77H18.72Q20.49 12.77 20.49 14.54V18.66Q20.49 20.46 18.72 20.46ZM5.28 19.18H9.44Q9.92 19.18 9.92 18.66V14.58Q9.92 14.06 9.44 14.06H5.28Q4.8 14.06 4.8 14.58V18.66Q4.8 19.18 5.28 19.18ZM14.51 19.18H18.68Q19.15 19.18 19.15 18.66V14.58Q19.15 14.06 18.68 14.06H14.51Q14.04 14.06 14.04 14.58V18.66Q14.04 19.18 14.51 19.18Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Delete — trash_fill */
    val Delete: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Delete",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.58 6.76H4.5Q3.81 6.76 3.81 6.07Q3.81 5.38 4.5 5.38H8.28V4.05Q8.28 3.11 8.84 2.57Q9.4 2.03 10.3 2.03H13.7Q14.6 2.03 15.16 2.57Q15.72 3.11 15.72 4.05V5.38H19.5Q20.19 5.38 20.19 6.07Q20.19 6.76 19.5 6.76H18.42L17.82 20.21Q17.74 21.97 15.97 21.97H8.03Q6.22 21.97 6.13 20.21ZM9.53 4.05V5.38H14.47V4.05Q14.47 3.66 14.21 3.41Q13.96 3.15 13.53 3.15H10.47Q10.04 3.15 9.79 3.41Q9.53 3.66 9.53 4.05ZM15.59 19.43 15.97 8.73Q15.97 8.05 15.37 8.05Q14.77 8.05 14.77 8.73L14.38 19.43Q14.38 20.12 14.99 20.12Q15.59 20.12 15.59 19.43ZM9.62 19.43 9.23 8.73Q9.23 8.05 8.63 8.05Q8.03 8.05 8.03 8.73L8.41 19.43Q8.41 20.12 9.01 20.12Q9.62 20.12 9.62 19.43ZM12.62 19.43V8.73Q12.62 8.43 12.43 8.24Q12.24 8.05 11.98 8.05Q11.38 8.05 11.38 8.73V19.43Q11.38 20.12 11.98 20.12Q12.24 20.12 12.43 19.93Q12.62 19.73 12.62 19.43Z"), fill = SolidColor(Color.Black)).build()
    }

    /** DeleteOutline — trash */
    val DeleteOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.DeleteOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M18.49 20.12Q18.4 21.11 17.82 21.69Q17.24 22.27 16.25 22.27H7.79Q6.8 22.27 6.2 21.69Q5.6 21.11 5.51 20.12L4.91 6.67H3.96Q3.28 6.67 3.28 5.98Q3.28 5.68 3.47 5.47Q3.66 5.25 3.96 5.25H7.96V3.88Q7.96 2.89 8.58 2.31Q9.21 1.73 10.28 1.73H13.72Q14.79 1.73 15.42 2.31Q16.04 2.89 16.04 3.88V5.25H20.04Q20.34 5.25 20.53 5.47Q20.72 5.68 20.72 5.98Q20.72 6.67 20.04 6.67H19.13ZM9.46 3.96V5.25H14.58V3.96Q14.58 3.58 14.32 3.32Q14.06 3.06 13.63 3.06H10.37Q9.46 3.06 9.46 3.96ZM7.92 20.89H16.08Q16.98 20.89 17.07 19.95L17.67 6.67H6.33L6.97 19.95Q7.02 20.34 7.27 20.62Q7.53 20.89 7.92 20.89ZM14.75 19.3Q14.19 19.3 14.19 18.7L14.49 8.95Q14.49 8.35 15.01 8.35Q15.57 8.35 15.57 8.95L15.27 18.7Q15.27 19.3 14.75 19.3ZM9.29 19.3Q8.73 19.3 8.73 18.7L8.48 8.95Q8.48 8.35 8.99 8.35Q9.55 8.35 9.55 8.95L9.81 18.7Q9.81 19.3 9.29 19.3ZM12.56 18.7Q12.56 19.3 12 19.3Q11.44 19.3 11.44 18.7V8.95Q11.44 8.35 12 8.35Q12.56 8.35 12.56 8.95Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Description — doc_text */
    val Description: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Description",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M7.1 21.88Q4.27 21.88 4.27 19V5.04Q4.27 2.12 7.1 2.12H11.48Q12.95 2.12 13.8 3.02L18.88 8.18Q19.73 9.08 19.73 10.62V19Q19.73 21.88 16.9 21.88ZM7.19 20.38H16.81Q18.27 20.38 18.27 18.96V10.71H13.03Q11.27 10.71 11.27 8.95V3.62H7.19Q5.73 3.62 5.73 5.04V18.96Q5.73 20.38 7.19 20.38ZM13.2 9.29H17.97L12.69 3.88V8.78Q12.69 9.29 13.2 9.29ZM15.39 13.2Q15.95 13.2 15.95 13.8Q15.95 14.36 15.39 14.36H8.39Q7.83 14.36 7.83 13.8Q7.83 13.2 8.39 13.2ZM15.39 16.43Q15.95 16.43 15.95 17.03Q15.95 17.59 15.39 17.59H8.39Q7.83 17.59 7.83 17.03Q7.83 16.43 8.39 16.43Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Download — arrow_down_to_line */
    val Download: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Download",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.79 18.49H11.81Q11.63 18.45 11.38 18.19L5.28 12.09Q5.02 11.83 5.02 11.48Q5.02 10.67 5.83 10.67Q6.13 10.67 6.39 10.93L8.46 12.95L11.25 16L11.16 14.02V4.7Q11.16 3.88 11.98 3.88Q12.32 3.88 12.58 4.12Q12.84 4.35 12.84 4.7V14.02L12.75 15.95L15.5 12.95L17.56 10.93Q17.91 10.67 18.17 10.67Q18.98 10.67 18.98 11.48Q18.98 11.83 18.72 12.09L12.62 18.19Q12.37 18.45 12.19 18.49H18.21Q19.03 18.49 19.03 19.3Q19.03 20.12 18.21 20.12H5.79Q4.97 20.12 4.97 19.3Q4.97 18.49 5.79 18.49Z"), fill = SolidColor(Color.Black)).build()
    }

    /** DownloadDone — checkmark_circle_fill */
    val DownloadDone: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.DownloadDone",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM11.51 16.25 16.19 8.91Q16.45 8.56 16.45 8.3Q16.45 8 16.19 7.79Q15.93 7.57 15.63 7.57Q15.24 7.57 14.99 8L10.69 14.88L8.5 12Q8.24 11.61 7.77 11.61Q7.47 11.61 7.25 11.85Q7.04 12.09 7.04 12.39Q7.04 12.69 7.25 12.99L9.92 16.25Q10.3 16.73 10.73 16.73Q11.16 16.73 11.51 16.25Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Edit — pencil */
    val Edit: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Edit",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M18.04 7.61 16.4 5.98 17.35 5.08Q18.12 4.39 18.72 4.99L19.02 5.29Q19.71 5.98 18.98 6.71ZM7.17 18.44 5.06 19.26Q4.89 19.34 4.74 19.19Q4.59 19.04 4.67 18.87L5.58 16.81L15.63 6.75L17.22 8.39Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Email — envelope_fill */
    val Email: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Email",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M10.9 12.47 2.83 4.52Q3.3 4.05 4.46 4.05H19.28Q20.66 4.05 21.17 4.57L13.14 12.47Q12.54 13.07 12.02 13.07Q11.51 13.07 10.9 12.47ZM2.05 18.45Q1.84 18.02 1.84 17.07V6.93Q1.84 6.03 2.05 5.6L8.58 12ZM21.95 18.45 15.46 12 21.95 5.6Q22.16 6.03 22.16 6.93V17.07Q22.16 18.02 21.95 18.45ZM4.72 19.95Q3.43 19.95 2.87 19.48L9.53 12.9L10.13 13.55Q11.03 14.41 12.02 14.41Q13.01 14.41 13.91 13.55L14.56 12.9L21.17 19.48Q20.7 19.95 19.54 19.95Z"), fill = SolidColor(Color.Black)).build()
    }

    /** ErrorOutline — exclamationmark_circle */
    val ErrorOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.ErrorOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM6.48 17.54Q8.76 19.82 12.02 19.82Q15.29 19.82 17.56 17.54Q19.84 15.27 19.84 12Q19.84 8.73 17.54 6.46Q15.24 4.18 11.98 4.18Q8.71 4.18 6.46 6.46Q4.2 8.73 4.2 12Q4.2 15.27 6.48 17.54ZM11.25 12.95 11.16 8.05Q11.16 7.27 11.98 7.27Q12.32 7.27 12.58 7.51Q12.84 7.75 12.84 8.09L12.71 12.95Q12.71 13.68 11.98 13.68Q11.25 13.68 11.25 12.95ZM11.98 14.75Q12.37 14.75 12.69 15.03Q13.01 15.31 13.01 15.7Q13.01 16.08 12.69 16.36Q12.37 16.64 11.98 16.64Q11.59 16.64 11.29 16.36Q10.99 16.08 10.99 15.7Q10.99 15.31 11.27 15.03Q11.55 14.75 11.98 14.75Z"), fill = SolidColor(Color.Black)).build()
    }

    /** ExitToApp — square_arrow_right */
    val ExitToApp: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.ExitToApp",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M15.91 12Q15.91 12.26 15.65 12.52L12.64 15.65Q12.43 15.87 12.17 15.87Q11.53 15.87 11.53 15.18Q11.53 14.92 11.74 14.71L13.2 13.29L13.89 12.69L12.52 12.73H2.76Q2.46 12.73 2.27 12.52Q2.07 12.3 2.07 12Q2.07 11.7 2.27 11.48Q2.46 11.27 2.76 11.27H12.52L13.89 11.31L13.2 10.71L11.74 9.29Q11.53 9.08 11.53 8.82Q11.53 8.13 12.17 8.13Q12.43 8.13 12.64 8.35L15.65 11.44Q15.91 11.7 15.91 12ZM21.93 17.29Q21.93 20.16 19.09 20.16H9.59Q6.71 20.16 6.71 17.29V14.62H8.22V17.24Q8.22 18.7 9.68 18.7H19Q20.46 18.7 20.46 17.24V6.76Q20.46 5.3 19 5.3H9.68Q8.22 5.3 8.22 6.76V9.38H6.71V6.71Q6.71 3.84 9.59 3.84H19.09Q21.93 3.84 21.93 6.71Z"), fill = SolidColor(Color.Black)).build()
    }

    /** FastForward — forward_end */
    val FastForward: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.FastForward",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M6.22 19.22Q5.66 19.22 5.28 18.81Q4.89 18.4 4.89 17.67V6.33Q4.89 5.6 5.28 5.19Q5.66 4.78 6.22 4.78Q6.69 4.78 7.29 5.12L16.66 10.62Q17.39 11.05 17.52 11.66V5.17Q17.52 4.87 17.76 4.63Q17.99 4.39 18.34 4.39Q18.64 4.39 18.88 4.63Q19.11 4.87 19.11 5.17V18.83Q19.11 19.13 18.88 19.37Q18.64 19.61 18.34 19.61Q17.99 19.61 17.76 19.37Q17.52 19.13 17.52 18.83V12.34Q17.39 12.95 16.66 13.38L7.29 18.88Q6.69 19.22 6.22 19.22ZM6.61 17.54Q6.65 17.54 6.82 17.46L15.59 12.26Q15.8 12.13 15.8 12Q15.8 11.87 15.59 11.74L6.82 6.54Q6.65 6.46 6.61 6.46Q6.39 6.46 6.39 6.76V17.24Q6.39 17.54 6.61 17.54Z"), fill = SolidColor(Color.Black)).build()
    }

    /** FastRewind — backward_end */
    val FastRewind: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.FastRewind",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M4.89 18.83V5.17Q4.89 4.87 5.1 4.63Q5.32 4.39 5.66 4.39Q6.01 4.39 6.24 4.63Q6.48 4.87 6.48 5.17V11.66Q6.44 11.79 6.44 12Q6.44 12.21 6.48 12.34V18.83Q6.48 19.13 6.24 19.37Q6.01 19.61 5.66 19.61Q5.32 19.61 5.1 19.37Q4.89 19.13 4.89 18.83ZM17.78 19.22Q17.35 19.22 16.75 18.88L7.34 13.38Q6.69 12.99 6.48 12.34V11.66Q6.69 11.01 7.34 10.62L16.75 5.12Q17.35 4.78 17.78 4.78Q18.34 4.78 18.72 5.19Q19.11 5.6 19.11 6.33V17.67Q19.11 18.4 18.72 18.81Q18.34 19.22 17.78 19.22ZM17.39 17.54Q17.65 17.54 17.65 17.24V6.76Q17.65 6.46 17.39 6.46Q17.35 6.46 17.18 6.54L8.41 11.74Q8.2 11.87 8.2 12Q8.2 12.13 8.41 12.26L17.18 17.46Q17.35 17.54 17.39 17.54Z"), fill = SolidColor(Color.Black)).build()
    }

    /** FileDownload — arrow_down_to_line */
    val FileDownload: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.FileDownload",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.79 18.49H11.81Q11.63 18.45 11.38 18.19L5.28 12.09Q5.02 11.83 5.02 11.48Q5.02 10.67 5.83 10.67Q6.13 10.67 6.39 10.93L8.46 12.95L11.25 16L11.16 14.02V4.7Q11.16 3.88 11.98 3.88Q12.32 3.88 12.58 4.12Q12.84 4.35 12.84 4.7V14.02L12.75 15.95L15.5 12.95L17.56 10.93Q17.91 10.67 18.17 10.67Q18.98 10.67 18.98 11.48Q18.98 11.83 18.72 12.09L12.62 18.19Q12.37 18.45 12.19 18.49H18.21Q19.03 18.49 19.03 19.3Q19.03 20.12 18.21 20.12H5.79Q4.97 20.12 4.97 19.3Q4.97 18.49 5.79 18.49Z"), fill = SolidColor(Color.Black)).build()
    }

    /** FlashOn — bolt_fill */
    val FlashOn: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.FlashOn",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M6.16 13.75Q5.51 13.75 5.51 13.14Q5.51 12.84 5.77 12.54L14.11 2.1Q14.58 1.5 15.12 1.78Q15.65 2.06 15.39 2.75L12.6 10.22H17.84Q18.49 10.22 18.49 10.82Q18.49 11.17 18.23 11.42L9.89 21.91Q9.42 22.51 8.91 22.21Q8.39 21.91 8.65 21.22L11.36 13.75Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Forward10 — goforward */
    val Forward10: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Forward10",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 22.28Q8.15 22.28 5.38 19.53Q2.61 16.78 2.61 12.92Q2.61 9.57 4.78 6.94Q6.95 4.32 10.22 3.68V2.39Q10.22 1.92 10.52 1.77Q10.82 1.62 11.21 1.92L14.13 3.98Q14.86 4.49 14.13 5.01L11.16 7.07Q10.78 7.33 10.5 7.2Q10.22 7.07 10.22 6.6V5.27Q7.6 5.87 5.9 8Q4.2 10.12 4.2 12.92Q4.2 16.18 6.48 18.46Q8.76 20.74 12.02 20.74Q15.29 20.74 17.56 18.46Q19.84 16.18 19.84 12.92Q19.84 8.96 16.58 6.6Q15.97 6.13 16.32 5.48Q16.49 5.18 16.83 5.14Q17.18 5.1 17.48 5.31Q19.28 6.64 20.34 8.64Q21.39 10.64 21.39 12.92Q21.39 16.78 18.62 19.53Q15.85 22.28 12.02 22.28Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Fullscreen — arrow_up_left_arrow_down_right */
    val Fullscreen: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Fullscreen",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M4.09 10.67Q3.71 10.67 3.47 10.41Q3.23 10.15 3.23 9.81V4.7Q3.23 3.23 4.7 3.23H9.85Q10.71 3.23 10.71 4.05Q10.71 4.44 10.45 4.67Q10.2 4.91 9.85 4.91H9.08L5.86 4.7L8.39 7.14L11.23 9.98Q11.48 10.24 11.48 10.62Q11.48 11.48 10.58 11.48Q10.24 11.48 9.98 11.23L7.19 8.39L4.74 5.81L4.91 9.04V9.81Q4.91 10.15 4.67 10.41Q4.44 10.67 4.09 10.67ZM14.19 20.77Q13.33 20.77 13.33 19.95Q13.33 19.56 13.59 19.33Q13.85 19.09 14.19 19.09H14.96L18.19 19.3L15.61 16.86L12.77 14.02Q12.52 13.76 12.52 13.38Q12.52 12.52 13.42 12.52Q13.76 12.52 14.02 12.77L16.86 15.61L19.26 18.19L19.09 14.96V14.19Q19.09 13.85 19.35 13.59Q19.61 13.33 19.95 13.33Q20.77 13.33 20.77 14.19V19.3Q20.77 20.77 19.3 20.77Z"), fill = SolidColor(Color.Black)).build()
    }

    /** FullscreenExit — arrow_down_right_arrow_up_left */
    val FullscreenExit: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.FullscreenExit",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M4.7 11.05Q3.79 11.05 3.79 10.24Q3.79 9.85 4.05 9.62Q4.31 9.38 4.7 9.38H5.47L8.69 9.55L6.11 7.14L3.28 4.31Q3.02 4.05 3.02 3.66Q3.02 2.8 3.92 2.8Q4.27 2.8 4.52 3.06L7.36 5.9L9.77 8.48L9.59 5.25V4.48Q9.59 4.14 9.83 3.88Q10.07 3.62 10.41 3.62Q10.8 3.62 11.03 3.88Q11.27 4.14 11.27 4.48V9.59Q11.27 11.05 9.81 11.05ZM12.64 19.56V14.36Q12.64 12.86 14.15 12.86H19.35Q20.21 12.86 20.21 13.72Q20.21 14.06 19.95 14.3Q19.69 14.54 19.35 14.54H18.49L15.27 14.36L17.8 16.77L20.72 19.69Q20.98 19.95 20.98 20.34Q20.98 21.2 20.08 21.2Q19.73 21.2 19.48 20.94L16.6 18.02L14.15 15.48L14.36 18.7V19.56Q14.36 19.95 14.11 20.19Q13.85 20.42 13.5 20.42Q13.16 20.42 12.9 20.16Q12.64 19.91 12.64 19.56Z"), fill = SolidColor(Color.Black)).build()
    }

    /** GridView — square_grid_twoxtwo */
    val GridView: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.GridView",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.28 11.23Q3.51 11.23 3.51 9.42V5.34Q3.51 3.54 5.28 3.54H9.49Q11.25 3.54 11.25 5.34V9.42Q11.25 11.23 9.49 11.23ZM14.51 11.23Q12.75 11.23 12.75 9.42V5.34Q12.75 3.54 14.51 3.54H18.72Q20.49 3.54 20.49 5.34V9.42Q20.49 11.23 18.72 11.23ZM5.28 9.94H9.44Q9.92 9.94 9.92 9.42V5.34Q9.92 4.82 9.44 4.82H5.28Q4.8 4.82 4.8 5.34V9.42Q4.8 9.94 5.28 9.94ZM14.51 9.94H18.68Q19.15 9.94 19.15 9.42V5.34Q19.15 4.82 18.68 4.82H14.51Q14.04 4.82 14.04 5.34V9.42Q14.04 9.94 14.51 9.94ZM5.28 20.46Q3.51 20.46 3.51 18.66V14.54Q3.51 12.77 5.28 12.77H9.49Q11.25 12.77 11.25 14.54V18.66Q11.25 20.46 9.49 20.46ZM14.51 20.46Q12.75 20.46 12.75 18.66V14.54Q12.75 12.77 14.51 12.77H18.72Q20.49 12.77 20.49 14.54V18.66Q20.49 20.46 18.72 20.46ZM5.28 19.18H9.44Q9.92 19.18 9.92 18.66V14.58Q9.92 14.06 9.44 14.06H5.28Q4.8 14.06 4.8 14.58V18.66Q4.8 19.18 5.28 19.18ZM14.51 19.18H18.68Q19.15 19.18 19.15 18.66V14.58Q19.15 14.06 18.68 14.06H14.51Q14.04 14.06 14.04 14.58V18.66Q14.04 19.18 14.51 19.18Z"), fill = SolidColor(Color.Black)).build()
    }

    /** HighQuality — star_fill */
    val HighQuality: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.HighQuality",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.69 21.59Q5.18 21.16 5.48 20.18L7.41 14.46L2.47 10.89Q1.57 10.29 1.82 9.6Q2.04 8.96 3.11 8.96L9.13 9L10.98 3.25Q11.32 2.21 12.01 2.21Q12.69 2.21 13.04 3.25L14.89 9L20.9 8.96Q21.98 8.96 22.19 9.6Q22.41 10.34 21.55 10.89L16.6 14.46L18.54 20.18Q18.84 21.16 18.32 21.59Q17.72 22.07 16.86 21.38L12.01 17.81L7.15 21.38Q6.29 22.07 5.69 21.59Z"), fill = SolidColor(Color.Black)).build()
    }

    /** History — clock */
    val History: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.History",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM6.48 17.54Q8.76 19.82 12.02 19.82Q15.29 19.82 17.56 17.54Q19.84 15.27 19.84 12Q19.84 8.73 17.54 6.46Q15.24 4.18 11.98 4.18Q8.71 4.18 6.46 6.46Q4.2 8.73 4.2 12Q4.2 15.27 6.48 17.54ZM7.17 12.99Q6.52 12.99 6.52 12.34Q6.52 12.09 6.71 11.89Q6.91 11.7 7.17 11.7H11.38V6.16Q11.38 5.51 11.98 5.51Q12.24 5.51 12.43 5.71Q12.62 5.9 12.62 6.16V12.34Q12.62 12.99 11.98 12.99Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Home — house_fill */
    val Home: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Home",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M1.24 11.91Q1.24 11.57 1.49 11.31L10.9 2.76Q11.38 2.33 11.98 2.33Q12.67 2.33 13.1 2.76L16.75 6.11V2.98Q16.75 2.33 17.44 2.33H18.64Q19.28 2.33 19.28 2.98V8.43L22.46 11.31Q22.76 11.61 22.76 11.91Q22.76 12.21 22.53 12.43Q22.29 12.64 21.95 12.64Q21.6 12.64 21.3 12.34L12.32 4.14Q12.15 4.01 11.98 4.01Q11.81 4.01 11.68 4.14L2.7 12.34Q2.4 12.64 2.01 12.64Q1.24 12.64 1.24 11.91ZM3.86 19.65V12.95L11.68 5.9Q11.94 5.73 11.98 5.73Q12.15 5.73 12.28 5.86L20.1 12.9V19.65Q20.1 21.67 18.04 21.67H14.34V15.14Q14.34 14.45 13.61 14.45H10.39Q9.66 14.45 9.66 15.14V21.67H5.96Q4.97 21.67 4.42 21.13Q3.86 20.59 3.86 19.65Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Info — info_circle */
    val Info: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Info",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM6.48 17.54Q8.76 19.82 12.02 19.82Q15.29 19.82 17.56 17.54Q19.84 15.27 19.84 12Q19.84 8.73 17.54 6.46Q15.24 4.18 11.98 4.18Q8.71 4.18 6.46 6.46Q4.2 8.73 4.2 12Q4.2 15.27 6.48 17.54ZM10.73 7.53Q10.73 7.02 11.08 6.67Q11.42 6.33 11.94 6.33Q12.45 6.33 12.77 6.67Q13.1 7.02 13.1 7.53Q13.1 8.05 12.77 8.39Q12.45 8.73 11.94 8.73Q11.42 8.73 11.08 8.37Q10.73 8 10.73 7.53ZM10.39 17.07Q9.7 17.07 9.7 16.43Q9.7 16.17 9.89 15.97Q10.09 15.78 10.39 15.78H11.55V11.57H10.52Q9.87 11.57 9.87 10.88Q9.87 10.28 10.52 10.28H12.28Q13.01 10.28 13.01 11.1V15.78H14.13Q14.43 15.78 14.62 15.97Q14.81 16.17 14.81 16.43Q14.81 17.07 14.13 17.07Z"), fill = SolidColor(Color.Black)).build()
    }

    /** KeyboardArrowDown — chevron_down */
    val KeyboardArrowDown: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.KeyboardArrowDown",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12 16.51Q11.66 16.51 11.4 16.25L4.27 8.95Q4.01 8.69 4.01 8.35Q4.01 8 4.27 7.75Q4.52 7.49 4.87 7.49Q5.12 7.49 5.47 7.75L12 14.45L18.57 7.75Q18.92 7.49 19.18 7.49Q19.52 7.49 19.76 7.75Q19.99 8 19.99 8.35Q19.99 8.73 19.78 8.95L12.64 16.25Q12.39 16.51 12 16.51Z"), fill = SolidColor(Color.Black)).build()
    }

    /** KeyboardArrowLeft — chevron_left */
    val KeyboardArrowLeft: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.KeyboardArrowLeft",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M15.05 19.73 7.75 12.6Q7.49 12.34 7.49 12Q7.49 11.61 7.75 11.4L15.05 4.27Q15.31 4.01 15.65 4.01Q16 4.01 16.25 4.27Q16.51 4.52 16.51 4.87Q16.51 5.12 16.25 5.47L9.55 12L16.25 18.57Q16.51 18.92 16.51 19.18Q16.51 19.52 16.25 19.76Q16 19.99 15.65 19.99Q15.31 19.99 15.05 19.73Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Language — globe */
    val Language: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Language",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M18.45 18.45Q15.74 21.15 12 21.15Q8.26 21.15 5.55 18.45Q2.85 15.74 2.85 12Q2.85 8.26 5.55 5.55Q8.26 2.85 12 2.85Q15.74 2.85 18.45 5.55Q21.15 8.26 21.15 12Q21.15 15.74 18.45 18.45ZM9.34 7.23Q10.41 7.45 11.44 7.45V4.57Q10.24 5 9.34 7.23ZM12.52 4.57V7.45Q13.55 7.45 14.62 7.23Q13.8 5.04 12.52 4.57ZM14.45 4.82Q15.18 5.68 15.7 6.97Q16.43 6.71 17.07 6.37Q16 5.38 14.45 4.82ZM6.89 6.37Q7.66 6.76 8.3 6.97Q8.86 5.6 9.51 4.82Q8.05 5.34 6.89 6.37ZM16.55 11.48H19.56Q19.35 8.91 17.84 7.14Q16.94 7.66 16 7.96Q16.51 9.68 16.55 11.48ZM4.44 11.48H7.4Q7.45 9.68 7.96 7.96Q7.1 7.7 6.16 7.14Q4.65 8.91 4.44 11.48ZM12.52 11.48H15.48Q15.44 9.98 14.96 8.22Q13.93 8.43 12.52 8.52ZM8.52 11.48H11.44V8.52Q10.07 8.43 9.04 8.22Q8.61 9.68 8.52 11.48ZM4.44 12.52Q4.65 15.05 6.16 16.9Q7.1 16.34 7.96 16.08Q7.45 14.32 7.4 12.52ZM8.52 12.52Q8.61 14.36 9.04 15.82Q10.07 15.61 11.44 15.52V12.52ZM12.52 15.52Q13.93 15.61 14.96 15.82Q15.39 14.36 15.48 12.52H12.52ZM16 16.08Q16.86 16.34 17.8 16.9Q19.43 14.92 19.56 12.52H16.55Q16.51 14.32 16 16.08ZM9.34 16.81Q10.24 19.05 11.44 19.48V16.6Q10.41 16.6 9.34 16.81ZM12.52 16.6V19.48Q13.8 19 14.62 16.81Q13.55 16.6 12.52 16.6ZM6.93 17.63Q8.13 18.7 9.46 19.18Q8.91 18.53 8.3 17.07Q7.4 17.37 6.93 17.63ZM15.7 17.07Q15.14 18.45 14.49 19.18Q16 18.62 17.07 17.67Q16.43 17.33 15.7 17.07Z"), fill = SolidColor(Color.Black)).build()
    }

    /** List — list_bullet */
    val List: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.List",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M4.7 7.23Q4.35 7.57 3.88 7.57Q3.41 7.57 3.06 7.23Q2.72 6.89 2.72 6.41Q2.72 5.94 3.06 5.6Q3.41 5.25 3.88 5.25Q4.35 5.25 4.7 5.6Q5.04 5.94 5.04 6.41Q5.04 6.89 4.7 7.23ZM7.96 7.19Q7.23 7.19 7.23 6.41Q7.23 5.68 7.96 5.68H20.51Q21.28 5.68 21.28 6.41Q21.28 6.76 21.07 6.97Q20.85 7.19 20.51 7.19ZM4.7 12.82Q4.35 13.16 3.88 13.16Q3.41 13.16 3.06 12.82Q2.72 12.47 2.72 12Q2.72 11.53 3.06 11.18Q3.41 10.84 3.88 10.84Q4.35 10.84 4.7 11.18Q5.04 11.53 5.04 12Q5.04 12.47 4.7 12.82ZM7.96 12.73Q7.23 12.73 7.23 12Q7.23 11.27 7.96 11.27H20.51Q21.28 11.27 21.28 12Q21.28 12.73 20.51 12.73ZM4.7 18.4Q4.35 18.75 3.88 18.75Q3.41 18.75 3.06 18.4Q2.72 18.06 2.72 17.59Q2.72 17.11 3.06 16.77Q3.41 16.43 3.88 16.43Q4.35 16.43 4.7 16.77Q5.04 17.11 5.04 17.59Q5.04 18.06 4.7 18.4ZM7.96 18.32Q7.23 18.32 7.23 17.59Q7.23 16.81 7.96 16.81H20.51Q20.85 16.81 21.07 17.03Q21.28 17.24 21.28 17.59Q21.28 18.32 20.51 18.32Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Lock — lock_fill */
    val Lock: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Lock",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M16.9 8.26V10.45Q18.4 10.67 18.4 12.39V19.39Q18.4 21.32 16.55 21.32H7.45Q5.6 21.32 5.6 19.39V12.39Q5.6 10.67 7.06 10.5V8.26Q7.06 5.55 8.5 4.12Q9.94 2.68 12 2.68Q14.06 2.68 15.48 4.12Q16.9 5.55 16.9 8.26ZM8.56 8.05V10.45H15.44V8.05Q15.44 6.2 14.47 5.15Q13.5 4.09 12 4.09Q10.5 4.09 9.53 5.15Q8.56 6.2 8.56 8.05Z"), fill = SolidColor(Color.Black)).build()
    }

    /** LockOpen — lock_open */
    val LockOpen: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.LockOpen",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M21.99 7.83V9.81Q21.99 10.71 21.26 10.71Q20.53 10.71 20.53 9.77V7.66Q20.53 5.77 19.48 4.72Q18.42 3.66 16.88 3.66Q15.33 3.66 14.3 4.72Q13.27 5.77 13.27 7.66V10.62Q15.03 10.75 15.03 12.77V19.61Q15.03 21.75 13.01 21.75H4.07Q2.01 21.75 2.01 19.61V12.77Q2.01 10.62 4.07 10.62H11.81V7.83Q11.81 5.17 13.29 3.71Q14.77 2.25 16.88 2.25Q18.98 2.25 20.49 3.71Q21.99 5.17 21.99 7.83ZM12.92 12H4.12Q3.47 12 3.47 12.69V19.65Q3.47 20.38 4.12 20.38H12.92Q13.57 20.38 13.57 19.65V12.69Q13.57 12 12.92 12Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Menu — line_horizontal_three */
    val Menu: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Menu",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M3.36 8.69Q2.68 8.69 2.68 8Q2.68 7.7 2.87 7.49Q3.06 7.27 3.36 7.27H20.59Q20.89 7.27 21.11 7.49Q21.32 7.7 21.32 8Q21.32 8.3 21.11 8.5Q20.89 8.69 20.59 8.69ZM3.36 12.69Q2.68 12.69 2.68 12Q2.68 11.31 3.36 11.31H20.59Q20.89 11.31 21.11 11.51Q21.32 11.7 21.32 12Q21.32 12.3 21.11 12.49Q20.89 12.69 20.59 12.69ZM3.36 16.73Q3.06 16.73 2.87 16.51Q2.68 16.3 2.68 16Q2.68 15.31 3.36 15.31H20.59Q20.89 15.31 21.11 15.5Q21.32 15.7 21.32 16Q21.32 16.3 21.11 16.51Q20.89 16.73 20.59 16.73Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Mic — mic_fill */
    val Mic: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Mic",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M14.81 12Q14.81 13.25 14.02 14.11Q13.22 14.96 12.02 14.96Q10.82 14.96 10.02 14.11Q9.23 13.25 9.23 12V5.43Q9.23 4.14 10.02 3.3Q10.82 2.46 12.02 2.46Q13.22 2.46 14.02 3.3Q14.81 4.14 14.81 5.43ZM7.72 20.16H11.29V18.14Q8.8 17.93 7.27 16.23Q5.75 14.54 5.75 12V9.81Q5.75 9.55 5.96 9.36Q6.18 9.16 6.44 9.16Q6.69 9.16 6.89 9.36Q7.08 9.55 7.08 9.81V12Q7.08 14.11 8.48 15.48Q9.87 16.86 12.02 16.86Q14.17 16.86 15.54 15.48Q16.92 14.11 16.92 12V9.81Q16.92 9.55 17.13 9.36Q17.35 9.16 17.61 9.16Q17.87 9.16 18.06 9.36Q18.25 9.55 18.25 9.81V12Q18.25 14.54 16.73 16.23Q15.2 17.93 12.71 18.14V20.16H16.32Q17.01 20.16 17.01 20.85Q17.01 21.54 16.32 21.54H7.72Q7.04 21.54 7.04 20.85Q7.04 20.16 7.72 20.16Z"), fill = SolidColor(Color.Black)).build()
    }

    /** ModeComment — bubble_left */
    val ModeComment: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.ModeComment",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M7.53 21.54Q6.5 21.54 6.5 20.34V17.97H6.07Q4.01 17.97 2.93 16.88Q1.86 15.78 1.86 13.76V6.67Q1.86 4.65 2.93 3.56Q4.01 2.46 6.07 2.46H17.93Q19.99 2.46 21.07 3.56Q22.14 4.65 22.14 6.67V13.76Q22.14 15.78 21.07 16.88Q19.99 17.97 17.93 17.97H12.04L8.86 20.81Q8.09 21.54 7.53 21.54ZM7.92 19.82 10.84 16.9Q11.27 16.47 11.96 16.47H17.93Q20.68 16.47 20.68 13.72V6.67Q20.68 3.96 17.93 3.96H6.07Q3.32 3.96 3.32 6.67V13.72Q3.32 16.47 6.07 16.47H7.19Q7.92 16.47 7.92 17.16Z"), fill = SolidColor(Color.Black)).build()
    }

    /** MoreHoriz — ellipsis */
    val MoreHoriz: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.MoreHoriz",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M6.48 10.69Q7.02 11.23 7.02 12Q7.02 12.77 6.48 13.31Q5.94 13.85 5.17 13.85Q4.39 13.85 3.86 13.31Q3.32 12.77 3.32 12Q3.32 11.23 3.86 10.69Q4.39 10.15 5.17 10.15Q5.94 10.15 6.48 10.69ZM13.31 10.69Q13.85 11.23 13.85 12Q13.85 12.77 13.31 13.31Q12.77 13.85 12 13.85Q11.23 13.85 10.69 13.31Q10.15 12.77 10.15 12Q10.15 11.23 10.69 10.69Q11.23 10.15 12 10.15Q12.77 10.15 13.31 10.69ZM20.14 10.69Q20.68 11.23 20.68 12Q20.68 12.77 20.14 13.31Q19.61 13.85 18.83 13.85Q18.06 13.85 17.52 13.31Q16.98 12.77 16.98 12Q16.98 11.23 17.52 10.69Q18.06 10.15 18.83 10.15Q19.61 10.15 20.14 10.69Z"), fill = SolidColor(Color.Black)).build()
    }

    /** MoreVert — ellipsis_vertical */
    val MoreVert: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.MoreVert",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M13.31 6.48Q12.77 7.02 12 7.02Q11.23 7.02 10.69 6.48Q10.15 5.94 10.15 5.17Q10.15 4.39 10.69 3.86Q11.23 3.32 12 3.32Q12.77 3.32 13.31 3.86Q13.85 4.39 13.85 5.17Q13.85 5.94 13.31 6.48ZM13.31 13.31Q12.77 13.85 12 13.85Q11.23 13.85 10.69 13.31Q10.15 12.77 10.15 12Q10.15 11.23 10.69 10.69Q11.23 10.15 12 10.15Q12.77 10.15 13.31 10.69Q13.85 11.23 13.85 12Q13.85 12.77 13.31 13.31ZM13.31 20.14Q12.77 20.68 12 20.68Q11.23 20.68 10.69 20.14Q10.15 19.61 10.15 18.83Q10.15 18.06 10.69 17.52Q11.23 16.98 12 16.98Q12.77 16.98 13.31 17.52Q13.85 18.06 13.85 18.83Q13.85 19.61 13.31 20.14Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Movie — film_fill */
    val Movie: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Movie",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M3.71 20.46Q1.04 20.46 1.04 17.84V6.16Q1.04 3.54 3.71 3.54H20.29Q22.96 3.54 22.96 6.16V17.84Q22.96 20.46 20.29 20.46ZM3.71 19H20.29Q21.5 19 21.5 17.76V6.24Q21.5 5 20.29 5H3.71Q2.5 5 2.5 6.24V17.76Q2.5 19 3.71 19ZM3.75 7.14V6.37Q3.75 5.98 4.18 5.98H5.04Q5.43 5.98 5.43 6.37V7.14Q5.43 7.53 5.04 7.53H4.18Q3.75 7.53 3.75 7.14ZM18.62 7.14V6.37Q18.62 5.98 19 5.98H19.86Q20.25 5.98 20.25 6.37V7.14Q20.25 7.53 19.86 7.53H19Q18.62 7.53 18.62 7.14ZM6.76 10.88V6.46Q6.76 6.03 7.19 6.03H16.81Q17.24 6.03 17.24 6.46V10.88Q17.24 11.31 16.81 11.31H7.19Q6.76 11.31 6.76 10.88ZM3.75 9.77V8.99Q3.75 8.61 4.18 8.61H5.04Q5.43 8.61 5.43 8.99V9.77Q5.43 10.15 5.04 10.15H4.18Q3.75 10.15 3.75 9.77ZM18.62 9.77V8.99Q18.62 8.61 19 8.61H19.86Q20.25 8.61 20.25 8.99V9.77Q20.25 10.15 19.86 10.15H19Q18.62 10.15 18.62 9.77ZM3.75 12.39V11.61Q3.75 11.23 4.18 11.23H5.04Q5.43 11.23 5.43 11.61V12.39Q5.43 12.77 5.04 12.77H4.18Q3.75 12.77 3.75 12.39ZM18.62 12.39V11.61Q18.62 11.23 19 11.23H19.86Q20.25 11.23 20.25 11.61V12.39Q20.25 12.77 19.86 12.77H19Q18.62 12.77 18.62 12.39ZM6.76 17.54V13.16Q6.76 12.73 7.19 12.73H16.81Q17.24 12.73 17.24 13.16V17.54Q17.24 17.97 16.81 17.97H7.19Q6.76 17.97 6.76 17.54ZM3.75 15.01V14.23Q3.75 13.85 4.18 13.85H5.04Q5.43 13.85 5.43 14.23V15.01Q5.43 15.39 5.04 15.39H4.18Q3.75 15.39 3.75 15.01ZM18.62 15.01V14.23Q18.62 13.85 19 13.85H19.86Q20.25 13.85 20.25 14.23V15.01Q20.25 15.39 19.86 15.39H19Q18.62 15.39 18.62 15.01ZM3.75 17.63V16.86Q3.75 16.47 4.18 16.47H5.04Q5.43 16.47 5.43 16.86V17.63Q5.43 18.02 5.04 18.02H4.18Q3.75 18.02 3.75 17.63ZM18.62 17.63V16.86Q18.62 16.47 19 16.47H19.86Q20.25 16.47 20.25 16.86V17.63Q20.25 18.02 19.86 18.02H19Q18.62 18.02 18.62 17.63Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Notifications — bell_fill */
    val Notifications: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Notifications",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M4.7 17.97Q4.05 17.97 3.69 17.65Q3.32 17.33 3.32 16.86Q3.32 16.6 3.41 16.34Q3.49 16.08 3.73 15.78Q3.96 15.48 4.07 15.33Q4.18 15.18 4.59 14.77Q5 14.36 5.04 14.32Q5.73 13.59 5.9 11.31Q5.98 5.68 9.34 4.44Q9.59 3.49 10.3 2.89Q11.01 2.29 12 2.29Q12.99 2.29 13.7 2.89Q14.41 3.49 14.66 4.44Q18.02 5.68 18.14 11.31Q18.32 13.63 18.96 14.32Q20.68 16.04 20.68 16.86Q20.68 17.33 20.31 17.65Q19.95 17.97 19.3 17.97ZM9.21 19.26H14.84Q14.75 20.29 13.93 21Q13.12 21.71 12 21.71Q10.88 21.71 10.09 21Q9.29 20.29 9.21 19.26Z"), fill = SolidColor(Color.Black)).build()
    }

    /** NotificationsNone — bell */
    val NotificationsNone: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.NotificationsNone",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M4.7 18.19Q4.05 18.19 3.69 17.87Q3.32 17.54 3.32 17.07Q3.32 16.9 3.36 16.71Q3.41 16.51 3.54 16.3Q3.66 16.08 3.75 15.93Q3.84 15.78 4.05 15.54Q4.27 15.31 4.35 15.2Q4.44 15.09 4.7 14.84Q4.95 14.58 5.04 14.49Q5.73 13.76 5.9 11.48Q5.98 5.9 9.34 4.65Q9.55 3.71 10.28 3.11Q11.01 2.5 12 2.5Q12.99 2.5 13.72 3.11Q14.45 3.71 14.66 4.65Q18.02 5.9 18.14 11.48Q18.32 13.8 18.96 14.49Q20.68 16.21 20.68 17.07Q20.68 17.54 20.31 17.87Q19.95 18.19 19.3 18.19H15.44Q15.35 19.56 14.38 20.53Q13.42 21.5 12 21.5Q10.58 21.5 9.64 20.53Q8.69 19.56 8.61 18.19H10.02Q10.07 19.13 10.6 19.67Q11.14 20.21 12 20.21Q12.86 20.21 13.4 19.67Q13.93 19.13 13.98 18.19ZM5.12 16.81H18.92V16.68Q18.83 16.55 18.38 16.08Q17.93 15.61 17.71 15.35Q16.77 14.28 16.64 11.61Q16.55 6.63 13.8 5.9Q13.46 5.81 13.46 5.47Q13.42 4.74 13.03 4.29Q12.64 3.84 12 3.84Q10.67 3.84 10.58 5.47Q10.58 5.81 10.2 5.9Q7.45 6.63 7.36 11.61Q7.23 14.32 6.33 15.35Q6.11 15.61 5.66 16.08Q5.21 16.55 5.12 16.68Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Palette — paintbrush_fill */
    val Palette: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Palette",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M8.52 9.96Q7.57 9.01 8.52 7.85Q9.8 6.35 10.6 4.22Q11.39 2.1 11.65 1.71Q12.64 0.94 13.54 1.62L18.4 6.44Q18.18 8.5 15.86 10.82Q15.65 11.08 15.78 11.21Q16.08 11.51 17.75 10.47Q19.43 9.44 20.42 8.5L21.36 9.44Q22.35 10.47 21.32 11.51L16.72 16.06Q15.69 17.09 14.7 16.1ZM2.97 17.95Q3.36 17.56 4.13 17.14Q4.91 16.71 5.85 16.23Q6.8 15.76 7.14 15.59L4.56 13.01Q3.44 11.85 4.52 10.78L5.12 10.17Q6.19 9.1 7.35 10.26L14.66 17.52Q15.82 18.68 14.7 19.8L14.14 20.36Q13.03 21.47 11.87 20.31L9.29 17.74Q9.12 18.04 8.64 19.03Q8.17 20.01 7.74 20.77Q7.31 21.52 6.93 21.9Q6.11 22.72 5.06 22.7Q4 22.68 3.1 21.78Q2.2 20.87 2.16 19.82Q2.11 18.77 2.97 17.95ZM4.35 20.49Q4.95 21.09 5.51 20.49Q5.98 19.93 5.51 19.37Q4.95 18.81 4.35 19.37Q3.79 19.93 4.35 20.49Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Password — lock_fill */
    val Password: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Password",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M16.9 8.26V10.45Q18.4 10.67 18.4 12.39V19.39Q18.4 21.32 16.55 21.32H7.45Q5.6 21.32 5.6 19.39V12.39Q5.6 10.67 7.06 10.5V8.26Q7.06 5.55 8.5 4.12Q9.94 2.68 12 2.68Q14.06 2.68 15.48 4.12Q16.9 5.55 16.9 8.26ZM8.56 8.05V10.45H15.44V8.05Q15.44 6.2 14.47 5.15Q13.5 4.09 12 4.09Q10.5 4.09 9.53 5.15Q8.56 6.2 8.56 8.05Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Pause — pause_fill */
    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Pause",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M7.62 19.52Q6.37 19.52 6.37 18.27V5.73Q6.37 4.48 7.62 4.48H9.68Q10.93 4.48 10.93 5.73V18.27Q10.93 19.52 9.68 19.52ZM14.28 19.52Q13.07 19.52 13.07 18.27V5.73Q13.07 4.48 14.28 4.48H16.38Q17.63 4.48 17.63 5.73V18.27Q17.63 19.52 16.38 19.52Z"), fill = SolidColor(Color.Black)).build()
    }

    /** People — person_two_fill */
    val People: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.People",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.99 8.22Q12.99 6.76 13.96 5.75Q14.92 4.74 16.21 4.74Q17.5 4.74 18.47 5.75Q19.43 6.76 19.43 8.22Q19.43 9.72 18.47 10.75Q17.5 11.79 16.21 11.79Q14.92 11.79 13.96 10.75Q12.99 9.72 12.99 8.22ZM8.91 11.05Q8.09 11.96 6.93 11.96Q5.77 11.96 4.93 11.05Q4.09 10.15 4.09 8.86Q4.09 7.57 4.93 6.71Q5.77 5.86 6.93 5.86Q8.09 5.86 8.91 6.71Q9.72 7.57 9.72 8.86Q9.72 10.15 8.91 11.05ZM2.42 19.26Q1 19.26 1 18.14Q1 16.34 2.68 14.77Q4.35 13.2 6.93 13.2Q8.95 13.2 10.5 14.23Q9.16 15.27 8.54 16.81Q7.92 18.36 8.56 19.26ZM11.14 19.26Q9.42 19.26 9.42 18.19Q9.42 16.47 11.36 14.86Q13.29 13.25 16.21 13.25Q19.13 13.25 21.07 14.86Q23 16.47 23 18.19Q23 19.26 21.28 19.26Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Person — person_fill */
    val Person: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Person",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M15.67 7.7Q15.67 9.42 14.58 10.58Q13.48 11.74 11.98 11.74Q10.47 11.74 9.4 10.56Q8.33 9.38 8.33 7.7Q8.33 6.03 9.4 4.87Q10.47 3.71 11.98 3.71Q13.48 3.71 14.58 4.87Q15.67 6.03 15.67 7.7ZM6.22 20.29Q4.24 20.29 4.24 19.05Q4.24 17.07 6.44 15.24Q8.63 13.42 11.98 13.42Q15.33 13.42 17.54 15.24Q19.76 17.07 19.76 19.05Q19.76 20.29 17.78 20.29Z"), fill = SolidColor(Color.Black)).build()
    }

    /** PersonAdd — person_badge_plus_fill */
    val PersonAdd: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.PersonAdd",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M18.08 6.03Q18.08 7.75 16.98 8.93Q15.89 10.11 14.38 10.11Q12.88 10.11 11.81 8.91Q10.73 7.7 10.73 6.03Q10.73 4.35 11.81 3.21Q12.88 2.07 14.38 2.07Q15.89 2.07 16.98 3.21Q18.08 4.35 18.08 6.03ZM14.38 11.74Q17.74 11.74 19.93 13.59Q22.12 15.44 22.12 17.41Q22.12 18.62 20.19 18.62H12.32Q12.49 18.06 12.49 17.24Q12.49 14.41 10.35 12.69Q12.24 11.74 14.38 11.74ZM6.56 21.93Q4.63 21.93 3.26 20.55Q1.88 19.18 1.88 17.24Q1.88 15.31 3.26 13.96Q4.63 12.6 6.56 12.6Q8.5 12.6 9.87 13.96Q11.25 15.31 11.25 17.24Q11.25 19.13 9.85 20.53Q8.46 21.93 6.56 21.93ZM7.17 19.73V17.8H8.93Q9.49 17.8 9.49 17.24Q9.49 16.68 8.93 16.68H7.17V14.79Q7.17 14.23 6.56 14.23Q5.96 14.23 5.96 14.79V16.68H4.2Q3.64 16.68 3.64 17.24Q3.64 17.8 4.2 17.8H5.96V19.73Q5.96 20.29 6.56 20.29Q7.17 20.29 7.17 19.73Z"), fill = SolidColor(Color.Black)).build()
    }

    /** PlayArrow — play_fill */
    val PlayArrow: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.PlayArrow",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M6.16 19.78Q5.04 19.78 5.04 18.49V5.51Q5.04 4.22 6.16 4.22Q6.59 4.22 7.19 4.57L17.93 10.75Q18.96 11.31 18.96 12Q18.96 12.69 17.93 13.25L7.19 19.43Q6.59 19.78 6.16 19.78Z"), fill = SolidColor(Color.Black)).build()
    }

    /** PlayCircle — play_circle */
    val PlayCircle: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.PlayCircle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM6.48 17.54Q8.76 19.82 12.02 19.82Q15.29 19.82 17.56 17.54Q19.84 15.27 19.84 12Q19.84 8.73 17.54 6.46Q15.24 4.18 11.98 4.18Q8.71 4.18 6.46 6.46Q4.2 8.73 4.2 12Q4.2 15.27 6.48 17.54ZM10.39 15.39Q10.09 15.61 9.79 15.46Q9.49 15.31 9.49 15.01V8.99Q9.49 8.69 9.79 8.56Q10.09 8.43 10.39 8.61L15.33 11.57Q15.59 11.74 15.59 12.02Q15.59 12.3 15.33 12.47Z"), fill = SolidColor(Color.Black)).build()
    }

    /** PlayCircleFilled — play_circle_fill */
    val PlayCircleFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.PlayCircleFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM10.3 15.57 15.5 12.52Q15.8 12.34 15.8 12.02Q15.8 11.7 15.5 11.53L10.3 8.48Q10 8.3 9.7 8.41Q9.4 8.52 9.4 8.82V15.18Q9.4 15.52 9.7 15.63Q10 15.74 10.3 15.57Z"), fill = SolidColor(Color.Black)).build()
    }

    /** PlaylistAdd — text_badge_plus */
    val PlaylistAdd: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.PlaylistAdd",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M7.4 12.64Q5.47 12.64 4.09 11.27Q2.72 9.89 2.72 7.96Q2.72 6.03 4.09 4.65Q5.47 3.28 7.4 3.28Q9.34 3.28 10.71 4.65Q12.09 6.03 12.09 7.96Q12.09 9.89 10.69 11.27Q9.29 12.64 7.4 12.64ZM14.28 6.24Q13.59 6.24 13.59 5.55Q13.59 4.87 14.28 4.87H20.55Q20.85 4.87 21.07 5.06Q21.28 5.25 21.28 5.55Q21.28 5.86 21.07 6.05Q20.85 6.24 20.55 6.24ZM8 10.45V8.52H9.77Q10.32 8.52 10.32 7.96Q10.32 7.4 9.77 7.4H8V5.47Q8 4.91 7.4 4.91Q6.8 4.91 6.8 5.47V7.4H5.04Q4.48 7.4 4.48 7.96Q4.48 8.52 5.04 8.52H6.8V10.45Q6.8 11.01 7.4 11.01Q8 11.01 8 10.45ZM14.28 11.1Q13.98 11.1 13.78 10.88Q13.59 10.67 13.59 10.37Q13.59 9.68 14.28 9.68H20.55Q20.85 9.68 21.07 9.87Q21.28 10.07 21.28 10.37Q21.28 10.67 21.07 10.88Q20.85 11.1 20.55 11.1ZM3.41 15.91Q2.72 15.91 2.72 15.22Q2.72 14.92 2.91 14.71Q3.11 14.49 3.41 14.49H20.55Q20.85 14.49 21.07 14.71Q21.28 14.92 21.28 15.22Q21.28 15.52 21.07 15.72Q20.85 15.91 20.55 15.91ZM3.41 20.72Q2.72 20.72 2.72 20.04Q2.72 19.35 3.41 19.35H20.55Q20.85 19.35 21.07 19.54Q21.28 19.73 21.28 20.04Q21.28 20.34 21.07 20.53Q20.85 20.72 20.55 20.72Z"), fill = SolidColor(Color.Black)).build()
    }

    /** PriorityHigh — exclamationmark */
    val PriorityHigh: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.PriorityHigh",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 15.7Q11.16 15.7 11.16 14.88L11.08 4.14Q11.08 3.75 11.36 3.49Q11.63 3.23 11.98 3.23Q12.37 3.23 12.64 3.49Q12.92 3.75 12.92 4.14L12.84 14.88Q12.84 15.7 12.02 15.7ZM12.92 20.38Q12.54 20.77 11.98 20.77Q11.42 20.77 11.05 20.38Q10.69 19.99 10.69 19.43Q10.69 18.88 11.05 18.51Q11.42 18.14 11.98 18.14Q12.54 18.14 12.92 18.51Q13.31 18.88 13.31 19.43Q13.31 19.99 12.92 20.38Z"), fill = SolidColor(Color.Black)).build()
    }

    /** PrivacyTip — lock_shield */
    val PrivacyTip: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.PrivacyTip",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12 21.28Q11.74 21.28 11.4 21.11Q7.14 18.7 5.75 17.33Q4.35 15.95 4.35 13.59V6.54Q4.35 5.43 5.55 4.91Q8.65 3.66 11.23 2.85Q11.61 2.72 12 2.72Q12.39 2.72 12.77 2.85Q17.93 4.7 18.45 4.91Q19.65 5.43 19.65 6.54V13.59Q19.65 15.95 18.25 17.35Q16.86 18.75 12.64 21.11Q12.3 21.28 12 21.28ZM12.6 19.39Q16.17 17.24 17.18 16.23Q18.19 15.22 18.19 13.25V6.8Q18.19 6.37 17.89 6.29Q17.03 5.98 14.79 5.15Q12.56 4.31 12.39 4.27Q12.13 4.18 12 4.18Q11.91 4.18 11.66 4.27Q6.24 6.24 6.11 6.29Q5.81 6.37 5.81 6.8V13.25Q5.81 15.22 6.82 16.21Q7.83 17.2 11.44 19.39Q11.74 19.61 12 19.61Q12.26 19.61 12.6 19.39ZM9.72 16.04Q8.78 16.04 8.78 15.05V11.48Q8.78 10.62 9.51 10.5V9.38Q9.51 8.13 10.2 7.34Q10.88 6.54 12 6.54Q13.12 6.54 13.83 7.34Q14.54 8.13 14.54 9.38V10.45Q15.27 10.58 15.27 11.48V15.05Q15.27 16.04 14.28 16.04ZM10.45 9.29V10.45H13.55V9.29Q13.55 8.48 13.12 7.98Q12.69 7.49 12 7.49Q11.31 7.49 10.88 7.98Q10.45 8.48 10.45 9.29Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Refresh — arrow_clockwise */
    val Refresh: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Refresh",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M11.68 11.27Q10.95 11.27 10.95 10.54Q10.95 10.24 11.16 10.02L13.91 7.27Q13.18 7.1 11.98 7.1Q9.19 7.1 7.25 9.04Q5.32 10.97 5.32 13.76Q5.32 16.55 7.25 18.49Q9.19 20.42 11.98 20.42Q14.77 20.42 16.71 18.49Q18.64 16.55 18.64 13.76Q18.64 12.99 19.37 12.99Q20.14 12.99 20.14 13.76Q20.14 17.16 17.76 19.54Q15.37 21.93 11.98 21.93Q8.58 21.93 6.22 19.54Q3.86 17.16 3.86 13.76Q3.86 10.37 6.22 8Q8.58 5.64 11.98 5.64Q12.79 5.64 13.57 5.77L11.12 3.36Q10.95 3.19 10.95 2.85Q10.95 2.07 11.63 2.07Q11.98 2.07 12.19 2.29L15.97 6.16Q16.23 6.41 16.23 6.71Q16.23 7.02 15.97 7.27L12.19 11.05Q11.98 11.27 11.68 11.27Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Replay — arrow_counterclockwise */
    val Replay: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Replay",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.32 11.27Q12.02 11.27 11.81 11.05L7.98 7.27Q7.77 7.06 7.77 6.71Q7.77 6.37 7.98 6.16L11.81 2.29Q12.02 2.07 12.32 2.07Q13.05 2.07 13.05 2.85Q13.05 3.15 12.84 3.36L10.39 5.77Q11.16 5.64 11.98 5.64Q15.37 5.64 17.76 8Q20.14 10.37 20.14 13.76Q20.14 17.16 17.76 19.54Q15.37 21.93 11.98 21.93Q8.58 21.93 6.22 19.54Q3.86 17.16 3.86 13.76Q3.86 13.46 4.07 13.22Q4.29 12.99 4.63 12.99Q5.32 12.99 5.32 13.76Q5.32 16.55 7.25 18.49Q9.19 20.42 11.98 20.42Q14.77 20.42 16.71 18.49Q18.64 16.55 18.64 13.76Q18.64 10.97 16.71 9.04Q14.77 7.1 11.98 7.1Q10.82 7.1 10.09 7.27L12.84 10.02Q13.05 10.24 13.05 10.54Q13.05 11.27 12.32 11.27Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Replay10 — gobackward */
    val Replay10: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Replay10",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 22.27Q8.15 22.27 5.38 19.52Q2.61 16.77 2.61 12.9Q2.61 10.62 3.66 8.63Q4.72 6.63 6.52 5.3Q6.82 5.08 7.17 5.12Q7.51 5.17 7.68 5.47Q8.07 6.07 7.42 6.59Q4.16 8.95 4.16 12.9Q4.16 16.17 6.46 18.45Q8.76 20.72 12.02 20.72Q15.29 20.72 17.54 18.45Q19.8 16.17 19.8 12.9Q19.8 10.11 18.1 7.98Q16.4 5.86 13.78 5.25V6.59Q13.78 7.06 13.48 7.21Q13.18 7.36 12.79 7.06L9.87 5Q9.14 4.48 9.87 3.96L12.84 1.9Q13.22 1.64 13.5 1.77Q13.78 1.9 13.78 2.38V3.66Q17.05 4.31 19.22 6.93Q21.39 9.55 21.39 12.9Q21.39 16.77 18.62 19.52Q15.85 22.27 12.02 22.27Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Reply — arrowshape_turn_up_left_fill */
    val Reply: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Reply",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M11.1 20.46Q10.54 20.46 9.81 19.86L2.55 12.99Q2.07 12.52 2.07 12Q2.07 11.48 2.55 11.01L9.81 4.22Q10.62 3.54 11.05 3.54Q11.53 3.54 11.85 3.88Q12.17 4.22 12.17 4.7V8.18H12.43Q17.24 8.18 19.58 11.05Q21.93 13.93 21.93 19.22Q21.93 19.78 21.65 20.12Q21.37 20.46 20.98 20.46Q20.25 20.46 19.86 19.78Q18.7 17.59 16.96 16.73Q15.22 15.87 12.43 15.87H12.17V19.39Q12.17 19.82 11.85 20.14Q11.53 20.46 11.1 20.46Z"), fill = SolidColor(Color.Black)).build()
    }

    /** RocketLaunch — rocket_fill */
    val RocketLaunch: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.RocketLaunch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M19.6 2.65Q19.73 2.61 19.95 2.61Q20.72 2.78 20.59 3.51Q20.08 6.65 19.22 8.8Q18.36 10.86 16.08 13.83Q15.35 14.81 15.22 16.06Q15.01 17.82 14.49 18.47Q12.51 20.62 10.75 21.35Q10.71 21.39 10.58 21.39Q10.24 21.39 10.24 20.96L10.54 17.35V17.26Q10.54 16.92 10.11 16.92Q9.12 17.01 8.22 16.19Q7.31 15.42 7.31 14.6V14.51Q7.23 14.17 6.84 14.26L3.92 15.03Q3.75 15.12 3.62 15.03Q3.28 14.9 3.45 14.51Q4.74 11.55 5.47 10.82Q6.07 10.22 8 9.62Q8.99 9.36 9.76 8.58Q12.56 5.75 14.1 4.85Q15.87 3.81 19.6 2.65ZM13.85 10.02Q14.36 10.56 15.09 10.56Q15.82 10.56 16.34 10.02Q16.85 9.49 16.85 8.76Q16.85 8.03 16.34 7.51Q15.82 6.99 15.09 6.99Q14.36 6.99 13.85 7.51Q13.33 8.03 13.33 8.76Q13.33 9.49 13.85 10.02ZM7.44 16.1Q6.97 16.36 6.84 17.78Q6.84 18.21 7.23 18.21H7.27Q8.73 18.08 8.95 17.61Q8.99 17.74 8.99 17.99Q8.99 19.07 7.44 19.58L5.72 19.76H5.68Q5.29 19.76 5.29 19.33L5.47 17.61Q5.98 16.06 7.06 16.06Q7.31 16.06 7.44 16.1Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Search — search */
    val Search: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Search",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M10.41 17.41Q7.49 17.41 5.4 15.33Q3.32 13.25 3.32 10.32Q3.32 7.4 5.4 5.32Q7.49 3.23 10.41 3.23Q13.33 3.23 15.42 5.32Q17.5 7.4 17.5 10.32Q17.5 12.69 16.04 14.62L20.38 18.96Q20.68 19.26 20.68 19.69Q20.68 20.16 20.38 20.46Q20.08 20.77 19.65 20.77Q19.18 20.77 18.88 20.46L14.54 16.08Q12.64 17.41 10.41 17.41ZM6.5 14.23Q8.13 15.87 10.41 15.87Q12.69 15.87 14.32 14.23Q15.95 12.6 15.95 10.32Q15.95 8.05 14.32 6.41Q12.69 4.78 10.41 4.78Q8.13 4.78 6.5 6.41Q4.87 8.05 4.87 10.32Q4.87 12.6 6.5 14.23Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Security — lock_shield_fill */
    val Security: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Security",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M11.98 21.15Q11.72 21.15 11.38 20.98Q7.21 18.62 5.83 17.26Q4.46 15.91 4.46 13.55V6.63Q4.46 5.47 5.62 5.04Q6.52 4.7 11.25 2.98Q11.63 2.85 11.98 2.85Q12.37 2.85 12.75 2.98Q17.05 4.52 18.34 5.04Q19.54 5.55 19.54 6.63V13.55Q19.54 15.91 18.17 17.26Q16.79 18.62 12.62 20.98Q12.28 21.15 11.98 21.15ZM8.76 15.05Q8.76 16.04 9.7 16.04H14.3Q15.24 16.04 15.24 15.05V11.48Q15.24 10.58 14.51 10.45V9.38Q14.51 8.13 13.8 7.34Q13.1 6.54 11.98 6.54Q10.86 6.54 10.17 7.34Q9.49 8.13 9.49 9.38V10.5Q8.76 10.62 8.76 11.48ZM10.43 10.45V9.29Q10.43 8.48 10.86 7.98Q11.29 7.49 11.98 7.49Q12.71 7.49 13.14 7.98Q13.57 8.48 13.57 9.29V10.45Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Send — paperplane_fill */
    val Send: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Send",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M13.87 21.62Q12.88 21.62 12.45 20.04L10.99 15.18Q10.78 14.36 11.21 13.85L20.62 3.71Q20.79 3.54 20.62 3.36Q20.49 3.23 20.27 3.41L10.17 12.82Q9.7 13.29 8.88 13.03L3.9 11.53Q2.35 11.1 2.35 10.11Q2.35 9.21 3.73 8.69L19.58 2.63Q20.23 2.38 20.66 2.38Q21.65 2.38 21.65 3.32Q21.65 3.79 21.39 4.44L15.37 20.21Q14.81 21.62 13.87 21.62Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Settings — gear */
    val Settings: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Settings",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M11.25 20.94 10.73 21.93Q10.6 22.31 10.17 22.23Q9.83 22.14 9.74 21.75L9.62 20.64Q8.67 20.38 8.24 20.16L7.42 20.89Q7.12 21.2 6.78 20.98Q6.48 20.81 6.56 20.38L6.78 19.3Q6.26 18.96 5.66 18.36L4.67 18.83Q4.29 19 4.03 18.66Q3.77 18.4 3.99 18.06L4.59 17.07Q4.33 16.68 3.9 15.82L2.74 15.91Q2.35 15.91 2.22 15.57Q2.1 15.22 2.44 14.96L3.3 14.23Q3.13 13.59 3.04 12.86L2.01 12.52Q1.62 12.39 1.62 12Q1.62 11.61 2.01 11.48L3.04 11.14Q3.08 10.41 3.3 9.77L2.44 9.04Q2.1 8.78 2.22 8.48Q2.4 8.09 2.74 8.09L3.9 8.13Q4.24 7.45 4.59 6.93L3.99 5.94Q3.77 5.68 4.03 5.34Q4.29 5 4.67 5.17L5.66 5.6Q6.13 5.12 6.78 4.7L6.56 3.62Q6.48 3.19 6.78 3.02Q7.12 2.8 7.42 3.11L8.24 3.84Q9.01 3.54 9.62 3.36L9.74 2.25Q9.83 1.86 10.17 1.77Q10.6 1.69 10.73 2.07L11.25 3.06Q11.38 3.06 11.61 3.04Q11.85 3.02 11.98 3.02Q12.11 3.02 12.34 3.04Q12.58 3.06 12.71 3.06L13.22 2.07Q13.35 1.69 13.78 1.77Q14.13 1.86 14.21 2.25L14.38 3.36Q14.99 3.54 15.72 3.84L16.53 3.11Q16.83 2.8 17.18 3.02Q17.52 3.23 17.44 3.62L17.18 4.7Q17.82 5.12 18.29 5.6L19.33 5.17Q19.67 5.04 19.93 5.34Q20.23 5.64 19.97 5.94L19.37 6.93Q19.88 7.7 20.1 8.13L21.22 8.09Q21.56 8.09 21.73 8.48Q21.86 8.82 21.52 9.04L20.66 9.77Q20.87 10.41 20.92 11.14L21.99 11.48Q22.38 11.66 22.38 12Q22.38 12.34 21.99 12.52L20.92 12.82Q20.87 13.59 20.66 14.23L21.52 14.96Q21.9 15.18 21.73 15.57Q21.6 15.91 21.22 15.91L20.1 15.82Q19.8 16.43 19.37 17.07L19.97 18.06Q20.19 18.4 19.93 18.66Q19.67 18.96 19.33 18.83L18.29 18.36Q17.69 18.96 17.18 19.3L17.44 20.38Q17.52 20.77 17.18 20.98Q16.83 21.2 16.53 20.89L15.72 20.16Q15.37 20.34 14.38 20.64L14.21 21.75Q14.13 22.14 13.78 22.23Q13.35 22.31 13.22 21.93L12.71 20.94Q12.58 20.94 12.34 20.96Q12.11 20.98 11.98 20.98Q11.85 20.98 11.61 20.96Q11.38 20.94 11.25 20.94ZM14.3 11.4H19.46Q19.24 8.43 17.11 6.44Q14.99 4.44 11.98 4.44Q10.22 4.44 8.67 5.17L11.33 9.68Q11.63 9.59 11.98 9.59Q13.61 9.59 14.3 11.4ZM4.5 12Q4.5 15.87 7.55 18.14L10.3 13.68Q9.57 12.95 9.57 12.04Q9.57 11.1 10.3 10.37L7.64 5.81Q4.5 8.09 4.5 12ZM11.18 11.25Q10.86 11.57 10.86 12.04Q10.86 12.52 11.18 12.84Q11.51 13.16 11.98 13.16Q12.45 13.16 12.79 12.84Q13.14 12.52 13.14 12.04Q13.14 11.57 12.79 11.25Q12.45 10.93 11.98 10.93Q11.51 10.93 11.18 11.25ZM11.98 19.56Q14.94 19.56 17.09 17.56Q19.24 15.57 19.46 12.6H14.3Q13.65 14.45 11.98 14.45Q11.63 14.45 11.33 14.36L8.63 18.79Q10.13 19.56 11.98 19.56Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Share — square_arrow_up */
    val Share: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Share",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M11.27 14.45V5L11.36 3.62L10.71 4.31L9.34 5.77Q9.12 5.98 8.82 5.98Q8.13 5.98 8.13 5.34Q8.13 5.08 8.35 4.87L11.48 1.86Q11.74 1.6 12 1.6Q12.3 1.6 12.56 1.86L15.65 4.87Q15.87 5.08 15.87 5.34Q15.87 5.98 15.18 5.98Q14.92 5.98 14.71 5.77L13.29 4.31L12.69 3.62L12.73 5V14.45Q12.73 14.75 12.52 14.96Q12.3 15.18 12 15.18Q11.7 15.18 11.48 14.96Q11.27 14.75 11.27 14.45ZM6.71 22.4Q3.84 22.4 3.84 19.52V10.45Q3.84 7.62 6.71 7.62H9.29V9.08H6.76Q5.3 9.08 5.3 10.54V19.48Q5.3 20.89 6.76 20.89H17.29Q18.7 20.89 18.7 19.48V10.54Q18.7 9.08 17.29 9.08H14.75V7.62H17.29Q20.16 7.62 20.16 10.45V19.52Q20.16 22.4 17.29 22.4Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Shield — shield_fill */
    val Shield: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Shield",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M11.98 21.15Q11.72 21.15 11.38 20.98Q7.21 18.62 5.83 17.26Q4.46 15.91 4.46 13.55V6.63Q4.46 5.47 5.62 5.04Q6.52 4.7 11.25 2.98Q11.63 2.85 11.98 2.85Q12.37 2.85 12.75 2.98Q17.05 4.52 18.34 5.04Q19.54 5.55 19.54 6.63V13.55Q19.54 15.91 18.17 17.26Q16.79 18.62 12.62 20.98Q12.28 21.15 11.98 21.15Z"), fill = SolidColor(Color.Black)).build()
    }

    /** SkipNext — forward_end */
    val SkipNext: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.SkipNext",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M6.22 19.22Q5.66 19.22 5.28 18.81Q4.89 18.4 4.89 17.67V6.33Q4.89 5.6 5.28 5.19Q5.66 4.78 6.22 4.78Q6.69 4.78 7.29 5.12L16.66 10.62Q17.39 11.05 17.52 11.66V5.17Q17.52 4.87 17.76 4.63Q17.99 4.39 18.34 4.39Q18.64 4.39 18.88 4.63Q19.11 4.87 19.11 5.17V18.83Q19.11 19.13 18.88 19.37Q18.64 19.61 18.34 19.61Q17.99 19.61 17.76 19.37Q17.52 19.13 17.52 18.83V12.34Q17.39 12.95 16.66 13.38L7.29 18.88Q6.69 19.22 6.22 19.22ZM6.61 17.54Q6.65 17.54 6.82 17.46L15.59 12.26Q15.8 12.13 15.8 12Q15.8 11.87 15.59 11.74L6.82 6.54Q6.65 6.46 6.61 6.46Q6.39 6.46 6.39 6.76V17.24Q6.39 17.54 6.61 17.54Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Star — star_fill */
    val Star: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Star",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M5.69 21.59Q5.18 21.16 5.48 20.18L7.41 14.46L2.47 10.89Q1.57 10.29 1.82 9.6Q2.04 8.96 3.11 8.96L9.13 9L10.98 3.25Q11.32 2.21 12.01 2.21Q12.69 2.21 13.04 3.25L14.89 9L20.9 8.96Q21.98 8.96 22.19 9.6Q22.41 10.34 21.55 10.89L16.6 14.46L18.54 20.18Q18.84 21.16 18.32 21.59Q17.72 22.07 16.86 21.38L12.01 17.81L7.15 21.38Q6.29 22.07 5.69 21.59Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Subtitles — captions_bubble */
    val Subtitles: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Subtitles",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M7.53 21.54Q6.5 21.54 6.5 20.34V17.97H6.07Q4.01 17.97 2.93 16.88Q1.86 15.78 1.86 13.76V6.67Q1.86 4.65 2.93 3.56Q4.01 2.46 6.07 2.46H17.93Q19.99 2.46 21.07 3.56Q22.14 4.65 22.14 6.67V13.76Q22.14 15.78 21.07 16.88Q19.99 17.97 17.93 17.97H12.04L8.86 20.81Q8.09 21.54 7.53 21.54ZM7.92 19.82 10.84 16.9Q11.27 16.47 11.96 16.47H17.93Q20.68 16.47 20.68 13.72V6.67Q20.68 3.96 17.93 3.96H6.07Q3.32 3.96 3.32 6.67V13.72Q3.32 16.47 6.07 16.47H7.19Q7.92 16.47 7.92 17.16ZM6.24 11.48Q5.73 11.48 5.73 10.93Q5.73 10.41 6.24 10.41H10.02Q10.58 10.41 10.58 10.93Q10.58 11.48 10.02 11.48ZM11.96 11.48Q11.4 11.48 11.4 10.93Q11.4 10.41 11.96 10.41H17.89Q18.45 10.41 18.45 10.93Q18.45 11.48 17.89 11.48ZM6.24 13.89Q5.73 13.89 5.73 13.38Q5.73 12.82 6.24 12.82H7.79Q8.35 12.82 8.35 13.38Q8.35 13.89 7.79 13.89ZM9.72 13.89Q9.16 13.89 9.16 13.38Q9.16 12.82 9.72 12.82H14.32Q14.84 12.82 14.84 13.38Q14.84 13.89 14.32 13.89ZM16.21 13.89Q15.7 13.89 15.7 13.38Q15.7 12.82 16.21 12.82H17.89Q18.45 12.82 18.45 13.38Q18.45 13.89 17.89 13.89Z"), fill = SolidColor(Color.Black)).build()
    }

    /** SupportAgent — headphones */
    val SupportAgent: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.SupportAgent",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M3.17 17.2Q2.48 17.2 2.48 16.55V11.44Q2.48 7.79 5.08 5.47Q7.68 3.15 11.68 3.15H12.32Q16.32 3.15 18.92 5.47Q21.52 7.79 21.52 11.44V16.55Q21.52 17.2 20.83 17.2H20.36Q20.1 17.2 20.1 16.98V11.79Q20.1 8.52 17.87 6.54Q15.63 4.57 12.02 4.57Q8.41 4.57 6.16 6.54Q3.9 8.52 3.9 11.79V16.98Q3.9 17.2 3.69 17.2ZM5.83 20.85Q4.89 20.85 4.89 19.91V14.49Q4.89 13.55 5.83 13.55H6.69Q8.46 13.55 8.46 15.22V19.18Q8.46 20.85 6.69 20.85ZM17.31 20.85Q15.54 20.85 15.54 19.18V15.22Q15.54 13.55 17.31 13.55H18.21Q19.15 13.55 19.15 14.49V19.91Q19.15 20.85 18.21 20.85Z"), fill = SolidColor(Color.Black)).build()
    }

    /** SwitchAccount — arrow_right_arrow_left_square */
    val SwitchAccount: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.SwitchAccount",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M6.39 20.46Q3.51 20.46 3.51 17.63V6.37Q3.51 3.54 6.39 3.54H17.56Q20.49 3.54 20.49 6.37V17.63Q20.49 20.46 17.56 20.46ZM6.44 19H17.56Q18.98 19 18.98 17.54V6.46Q18.98 5 17.56 5H6.44Q5.02 5 5.02 6.46V17.54Q5.02 19 6.44 19ZM15.72 9.77H10.95L9.53 9.68L10.56 10.54L11.29 11.14Q11.46 11.27 11.46 11.61Q11.46 12.21 10.86 12.21Q10.6 12.21 10.43 12.04L7.9 9.68Q7.68 9.46 7.68 9.12Q7.68 8.82 7.9 8.61L10.43 6.2Q10.6 6.03 10.86 6.03Q11.46 6.03 11.46 6.63Q11.46 6.93 11.29 7.06L10.56 7.7L9.53 8.56L10.95 8.48H15.72Q16.32 8.48 16.32 9.12Q16.32 9.77 15.72 9.77ZM16.32 14.75Q16.32 15.09 16.1 15.31L13.57 17.67Q13.4 17.84 13.14 17.84Q12.54 17.84 12.54 17.24Q12.54 16.94 12.71 16.81L13.44 16.21L14.47 15.31L13.05 15.39H8.28Q7.68 15.39 7.68 14.75Q7.68 14.15 8.28 14.15H13.05L14.47 14.19L13.44 13.33L12.71 12.73Q12.54 12.6 12.54 12.3Q12.54 11.7 13.14 11.7Q13.44 11.7 13.57 11.83L16.1 14.23Q16.32 14.45 16.32 14.75Z"), fill = SolidColor(Color.Black)).build()
    }

    /** SystemUpdate — arrow_down_circle */
    val SystemUpdate: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.SystemUpdate",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM6.48 17.54Q8.76 19.82 12.02 19.82Q15.29 19.82 17.56 17.54Q19.84 15.27 19.84 12Q19.84 8.73 17.54 6.46Q15.24 4.18 11.98 4.18Q8.71 4.18 6.46 6.46Q4.2 8.73 4.2 12Q4.2 15.27 6.48 17.54ZM12.02 16.77Q11.72 16.77 11.46 16.51L8.33 13.38Q8.15 13.2 8.15 12.9Q8.15 12.26 8.84 12.26Q9.14 12.26 9.31 12.43L10.47 13.59L11.38 14.71L11.29 12.77V7.96Q11.29 7.66 11.51 7.47Q11.72 7.27 12.02 7.27Q12.71 7.27 12.71 7.96V12.77L12.62 14.71L13.57 13.59L14.69 12.43Q14.86 12.26 15.16 12.26Q15.85 12.26 15.85 12.9Q15.85 13.2 15.67 13.38L12.54 16.51Q12.28 16.77 12.02 16.77Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Tv — tv_fill */
    val Tv: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Tv",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M3.15 17.37Q1 17.37 1 15.22V5.68Q1 3.54 3.15 3.54H20.85Q23 3.54 23 5.68V15.22Q23 17.37 20.85 17.37ZM17.29 20.46H6.71Q6.41 20.46 6.18 20.25Q5.94 20.04 5.94 19.69Q5.94 19.35 6.18 19.13Q6.41 18.92 6.71 18.92H17.29Q17.59 18.92 17.82 19.13Q18.06 19.35 18.06 19.69Q18.06 20.04 17.82 20.25Q17.59 20.46 17.29 20.46Z"), fill = SolidColor(Color.Black)).build()
    }

    /** VerifiedUser — checkmark_shield */
    val VerifiedUser: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.VerifiedUser",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12 21.28Q11.74 21.28 11.4 21.11Q7.14 18.7 5.75 17.33Q4.35 15.95 4.35 13.59V6.54Q4.35 5.43 5.55 4.91Q8.65 3.66 11.23 2.85Q11.61 2.72 12 2.72Q12.39 2.72 12.77 2.85Q17.93 4.7 18.45 4.91Q19.65 5.43 19.65 6.54V13.59Q19.65 15.95 18.25 17.35Q16.86 18.75 12.64 21.11Q12.3 21.28 12 21.28ZM12.6 19.39Q16.17 17.24 17.18 16.23Q18.19 15.22 18.19 13.25V6.8Q18.19 6.37 17.89 6.29Q17.03 5.98 14.79 5.15Q12.56 4.31 12.39 4.27Q12.13 4.18 12 4.18Q11.91 4.18 11.66 4.27Q6.24 6.24 6.11 6.29Q5.81 6.37 5.81 6.8V13.25Q5.81 15.22 6.82 16.21Q7.83 17.2 11.44 19.39Q11.74 19.61 12 19.61Q12.26 19.61 12.6 19.39ZM10.84 16.34Q10.45 16.34 10.07 15.91L7.49 12.73Q7.27 12.43 7.27 12.17Q7.27 11.87 7.49 11.63Q7.7 11.4 8 11.4Q8.39 11.4 8.69 11.79L10.8 14.58L14.96 7.92Q15.27 7.49 15.61 7.49Q16.38 7.49 16.38 8.18Q16.38 8.48 16.17 8.78L11.61 15.91Q11.36 16.34 10.84 16.34Z"), fill = SolidColor(Color.Black)).build()
    }

    /** ViewList — list_bullet */
    val ViewList: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.ViewList",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M4.7 7.23Q4.35 7.57 3.88 7.57Q3.41 7.57 3.06 7.23Q2.72 6.89 2.72 6.41Q2.72 5.94 3.06 5.6Q3.41 5.25 3.88 5.25Q4.35 5.25 4.7 5.6Q5.04 5.94 5.04 6.41Q5.04 6.89 4.7 7.23ZM7.96 7.19Q7.23 7.19 7.23 6.41Q7.23 5.68 7.96 5.68H20.51Q21.28 5.68 21.28 6.41Q21.28 6.76 21.07 6.97Q20.85 7.19 20.51 7.19ZM4.7 12.82Q4.35 13.16 3.88 13.16Q3.41 13.16 3.06 12.82Q2.72 12.47 2.72 12Q2.72 11.53 3.06 11.18Q3.41 10.84 3.88 10.84Q4.35 10.84 4.7 11.18Q5.04 11.53 5.04 12Q5.04 12.47 4.7 12.82ZM7.96 12.73Q7.23 12.73 7.23 12Q7.23 11.27 7.96 11.27H20.51Q21.28 11.27 21.28 12Q21.28 12.73 20.51 12.73ZM4.7 18.4Q4.35 18.75 3.88 18.75Q3.41 18.75 3.06 18.4Q2.72 18.06 2.72 17.59Q2.72 17.11 3.06 16.77Q3.41 16.43 3.88 16.43Q4.35 16.43 4.7 16.77Q5.04 17.11 5.04 17.59Q5.04 18.06 4.7 18.4ZM7.96 18.32Q7.23 18.32 7.23 17.59Q7.23 16.81 7.96 16.81H20.51Q20.85 16.81 21.07 17.03Q21.28 17.24 21.28 17.59Q21.28 18.32 20.51 18.32Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Visibility — eye */
    val Visibility: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Visibility",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12 18.9Q9.77 18.9 7.62 18.06Q5.47 17.22 4.07 16.06Q2.68 14.9 1.84 13.76Q1 12.62 1 11.98Q1 11.33 1.84 10.22Q2.68 9.1 4.07 7.94Q5.47 6.78 7.62 5.94Q9.77 5.1 12 5.1Q16.3 5.1 19.65 7.72Q23 10.35 23 11.98Q23 12.62 22.16 13.74Q21.32 14.86 19.95 16.04Q18.57 17.22 16.43 18.06Q14.28 18.9 12 18.9ZM21.58 11.98Q21.58 11.59 20.81 10.69Q20.04 9.79 18.81 8.8Q17.59 7.81 15.72 7.08Q13.85 6.35 12 6.35Q10.15 6.35 8.28 7.08Q6.41 7.81 5.19 8.8Q3.96 9.79 3.19 10.69Q2.42 11.59 2.42 11.98Q2.42 12.62 3.66 13.91Q4.91 15.2 7.25 16.4Q9.59 17.61 12 17.61Q14.41 17.61 16.75 16.4Q19.09 15.2 20.34 13.91Q21.58 12.62 21.58 11.98ZM12 16.49Q10.11 16.49 8.8 15.16Q7.49 13.83 7.49 11.98Q7.49 10.09 8.8 8.78Q10.11 7.47 12 7.47Q13.89 7.47 15.2 8.78Q16.51 10.09 16.51 11.98Q16.51 13.83 15.18 15.16Q13.85 16.49 12 16.49ZM10.95 13.03Q11.4 13.48 12 13.48Q12.6 13.48 13.05 13.03Q13.5 12.58 13.5 11.98Q13.5 11.38 13.05 10.93Q12.6 10.47 12 10.47Q11.4 10.47 10.95 10.93Q10.5 11.38 10.5 11.98Q10.5 12.58 10.95 13.03Z"), fill = SolidColor(Color.Black)).build()
    }

    /** VisibilityOff — eye_slash */
    val VisibilityOff: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.VisibilityOff",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M18.19 19.07 4.91 5.79Q4.74 5.62 4.74 5.36Q4.74 5.15 4.93 4.95Q5.12 4.76 5.34 4.76Q5.6 4.76 5.77 4.93L19.05 18.17Q19.22 18.34 19.22 18.64Q19.22 18.9 19.03 19.07Q18.83 19.24 18.62 19.24Q18.36 19.24 18.19 19.07ZM12 5.36Q14.32 5.36 16.47 6.18Q18.62 6.99 19.99 8.13Q21.37 9.27 22.18 10.39Q23 11.51 23 12.15Q23 12.92 21.88 14.32Q20.77 15.72 19 16.88L18.02 15.89Q19.56 14.94 20.59 13.8Q21.62 12.67 21.62 12.15Q21.62 11.76 20.85 10.88Q20.08 10 18.85 9.04Q17.63 8.07 15.76 7.34Q13.89 6.61 12 6.61Q10.67 6.61 9.25 7.04L8.22 6.01Q10.15 5.36 12 5.36ZM12 18.98Q9.72 18.98 7.57 18.14Q5.43 17.31 4.05 16.17Q2.68 15.03 1.84 13.91Q1 12.79 1 12.15Q1 11.38 2.18 9.96Q3.36 8.54 5.21 7.38L6.2 8.37Q4.61 9.36 3.49 10.52Q2.38 11.68 2.38 12.15Q2.38 12.58 3.15 13.48Q3.92 14.38 5.15 15.35Q6.37 16.32 8.24 17.03Q10.11 17.74 12 17.74Q13.5 17.74 15.01 17.26L16.04 18.29Q14.06 18.98 12 18.98ZM16.08 13.91 10.24 8.11Q11.18 7.72 12 7.72Q13.85 7.72 15.16 9.01Q16.47 10.3 16.47 12.15Q16.47 13.14 16.08 13.91ZM12 16.62Q10.15 16.62 8.84 15.29Q7.53 13.96 7.53 12.15Q7.53 11.16 8 10.22L13.93 16.15Q12.99 16.62 12 16.62Z"), fill = SolidColor(Color.Black)).build()
    }

    /** VolumeUp — speaker_three_fill */
    val VolumeUp: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.VolumeUp",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f, autoMirror = true
        ).addPath(pathData = addPathNodes("M19.91 19.48Q19.43 19.13 19.82 18.62Q21.8 15.82 21.8 12.04Q21.8 8.43 19.82 5.47Q19.43 4.91 19.91 4.57Q20.42 4.18 20.81 4.74Q23 7.87 23 12.04Q23 16.17 20.81 19.3Q20.46 19.78 19.91 19.48ZM9.51 18.96Q8.95 18.96 8.48 18.49L5.12 15.26Q5.08 15.22 4.91 15.22H2.63Q1 15.22 1 13.46V10.54Q1 8.82 2.63 8.82H4.91Q5.04 8.82 5.12 8.73L8.48 5.55Q9.04 5 9.51 5Q9.89 5 10.15 5.27Q10.41 5.55 10.41 5.94V18.06Q10.41 18.44 10.15 18.7Q9.89 18.96 9.51 18.96ZM16.73 16.51Q18.1 14.58 18.1 12.04Q18.1 9.51 16.77 7.53Q16.43 6.93 16.86 6.63Q17.33 6.28 17.71 6.8Q19.3 8.99 19.3 12.04Q19.3 14.96 17.71 17.24Q17.33 17.76 16.86 17.41Q16.38 17.07 16.73 16.51ZM13.8 15.35Q13.29 15.05 13.68 14.45Q14.41 13.42 14.41 12.04Q14.41 10.67 13.68 9.64Q13.25 9.03 13.8 8.69Q14.32 8.35 14.66 8.86Q15.61 10.15 15.61 12.04Q15.61 13.89 14.66 15.18Q14.32 15.69 13.8 15.35Z"), fill = SolidColor(Color.Black)).build()
    }

    /** Warning — exclamationmark_triangle */
    val Warning: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.Warning",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M4.91 20.72Q3.79 20.72 3.08 19.99Q2.38 19.26 2.38 18.19Q2.38 17.54 2.72 16.94L9.81 4.57Q10.54 3.28 12 3.28Q13.46 3.28 14.19 4.57L21.28 16.94Q21.62 17.54 21.62 18.19Q21.62 19.26 20.92 19.99Q20.21 20.72 19.09 20.72ZM4.95 19.26H19.05Q19.52 19.26 19.84 18.94Q20.16 18.62 20.16 18.19Q20.16 17.97 19.99 17.63L12.9 5.25Q12.6 4.74 12 4.74Q11.4 4.74 11.05 5.25L4.01 17.63Q3.88 17.89 3.88 18.19Q3.88 18.62 4.18 18.94Q4.48 19.26 4.95 19.26ZM11.27 13.76 11.14 8.91Q11.14 8.09 12 8.09Q12.34 8.09 12.6 8.35Q12.86 8.61 12.86 8.95L12.73 13.76Q12.73 14.54 12 14.54Q11.27 14.54 11.27 13.76ZM12.99 16.55Q12.99 16.94 12.69 17.22Q12.39 17.5 12 17.5Q11.61 17.5 11.31 17.22Q11.01 16.94 11.01 16.55Q11.01 16.17 11.29 15.89Q11.57 15.61 12 15.61Q12.43 15.61 12.71 15.87Q12.99 16.12 12.99 16.55Z"), fill = SolidColor(Color.Black)).build()
    }

    /** WbSunny — sun_max_fill */
    val WbSunny: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.WbSunny",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.77 2.8V4.74Q12.77 5.08 12.54 5.32Q12.3 5.55 12 5.55Q11.66 5.55 11.42 5.3Q11.18 5.04 11.18 4.74V2.8Q11.18 2.5 11.42 2.27Q11.66 2.03 12 2.03Q12.34 2.03 12.56 2.25Q12.77 2.46 12.77 2.8ZM16.55 6.33 17.93 4.95Q18.49 4.39 19.05 4.95Q19.61 5.51 19.05 6.07L17.67 7.45Q17.11 8 16.55 7.45Q16 6.89 16.55 6.33ZM6.29 7.45 4.95 6.07Q4.39 5.51 4.95 4.95Q5.51 4.39 6.07 4.95L7.45 6.33Q8 6.89 7.45 7.45Q7.23 7.66 6.87 7.66Q6.5 7.66 6.29 7.45ZM8.69 8.69Q10.07 7.32 12 7.32Q13.93 7.32 15.31 8.69Q16.68 10.07 16.68 12Q16.68 13.93 15.31 15.33Q13.93 16.73 12 16.73Q10.07 16.73 8.69 15.33Q7.32 13.93 7.32 12Q7.32 10.07 8.69 8.69ZM21.15 12.82H19.22Q18.92 12.82 18.68 12.58Q18.45 12.34 18.45 12Q18.45 11.66 18.68 11.42Q18.92 11.18 19.22 11.18H21.15Q21.45 11.18 21.71 11.42Q21.97 11.66 21.97 12Q21.97 12.34 21.71 12.58Q21.45 12.82 21.15 12.82ZM2.85 11.18H4.74Q5.04 11.18 5.3 11.42Q5.55 11.66 5.55 12Q5.55 12.34 5.3 12.58Q5.04 12.82 4.74 12.82H2.85Q2.55 12.82 2.29 12.58Q2.03 12.34 2.03 12Q2.03 11.66 2.29 11.42Q2.55 11.18 2.85 11.18ZM17.67 16.55 19.05 17.93Q19.61 18.49 19.05 19.05Q18.45 19.65 17.93 19.09L16.55 17.67Q16 17.11 16.55 16.55Q17.11 16 17.67 16.55ZM4.95 17.93 6.29 16.55Q6.5 16.34 6.87 16.34Q7.23 16.34 7.45 16.55Q8 17.11 7.45 17.67L6.07 19.05Q5.86 19.26 5.49 19.26Q5.12 19.26 4.91 19.05Q4.35 18.53 4.95 17.93ZM12.77 19.26V21.2Q12.77 21.54 12.56 21.75Q12.34 21.97 12 21.97Q11.66 21.97 11.42 21.73Q11.18 21.5 11.18 21.2V19.26Q11.18 18.96 11.42 18.7Q11.66 18.45 12 18.45Q12.3 18.45 12.54 18.68Q12.77 18.92 12.77 19.26Z"), fill = SolidColor(Color.Black)).build()
    }

    /** WifiOff — wifi_slash */
    val WifiOff: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.WifiOff",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M19.77 20.63 3.23 4.08Q2.76 3.57 3.23 3.09Q3.79 2.62 4.26 3.09L20.76 19.64Q21.23 20.11 20.76 20.63Q20.29 21.1 19.77 20.63ZM20.29 12.63Q16.72 8.98 11.78 9.11L9.37 6.7Q10.66 6.45 12 6.45Q15 6.45 17.73 7.67Q20.46 8.9 22.09 10.87Q22.31 11.09 22.09 11.39L20.85 12.59Q20.55 12.89 20.29 12.63ZM3.14 12.59 1.94 11.39Q1.68 11.09 1.9 10.87Q3.32 9.2 5.64 7.99L7.57 9.97Q5.38 10.92 3.75 12.59Q3.44 12.89 3.14 12.59ZM6.84 16.33 5.46 14.95Q5.25 14.74 5.42 14.48Q6.97 12.68 9.55 11.95L11.91 14.27Q9.33 14.27 7.44 16.29Q7.14 16.63 6.84 16.33ZM18.1 15.43 14.7 12.03Q17.11 12.76 18.57 14.48Q18.78 14.74 18.57 14.95ZM12 21.14Q11.74 21.14 11.31 20.71L9.16 18.65Q8.94 18.43 9.07 18.22Q10.15 16.76 12 16.76Q13.76 16.76 14.92 18.18Q15.09 18.43 14.87 18.65L12.73 20.71Q12.3 21.14 12 21.14Z"), fill = SolidColor(Color.Black)).build()
    }

    /** ZoomIn — zoom_in */
    val ZoomIn: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.ZoomIn",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M10.41 17.41Q7.49 17.41 5.4 15.33Q3.32 13.25 3.32 10.32Q3.32 7.4 5.4 5.32Q7.49 3.23 10.41 3.23Q13.33 3.23 15.42 5.32Q17.5 7.4 17.5 10.32Q17.5 12.69 16.04 14.62L20.38 18.96Q20.68 19.26 20.68 19.69Q20.68 20.16 20.38 20.46Q20.08 20.77 19.65 20.77Q19.18 20.77 18.88 20.46L14.54 16.08Q12.64 17.41 10.41 17.41ZM6.5 14.23Q8.13 15.87 10.41 15.87Q12.69 15.87 14.32 14.23Q15.95 12.6 15.95 10.32Q15.95 8.05 14.32 6.41Q12.69 4.78 10.41 4.78Q8.13 4.78 6.5 6.41Q4.87 8.05 4.87 10.32Q4.87 12.6 6.5 14.23ZM11.14 13.07Q11.14 13.76 10.41 13.76Q9.64 13.76 9.64 13.07V11.01H7.79Q7.1 11.01 7.1 10.32Q7.1 9.64 7.79 9.64H9.64V7.62Q9.64 7.32 9.87 7.1Q10.11 6.89 10.41 6.89Q10.71 6.89 10.93 7.1Q11.14 7.32 11.14 7.62V9.64H12.99Q13.29 9.64 13.5 9.83Q13.72 10.02 13.72 10.32Q13.72 10.62 13.5 10.82Q13.29 11.01 12.99 11.01H11.14Z"), fill = SolidColor(Color.Black)).build()
    }

    /** MoonStars — moon_stars_fill */
    val MoonStars: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.MoonStars",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M13.1 6.71Q12.88 5.51 12.64 5.28Q12.41 5.04 11.21 4.82Q11.03 4.82 11.03 4.65Q11.03 4.44 11.21 4.44Q12.41 4.18 12.64 3.94Q12.88 3.71 13.1 2.55Q13.1 2.38 13.27 2.38Q13.44 2.38 13.44 2.55Q13.65 3.71 13.89 3.94Q14.13 4.18 15.33 4.44Q15.5 4.44 15.5 4.65Q15.5 4.82 15.33 4.82Q14.17 5.04 13.91 5.3Q13.65 5.55 13.44 6.71Q13.44 6.89 13.27 6.89Q13.1 6.89 13.1 6.71ZM17.65 13.12Q17.35 13.12 17.35 12.82Q17.13 11.01 16.73 10.62Q16.32 10.24 14.38 9.89Q14.13 9.85 14.13 9.55Q14.13 9.25 14.38 9.25Q16.28 8.99 16.68 8.61Q17.09 8.22 17.35 6.33Q17.35 6.03 17.65 6.03Q17.99 6.03 17.99 6.33Q18.21 8.13 18.62 8.52Q19.03 8.91 20.92 9.25Q21.22 9.34 21.22 9.55Q21.22 9.85 20.92 9.89Q19.03 10.2 18.62 10.6Q18.21 11.01 17.99 12.82Q17.99 13.12 17.65 13.12ZM10.73 21.62Q7.25 21.62 5.02 19.39Q2.78 17.16 2.78 13.8Q2.78 11.27 4.09 9.19Q5.4 7.1 7.51 6.29Q8.03 6.07 8.33 6.37Q8.54 6.67 8.33 7.14Q7.81 8.09 7.81 9.98Q7.81 13.03 9.66 14.86Q11.51 16.68 14.64 16.68Q16.23 16.68 17.26 16.25Q17.78 16.12 17.95 16.3Q18.25 16.6 17.99 17.07Q17.01 19.22 15.12 20.42Q13.22 21.62 10.73 21.62Z"), fill = SolidColor(Color.Black)).build()
    }

    /** PlusCircle — plus_circle */
    val PlusCircle: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.PlusCircle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M12.02 21.41Q8.15 21.41 5.38 18.64Q2.61 15.87 2.61 12Q2.61 8.13 5.36 5.36Q8.11 2.59 11.98 2.59Q15.8 2.59 18.6 5.38Q21.39 8.18 21.39 12Q21.39 15.87 18.62 18.64Q15.85 21.41 12.02 21.41ZM6.48 17.54Q8.76 19.82 12.02 19.82Q15.29 19.82 17.56 17.54Q19.84 15.27 19.84 12Q19.84 8.73 17.54 6.46Q15.24 4.18 11.98 4.18Q8.71 4.18 6.46 6.46Q4.2 8.73 4.2 12Q4.2 15.27 6.48 17.54ZM11.21 15.48V12.77H8.37Q7.47 12.77 7.47 12Q7.47 11.23 8.37 11.23H11.21V8.35Q11.21 7.49 11.98 7.49Q12.75 7.49 12.75 8.35V11.23H15.63Q16.53 11.23 16.53 12Q16.53 12.77 15.63 12.77H12.75V15.48Q12.75 16.38 11.98 16.38Q11.21 16.38 11.21 15.48Z"), fill = SolidColor(Color.Black)).build()
    }

    /**
     * moon_stars (مفرّغ) — بديل رمضان الأخف. التبديل سطر واحد في القائمة
     * الجانبية: `CupIcons.MoonStarsOutline` مكان `CupIcons.MoonStars`.
     */
    val MoonStarsOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "CupIcons.MoonStarsOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(pathData = addPathNodes("M13.31 6.84Q13.1 6.84 13.1 6.67Q12.88 5.47 12.67 5.23Q12.45 5 11.25 4.78Q11.08 4.78 11.08 4.61Q11.08 4.44 11.25 4.44Q12.41 4.22 12.64 3.99Q12.88 3.75 13.1 2.55Q13.1 2.38 13.31 2.38Q13.48 2.38 13.48 2.55Q13.7 3.71 13.96 3.96Q14.21 4.22 15.37 4.44Q15.54 4.44 15.54 4.61Q15.54 4.78 15.37 4.78Q14.21 5 13.96 5.25Q13.7 5.51 13.48 6.67Q13.48 6.84 13.31 6.84ZM17.69 13.07Q17.39 13.07 17.39 12.82Q17.18 10.97 16.77 10.58Q16.36 10.2 14.43 9.85Q14.17 9.77 14.17 9.55Q14.17 9.25 14.43 9.21Q16.36 8.86 16.75 8.5Q17.13 8.13 17.39 6.29Q17.39 5.98 17.69 5.98Q18.04 5.98 18.04 6.29Q18.25 8.13 18.64 8.5Q19.03 8.86 20.96 9.21Q21.26 9.29 21.26 9.55Q21.26 9.77 20.92 9.85Q18.98 10.2 18.62 10.56Q18.25 10.93 18.04 12.77Q18.04 13.07 17.69 13.07ZM10.78 21.62Q7.25 21.62 5 19.37Q2.74 17.11 2.74 13.72Q2.74 11.14 4.05 9.08Q5.36 7.02 7.51 6.16Q8.15 5.9 8.41 6.24Q8.67 6.5 8.41 7.14Q7.94 8.09 7.94 9.94Q7.94 12.99 9.77 14.77Q11.59 16.55 14.69 16.55Q16.15 16.55 17.31 16.12Q17.82 15.91 18.08 16.17Q18.38 16.47 18.12 17.07Q17.18 19.22 15.24 20.42Q13.31 21.62 10.78 21.62ZM10.82 20.25Q14.43 20.25 16.32 17.67Q15.67 17.89 14.34 17.89Q10.86 17.89 8.71 15.8Q6.56 13.72 6.56 10.32Q6.56 8.86 6.91 7.92Q4.16 9.98 4.16 13.59Q4.16 16.47 6.03 18.36Q7.9 20.25 10.82 20.25Z"), fill = SolidColor(Color.Black)).build()
    }
}
