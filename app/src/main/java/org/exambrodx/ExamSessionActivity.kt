package org.exambrodx

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import org.exambrodx.security.EdxExamDocument

class ExamSessionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val examJson = intent.getStringExtra(EXTRA_EXAM_JSON)
        val exam = runCatching {
            requireNotNull(examJson) { "Exam package data is missing." }
            EdxExamDocument.fromJson(examJson).also { it.validate(allowDraft = false) }
        }.getOrElse {
            Toast.makeText(this, "Unable to open this exam package.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        setContent {
            ExamSessionScreen(exam = exam, onExit = { finish() })
        }
    }

    companion object {
        const val EXTRA_EXAM_JSON = "org.exambrodx.extra.EXAM_JSON"
    }
}
