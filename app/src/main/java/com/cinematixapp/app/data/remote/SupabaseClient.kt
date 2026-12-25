package com.cinematixapp.app.data.remote

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.ktor.client.engine.okhttp.OkHttp

object SupabaseClient {
    private const val SUPABASE_URL = "https://fdgtoudlhmubrynleedh.supabase.co"
    private const val SUPABASE_KEY = "sb_publishable_qnRJP_KjokFunklYVeUXng_VvZYN1zJ"

    val client = createSupabaseClient(
        supabaseUrl = SUPABASE_URL,
        supabaseKey = SUPABASE_KEY
    ) {
        httpEngine = OkHttp.create()
        install(Postgrest)
        install(Realtime)
    }
}
