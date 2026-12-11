package org.exambrodx

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class ExamDirectoryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val language = AppLanguage.fromTag(intent.getStringExtra(EXTRA_LANGUAGE))
        val profile = runCatching {
            AppearanceProfile.valueOf(intent.getStringExtra(EXTRA_APPEARANCE_PROFILE) ?: "")
        }.getOrDefault(AppearanceProfile.FOLLOW_APP_DEFAULT)
        val nativeTypefaceProfile = runCatching {
            NativeTypefaceProfile.valueOf(intent.getStringExtra(EXTRA_NATIVE_TYPEFACE_PROFILE) ?: "")
        }.getOrDefault(NativeTypefaceProfile.SYSTEM_DEFAULT)
        setContent {
            ExamDirectoryScreen(
                language = language.tag,
                appearanceProfile = profile,
                nativeTypefaceProfile = nativeTypefaceProfile,
                onSelect = { candidate ->
                    setResult(RESULT_OK, Intent().putExtra(EXTRA_SELECTED_URL, candidate.url))
                    finish()
                }
            )
        }
    }

    companion object {
        const val EXTRA_SELECTED_URL = "org.exambrodx.extra.EXAM_DIRECTORY_URL"
        const val EXTRA_LANGUAGE = "org.exambrodx.extra.LANGUAGE"
        const val EXTRA_APPEARANCE_PROFILE = "org.exambrodx.extra.APPEARANCE_PROFILE"
        const val EXTRA_NATIVE_TYPEFACE_PROFILE = "org.exambrodx.extra.NATIVE_TYPEFACE_PROFILE"
    }
}
