package org.exambrodx

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import org.exambrodx.platform.ZeroStateReset
import org.exambrodx.platform.ZsrExitGate
import org.exambrodx.security.EdxExamDocument

class ExamSessionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val language = AppLanguage.fromTag(intent.getStringExtra(EXTRA_LANGUAGE))
        val profile = runCatching { AppearanceProfile.valueOf(intent.getStringExtra(EXTRA_APPEARANCE_PROFILE) ?: "") }.getOrDefault(AppearanceProfile.FOLLOW_APP_DEFAULT)
        val nativeTypefaceProfile = runCatching {
            NativeTypefaceProfile.valueOf(intent.getStringExtra(EXTRA_NATIVE_TYPEFACE_PROFILE) ?: "")
        }.getOrDefault(NativeTypefaceProfile.SYSTEM_DEFAULT)
        val examJson = intent.getStringExtra(EXTRA_EXAM_JSON)
        val exam = runCatching {
            requireNotNull(examJson) { language.text("activity.package_missing") }
            EdxExamDocument.fromJson(examJson).also { it.validate(allowDraft = false) }
        }.getOrElse {
            Toast.makeText(this, language.text("activity.package_open_error"), Toast.LENGTH_LONG).show()
            finish()
            return
        }
        setContent {
            ExamSessionScreen(
                exam = exam,
                language = language.tag,
                appearanceProfile = profile,
                nativeTypefaceProfile = nativeTypefaceProfile,
                onExit = { finish() },
                onFinish = { confirmZeroStateToken(exam) }
            )
        }
    }

    private fun confirmZeroStateToken(exam: EdxExamDocument) {
        val language = AppLanguage.fromTag(intent.getStringExtra(EXTRA_LANGUAGE))
        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        input.hint = language.text("zsr.token_hint")
        AlertDialog.Builder(this)
            .setTitle(language.text("zsr.token_title"))
            .setView(input)
            .setNegativeButton(language.text("native.cancel"), null)
            .setPositiveButton(language.text("zsr.finish")) { _, _ ->
                if (ZsrExitGate.tokenMatches(exam.zsrSecret, input.text.toString())) {
                    Toast.makeText(this, language.text("zsr.exit_started"), Toast.LENGTH_LONG).show()
                    ZeroStateReset.wipeAllData(this)
                } else {
                    Toast.makeText(this, language.text("zsr.token_invalid"), Toast.LENGTH_LONG).show()
                }
            }
            .show()
    }

    companion object {
        const val EXTRA_EXAM_JSON = "org.exambrodx.extra.EXAM_JSON"
        const val EXTRA_LANGUAGE = "org.exambrodx.extra.LANGUAGE"
        const val EXTRA_APPEARANCE_PROFILE = "org.exambrodx.extra.APPEARANCE_PROFILE"
        const val EXTRA_NATIVE_TYPEFACE_PROFILE = "org.exambrodx.extra.NATIVE_TYPEFACE_PROFILE"
    }
}
