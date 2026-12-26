package com.sairansorosie.form.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions as ComposeKeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.thelightphone.lp3Keyboard.ui.LayoutOptions
import com.thelightphone.lp3Keyboard.ui.SpecialKey
import com.thelightphone.lp3Keyboard.ui.viewmodel.EnQwertyLp3KeyboardViewModel
import com.thelightphone.lp3Keyboard.ui.viewmodel.Lp3RepeatableKeyboardCallback
import com.thelightphone.sdk.*
import com.thelightphone.sdk.ui.*
import com.thelightphone.sdk.ui.keyboard.LightEmbeddedLp3Keyboard
import kotlinx.coroutines.flow.MutableStateFlow

internal class TextEntryViewModel(val initial: String) : LightViewModel<String>() {
    val text = TextFieldState(initialText = initial, initialSelection = TextRange(initial.length))
    var discard by mutableStateOf(false)
}

/**
 * The pinned SDK's LightTextInputEditor clips long multiline text. Use its public embedded
 * LP3 keyboard and a scrolling Compose text field, without opening the Android IME on focus.
 * Keyboard callback pattern adapted from the bundled SDK TextInputKeyboardCallback;
 * upstream attribution and license are retained in the repository.
 */
internal class TextEntryScreen(activity: SealedLightActivity, private val title: String,
                               private val initial: String, private val singleLine: Boolean) :
    LightScreen<String, TextEntryViewModel>(activity) {
    override val viewModelClass = TextEntryViewModel::class.java
    override fun createViewModel() = TextEntryViewModel(initial)

    override fun goBack(result: String?) {
        when {
            result != null -> super.goBack(result)
            viewModel.discard -> viewModel.discard = false
            viewModel.text.text.toString() != initial -> viewModel.discard = true
            else -> super.goBack(null)
        }
    }

    private fun discard() = super.goBack(null)
    private fun submit() = goBack(viewModel.text.text.toString())

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            if (vm.discard) {
                EditorConfirmation("Discard changes?", "The previous text will remain unchanged.",
                    "Continue editing", "Discard", { vm.discard = false }, ::discard)
            } else {
                val state = vm.text
                val keyboardOptions = remember { MutableStateFlow(defaultKeyboardOptions()) }
                val keyboard = remember {
                    val callback = EditorKeyboardCallback(state, singleLine, ::submit)
                    val factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            EnQwertyLp3KeyboardViewModel<Unit>(
                                callback, keyboardOptionsFlow = keyboardOptions,
                                optionsForLayout = { LayoutOptions(!it.isRootLayout) },
                            ).apply { if (singleLine && initial.isBlank()) setCapsMode(true) } as T
                    }
                    ViewModelProvider(this@TextEntryScreen, factory)[EnQwertyLp3KeyboardViewModel::class.java]
                }
                val focus = remember { FocusRequester() }
                val typography = LightThemeTokens.typography
                val base = if (singleLine) typography.copy else typography.paragraph
                val style = base.copy(color = colors.content, fontSize = scaled(base.fontSize),
                    lineHeight = scaled(base.lineHeight), letterSpacing = scaled(base.letterSpacing))
                Column(Modifier.fillMaxSize().background(colors.background)) {
                    EditorHeader(title, { goBack() })
                    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 1f.gridUnitsAsDp(),
                        vertical = 1f.gridUnitsAsDp())) {
                        BasicTextField(state = state, modifier = Modifier.fillMaxWidth()
                            .then(if (singleLine) Modifier else Modifier.fillMaxHeight()).focusRequester(focus),
                            textStyle = style, cursorBrush = SolidColor(colors.content),
                            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(),
                            keyboardOptions = ComposeKeyboardOptions(showKeyboardOnFocus = false))
                    }
                    EditorRule()
                    LightEmbeddedLp3Keyboard(viewModel = keyboard,
                        additionalBottomHeight = 5f.gridUnitsAsDp(),
                        bottomBar = { LightBottomBar(items = listOf(LightBarButton.Text("Done", onClick = ::submit))) })
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
            }
        }
    }
}

@Composable
private fun scaled(value: TextUnit): TextUnit =
    if (value == TextUnit.Unspecified) value else value.value.designVerticalPxToSp()

private class EditorKeyboardCallback(private val state: TextFieldState, private val singleLine: Boolean,
                                     private val submit: () -> Unit) : Lp3RepeatableKeyboardCallback {
    override fun onKeyPressed(code: Int) = Unit
    override fun onSpecialKeyPressed(key: SpecialKey) {
        if (key == SpecialKey.Space) insert(" ")
    }
    override fun onKeyReleased(code: Int) = insert(buildString { appendCodePoint(code) })
    override fun onSpecialKeyReleased(key: SpecialKey) {
        when (key) {
            SpecialKey.Backspace -> backspace(false)
            SpecialKey.Return -> if (singleLine) submit() else insert("\n")
            else -> Unit
        }
    }
    override fun onKeyLongPressed(code: Int) = Unit
    override fun onSpecialKeyLongPressed(key: SpecialKey) {
        if (key == SpecialKey.Backspace) backspace(true)
    }
    override fun onKeyRepeated(code: Int) = onKeyReleased(code)
    override fun onSpecialKeyRepeated(specialKey: SpecialKey) {
        if (specialKey == SpecialKey.Space) insert(" ")
    }
    override fun onSubmitWord(word: CharSequence) = insert(word.toString())

    private fun insert(value: String) {
        val text = if (singleLine) value.replace('\n', ' ').replace('\r', ' ') else value
        state.edit {
            val start = selection.min
            replace(start, selection.max, text)
            selection = TextRange(start + text.length)
        }
    }

    private fun backspace(word: Boolean) {
        state.edit {
            val end = selection.max
            val start = if (selection.min != end) selection.min else {
                val before = state.text.subSequence(0, end)
                when {
                    before.isEmpty() -> end
                    word -> before.trimEnd().indexOfLast { it.isWhitespace() } + 1
                    else -> end - Character.charCount(Character.codePointBefore(before, before.length))
                }
            }
            if (start < end) replace(start, end, "")
            selection = TextRange(start)
        }
    }
}
