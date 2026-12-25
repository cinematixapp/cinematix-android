package com.cinematixapp.app.data.remote

import com.cinematixapp.app.BuildConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.ktor.client.engine.okhttp.OkHttp

/**
 * بيانات Supabase تُقرأ من local.properties وقت البناء (BuildConfig) ولا تُكتب في المصدر.
 *
 * مهم: مفتاح النشر (publishable key) ليس سراً، فهو يُرسل مع كل تطبيق. الحماية الحقيقية
 * لبيانات التعليقات والإشعارات تأتي من سياسات RLS في مشروع Supabase نفسه.
 */
object SupabaseClient {
    private val SUPABASE_URL: String = BuildConfig.SUPABASE_URL
    private val SUPABASE_KEY: String = BuildConfig.SUPABASE_KEY

    val client = createSupabaseClient(
        supabaseUrl = SUPABASE_URL,
        supabaseKey = SUPABASE_KEY
    ) {
        httpEngine = OkHttp.create()
        install(Postgrest)
        install(Realtime)
    }
}
