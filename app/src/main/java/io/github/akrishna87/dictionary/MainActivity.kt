package io.github.akrishna87.dictionary

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.akrishna87.dictionary.ui.DictionaryApp
import io.github.akrishna87.dictionary.ui.DictionaryTheme

class MainActivity : ComponentActivity() {
    private val viewModel: DictionaryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, so the clock and battery icons must be light even when the phone is in light mode.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        if (savedInstanceState == null) handle(intent)
        setContent { DictionaryTheme { DictionaryApp(viewModel) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** "Define" from another app's text-selection menu. */
    private fun handle(intent: Intent?) {
        // The selection can be a whole page, or carry punctuation ("word,").
        val text = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.trim()?.take(100)?.trim { !it.isLetterOrDigit() }?.toString()
        if (!text.isNullOrEmpty()) {
            viewModel.onQueryChange(text)
            viewModel.open(text)
        }
    }
}
