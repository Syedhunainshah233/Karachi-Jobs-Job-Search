package com.syedtechdevelopers.karachijobs.data

import com.syedtechdevelopers.karachijobs.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

object Backend {
    val client: SupabaseClient by lazy {
        createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY) {
            install(Auth)
            install(Postgrest)
            install(Storage)
        }
    }

    const val CV_BUCKET = "cvs"
    const val LOGO_BUCKET = "logos"
    const val SITE = "https://syedhunainshah233.github.io/Karachi-Jobs-Job-Search"
    const val AUTH_REDIRECT = "$SITE/auth.html"
    const val PRIVACY_URL = "$SITE/privacy.html"
    const val TERMS_URL = "$SITE/terms.html"
}
