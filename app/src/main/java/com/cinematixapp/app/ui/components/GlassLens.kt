package com.cinematixapp.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap

/**
 * عدسة التكبير: ترجمة حرفية لـ `shaders/lens.frag` من Karawan Cinema v1.9.
 *
 * AGSL موجود منذ API 33، فالصنف كله خلف [RequiresApi]، ولا يُنشأ إلا بعد فحص
 * `Build.VERSION.SDK_INT`. كل المقاسات بالبكسل، لأن DrawScope في Compose
 * بالبكسل، واللقطة أيضاً ببكسل النافذة.
 *
 * إن رفض مُجمّع AGSL الشيدر وقت التشغيل فلا يُرمى استثناء إلى الواجهة:
 * [shader] يصير null، ويعود الشريط إلى الفقاعة الشفافة العادية، وتُسجَّل الرسالة
 * مرة واحدة في logcat بوسم CinematixNav.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class GlassLensShader {

    private val runtime: RuntimeShader? = runCatching { RuntimeShader(SRC) }.getOrElse { e ->
        android.util.Log.e("CinematixNav", "AGSL rejected the lens shader", e)
        // الرفض نهائي للجلسة: لا تُعاد المحاولة في كل نزول إصبع
        rejected = true
        null
    }

    private var bitmapShader: BitmapShader? = null
    /**
     * البتماب الوحيد المحفوظ. هو ما يبقي البكسلات حيّة بعد أن يُسقط الشريط
     * مرجعه إلى `ImageBitmap`: `BitmapShader` يحفظ البتماب أيضاً
     * (`BitmapShader.mBitmap` في AOSP)، والمرجع هنا صريح لا اعتماداً عليه.
     */
    private var held: Bitmap? = null
    /** رقم آخر لقطة استُلمت: تغيّره يعني لقطة جديدة بلا مقارنة مراجع */
    private var heldGeneration: Int = -1
    private var shotW: Float = 0f
    private var shotH: Float = 0f

    /** null حين يرفض النظام الشيدر؛ عندها يبقى الشريط على البديل الشفاف. */
    val shader: Shader? get() = runtime

    /** صورة صالحة محفوظة داخل الشيدر */
    val ready: Boolean get() = bitmapShader != null

    /**
     * يستلم اللقطة ويملكها: لا يحتفظ الشريط بأي مرجع إليها بعدها. البتماب
     * السابق يُسقط هنا، فلا تعيش صورتان على الشاشة الواحدة.
     *
     * @param generation رقم التصوير؛ يكفي تغيّره ليعرف الشيدر أنها لقطة جديدة
     * @return false إن لم تصلح اللقطة (شيدر مرفوض، أو HARDWARE تعذّر نسخها)
     */
    fun take(shot: ImageBitmap, generation: Int): Boolean {
        val r = runtime ?: return false
        if (generation == heldGeneration && bitmapShader != null) return true
        val bmp = readableBitmap(shot) ?: return false
        val bs = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        bitmapShader = bs
        held = bmp
        heldGeneration = generation
        shotW = shot.width.toFloat()
        shotH = shot.height.toFloat()
        r.setInputShader("u_img", bs)
        return true
    }

    /** يُحرّر البتماب المحفوظ قبل تصوير شاشة جديدة: القمة تبقى نسخة واحدة */
    fun dropShot() {
        bitmapShader = null
        held = null
        heldGeneration = -1
        shotW = 0f
        shotH = 0f
    }

    /**
     * يُحدّث الصورة الموحّدة والأرقام قبل الرسم. يعيد false إن لم تكن هناك
     * لقطة محفوظة لهذا الرقم، فلا يُرسم شيء ويُترك المكان للبديل.
     *
     * @param press قيمة الضغط كما هي، بلا قصّ (الشيدر نفسه يقصّها 0..1)
     */
    fun update(
        generation: Int,
        sizeWidthPx: Float,
        sizeHeightPx: Float,
        press: Float,
        originXPx: Float,
        originYPx: Float
    ): Boolean {
        val r = runtime ?: return false
        if (bitmapShader == null || generation != heldGeneration) return false
        r.setFloatUniform("u_size", sizeWidthPx, sizeHeightPx)
        r.setFloatUniform("u_press", press)
        r.setFloatUniform("u_origin", originXPx, originYPx)
        r.setFloatUniform("u_shot", shotW, shotH)
        return true
    }

    /**
     * `BitmapShader` لا يقرأ `Config.HARDWARE` على كل الأجهزة، وبعض اللقطات
     * تخرج هكذا. تُنسخ مرة واحدة إلى ARGB_8888، والنسخة هي ما يُحفظ.
     */
    private fun readableBitmap(shot: ImageBitmap): Bitmap? {
        val src = shot.asAndroidBitmap()
        if (src.config != Bitmap.Config.HARDWARE) return src
        val copy = runCatching { src.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
        if (copy == null) {
            android.util.Log.e("CinematixNav", "lens: hardware bitmap could not be copied")
            return null
        }
        return copy
    }

    companion object {
        /**
         * رُفض الشيدر مرة في هذه العملية. الشريط يقرؤه فيتوقف عن التصوير
         * وعن فرع الشيدر معاً، ويبقى على الفقاعة الشفافة حتى إعادة التشغيل.
         */
        @Volatile
        var rejected: Boolean = false
            private set

        /**
         * `lens.frag` سطراً بسطر:
         *  - `FlutterFragCoord().xy` ← معامل `main`
         *  - `texture(u_img, uv)` ← `u_img.eval(uv * u_shot)` لأن eval يأخذ بكسل
         *  - `vec2/vec3` ← `float2/float3`
         *  - المخرج `vec4(col*aa, aa)` أي ألفا مُسبقة الضرب، وهي صيغة AGSL نفسها
         */
        const val SRC = """
uniform shader u_img;
uniform float2 u_size;
uniform float u_press;
uniform float2 u_origin;
uniform float2 u_shot;

float3 scr(float2 q) {
    float2 loc = (q * 0.5 + 0.5) * u_size;
    float2 uv = (u_origin + loc) / u_shot;
    float2 px = clamp(uv, float2(0.001), float2(0.999)) * u_shot;
    return u_img.eval(px).rgb;
}

half4 main(float2 fragCoord) {
    float2 p = fragCoord / u_size * 2.0 - 1.0;
    float r = length(p);
    float t = clamp(u_press, 0.0, 1.0);
    if (r >= 1.0) {
        return half4(0.0);
    }
    float f = mix(1.0, 0.80 + 0.14 * r * r * r * r, t);
    float d = 0.012 * smoothstep(0.55, 1.0, r) * t;
    float3 col = float3(
        scr(p * f * (1.0 - d)).r,
        scr(p * f).g,
        scr(p * f * (1.0 + d)).b
    );
    col = mix(col, float3(0.9, 0.92, 0.96), 0.04 * t);
    float rim = smoothstep(0.84, 1.0, r);
    float2 n = p / max(r, 1e-4);
    float s1 = pow(max(dot(n, normalize(float2(-0.55, -0.83))), 0.0), 3.0);
    float s2 = pow(max(dot(n, normalize(float2(0.55, 0.83))), 0.0), 4.0);
    col += (s1 * 0.55 + s2 * 0.30) * rim * rim * t + rim * rim * 0.08 * t;
    float aa = smoothstep(1.0, 0.975, r);
    return half4(half3(col * aa), half(aa));
}
"""
    }
}
