package moe.forpleuvoir.hiirosakura.test

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.forpleuvoir.compose_minecraft.platform.ui.text.MinecraftFonts
import moe.forpleuvoir.compose_minecraft.platform.ui.text.withColor
import moe.forpleuvoir.hiirosakura.HiiroSakura
import moe.forpleuvoir.hiirosakura.ui.compat.openComposeScreen
import moe.forpleuvoir.hiirosakura.ui.editor.codeEditorShortcuts
import moe.forpleuvoir.hiirosakura.ui.syntaxhighlight.HighlightLayer
import moe.forpleuvoir.hiirosakura.ui.syntaxhighlight.JexlSyntaxLanguage
import moe.forpleuvoir.hiirosakura.ui.syntaxhighlight.SyntaxHighlightDefaults
import moe.forpleuvoir.hiirosakura.ui.syntaxhighlight.SyntaxHighlightSpan
import moe.forpleuvoir.hiirosakura.ui.syntaxhighlight.SyntaxHighlighter
import moe.forpleuvoir.hiirosakura.ui.syntaxhighlight.SyntaxLanguage
import moe.forpleuvoir.hiirosakura.ui.syntaxhighlight.SyntaxScanner
import moe.forpleuvoir.hiirosakura.ui.syntaxhighlight.SyntaxToken
import moe.forpleuvoir.hiirosakura.ui.syntaxhighlight.compose.rememberSyntaxHighlightTransformation
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Button
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Text
import moe.forpleuvoir.ibukigourd.ui.sokitsu.TextField
import moe.forpleuvoir.ibukigourd.ui.sokitsu.theme.SokitsuTheme
import moe.forpleuvoir.ibukigourd.util.mc
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import java.lang.reflect.Method

private val log = HiiroSakura.logger

private const val VISIBLE_SPACE = '\u2423'

private const val JEXL_INITIAL = "var total = 1 + 2 + 3\nvar broken = * 4 // error\n// comment"
private const val DEMO_INITIAL = "val bad = 3  4\nval ok = \"fine\" + 42\n# note"
private const val CMP_INITIAL = "val bad = 3  4\nval ok = 42"
private const val SINGLE_INITIAL = "val single = 1 + 2 + 3 + 4 + 5 + 6 + 7 + 8 + 9 + 10 + 11 + 12"
private const val SINGLE_COMPOSE_START = 4
private const val SINGLE_COMPOSE_END = 10

/** 验收用词法: 关键字 Keyword、标识符 Identifier、数字 Number、字符串 String、注释 Comment，双空格中的第二个空格与 bad 作为 Error。 */
private object AcceptanceSyntaxLanguage : SyntaxLanguage {
    override val id: String = "hs-acceptance"

    override fun createScanner(): SyntaxScanner = SyntaxScanner { source, range, emit ->
        val start = range.start
        val end = range.end
        var pos = start
        while (pos < end) {
            val ch = source[pos]
            when {
                ch == '#' || (ch == '/' && pos + 1 < end && source[pos + 1] == '/') -> {
                    val commentStart = pos
                    while (pos < end && source[pos] != '\n') pos++
                    emit(SyntaxHighlightSpan(TextRange(commentStart, pos), SyntaxToken.Comment, priority = 100))
                }
                ch == '\'' || ch == '"' -> {
                    val quote = ch
                    val strStart = pos
                    pos++
                    while (pos < end && source[pos] != quote) pos++
                    if (pos < end) pos++
                    emit(SyntaxHighlightSpan(TextRange(strStart, pos), SyntaxToken.String, priority = 90))
                }
                ch.isDigit() -> {
                    val numStart = pos
                    while (pos < end && source[pos].isDigit()) pos++
                    emit(SyntaxHighlightSpan(TextRange(numStart, pos), SyntaxToken.Number, priority = 70))
                }
                ch.isLetter() || ch == '_' -> {
                    val idStart = pos
                    while (pos < end && (source[pos].isLetterOrDigit() || source[pos] == '_')) pos++
                    val word = source.subSequence(idStart, pos).toString()
                    when (word) {
                        "val", "var", "if", "else" -> emit(SyntaxHighlightSpan(TextRange(idStart, pos), SyntaxToken.Keyword, priority = 60))
                        "bad" -> emit(SyntaxHighlightSpan(TextRange(idStart, pos), SyntaxToken.Error, layer = HighlightLayer.Diagnostic, priority = 1000))
                        else -> emit(SyntaxHighlightSpan(TextRange(idStart, pos), SyntaxToken.Identifier, priority = 30))
                    }
                }
                ch == ' ' && pos + 1 < end && source[pos + 1] == ' ' -> {
                    emit(SyntaxHighlightSpan(TextRange(pos + 1, pos + 2), SyntaxToken.Error, layer = HighlightLayer.Diagnostic, priority = 1000))
                    pos += 2
                }
                ch in "=+-*/%<>!&|^~" -> {
                    emit(SyntaxHighlightSpan(TextRange(pos, pos + 1), SyntaxToken.Operator, priority = 10))
                    pos++
                }
                else -> pos++
            }
        }
    }
}

/** `/hstest syntax_highlight`: 打开 OutputTransformation 与 BasicText 富文本验收屏。 */
fun openTextFieldHighlightTest() {
    openComposeScreen {
        SokitsuTheme {
            TextFieldHighlightTestContent()
        }
    }
}

@Composable
private fun PageTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(if (selected) Color(0xFF3B4252) else Color(0xFF232831))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        BasicText(label, style = TextStyle(color = Color(0xFFECEFF1), fontSize = 18.sp))
    }
}

@Composable
private fun Label(text: String) {
    BasicText(text, style = TextStyle(color = Color(0xFFB0BEC5), fontSize = 18.sp))
}

@Composable
private fun TextFieldHighlightTestContent() {
    var page by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize().background(Color(0xFF121212))) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PageTab("1 Highlight", page == 0) { page = 0 }
                PageTab("2 IME SingleLine", page == 1) { page = 1 }
                PageTab("3 RichText", page == 2) { page = 2 }
            }
            when (page) {
                0 -> HighlightPage()
                1 -> ImeSingleLinePage()
                else -> RichTextPage()
            }
        }
    }
}

@Composable
private fun HighlightPage() {
    val theme = SyntaxHighlightDefaults.darkTheme
    val jexlState = rememberTextFieldState(JEXL_INITIAL)
    val demoState = rememberTextFieldState(DEMO_INITIAL)
    val cmpState = rememberTextFieldState(CMP_INITIAL)
    val cmpFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(jexlState.text) {
        val text = jexlState.text.toString()
        val spans = SyntaxHighlighter.highlight(text, JexlSyntaxLanguage)
        log.info("JEXL text={} spans={}", text.replace("\n", "\\n"), spans.joinToString(prefix = "[", postfix = "]") { "${it.token}@${it.range.start}-${it.range.end}" })
    }
    LaunchedEffect(demoState.text) {
        val text = demoState.text.toString()
        val spans = SyntaxHighlighter.highlight(text, AcceptanceSyntaxLanguage)
        log.info("DEMO text={} spans={}", text.replace("\n", "\\n"), spans.joinToString(prefix = "[", postfix = "]") { "${it.token}@${it.range.start}-${it.range.end}" })
    }
    LaunchedEffect(cmpState.text) {
        log.info("CMP text={}", cmpState.text.toString().replace("\n", "\\n"))
    }

    Label("A. IbukiGourd TextField + HS SyntaxHighlightOutputTransformation (JEXL, mono textStyle)")
    TextField(
        state = jexlState,
        lineLimits = TextFieldLineLimits.Default,
        textStyle = Style.EMPTY.withFont(MinecraftFonts.FusionPixelMono),
        outputTransformation = rememberSyntaxHighlightTransformation(JexlSyntaxLanguage, theme),
        modifier = Modifier.fillMaxWidth().height(140.dp).codeEditorShortcuts(jexlState),
    )

    Label("B. CMP BasicTextField(state) + OutputTransformation (replace + addStyle, multi-line)")
    val cmpTransformation = remember {
        OutputTransformation {
            val raw = this.toString()
            val errorStart = raw.indexOf("  ")
            if (errorStart >= 0) replace(errorStart, errorStart + 2, VISIBLE_SPACE.toString())
            val text = this.toString()
            Regex("\\bval\\b").findAll(text).forEach {
                addStyle(SpanStyle(color = Color(0xFFC792EA), fontWeight = FontWeight.Bold), it.range.first, it.range.last + 1)
            }
            Regex("\\d+").findAll(text).forEach {
                addStyle(SpanStyle(color = Color(0xFFF78C6C)), it.range.first, it.range.last + 1)
            }
            val badStart = text.indexOf("bad")
            if (badStart >= 0) addStyle(SpanStyle(color = Color(0xFFFF5370), textDecoration = TextDecoration.Underline), badStart, badStart + 3)
            val markerStart = text.indexOf(VISIBLE_SPACE)
            if (markerStart >= 0) addStyle(SpanStyle(color = Color(0xFFFF5370), textDecoration = TextDecoration.Underline), markerStart, markerStart + 1)
            val okStart = text.indexOf("ok")
            if (okStart >= 0) addStyle(SpanStyle(color = Color(0xFFA5D6FF), fontStyle = FontStyle.Italic), okStart, okStart + 2)
        }
    }
    Box(Modifier.fillMaxWidth().height(140.dp).background(Color(0xFF263238)).padding(4.dp)) {
        BasicTextField(
            state = cmpState,
            modifier = Modifier.fillMaxSize().focusRequester(cmpFocus),
            textStyle = Style.EMPTY.withColor(Color(0xFFECEFF1)).withFont(MinecraftFonts.FusionPixelMono),
            cursorBrush = SolidColor(Color.White),
            lineLimits = TextFieldLineLimits.Default,
            outputTransformation = cmpTransformation,
        )
    }

    Label("C. IbukiGourd TextField + HS SyntaxHighlightOutputTransformation (Error replace U+2423 + addStyle)")
    TextField(
        state = demoState,
        lineLimits = TextFieldLineLimits.Default,
        textStyle = Style.EMPTY.withFont(MinecraftFonts.FusionPixelMono),
        outputTransformation = rememberSyntaxHighlightTransformation(AcceptanceSyntaxLanguage, theme),
        modifier = Modifier.fillMaxWidth().height(140.dp).codeEditorShortcuts(demoState),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            jexlState.edit {
                val end = length
                replace(end, end, "\nvar added = 77")
            }
        }) { Text("JEXL append") }
        Button(onClick = {
            val current = jexlState.text.toString()
            val index = current.lastIndexOf("\nvar added")
            if (index >= 0) jexlState.edit { replace(index, length, "") }
        }) { Text("JEXL delete") }
        Button(onClick = {
            val current = jexlState.text.toString()
            val index = current.indexOf("var total")
            if (index >= 0) jexlState.edit { selection = TextRange(index, index + 3) }
        }) { Text("JEXL select") }
        Button(onClick = {
            cmpState.edit { replace(0, length, "val bad = 9  0\nval ok = 123 + 456") }
            scope.launch { delay(80); runCatching { cmpFocus.requestFocus() } }
        }) { Text("CMP edit") }
        Button(onClick = {
            cmpState.edit {
                replace(0, length, "val bad = 3  4\nval ok = 42\nval a = 1\nval b = 2\nval c = 3\nval d = 4\nval e = 5\nval f = 6\nval g = 7\nval h = 8")
            }
            scope.launch { delay(80); runCatching { cmpFocus.requestFocus() } }
        }) { Text("CMP add lines") }
        Button(onClick = {
            cmpState.edit {
                replace(0, length, CMP_INITIAL)
                selection = TextRange(0)
            }
            scope.launch { delay(80); runCatching { cmpFocus.requestFocus() } }
        }) { Text("CMP reset") }
    }
    Label("A sel=${jexlState.selection}; B sel=${cmpState.selection}; B len=${cmpState.text.length}; C len=${demoState.text.length}")
}

@Composable
private fun ImeSingleLinePage() {
    val singleState = rememberTextFieldState(SINGLE_INITIAL)
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    var trigger by remember { mutableIntStateOf(0) }
    val singleTransformation = remember {
        OutputTransformation {
            val text = this.toString()
            val keyword = text.indexOf("val")
            if (keyword >= 0) addStyle(SpanStyle(color = Color(0xFFC792EA), fontWeight = FontWeight.Bold), keyword, keyword + 3)
            val ident = text.indexOf("single")
            if (ident >= 0) addStyle(SpanStyle(color = Color(0xFF4DD0E1), fontStyle = FontStyle.Italic), ident, ident + 6)
            Regex("\\d+").findAll(text).forEach {
                addStyle(SpanStyle(color = Color(0xFFF78C6C)), it.range.first, it.range.last + 1)
            }
        }
    }

    LaunchedEffect(singleState.text, singleState.composition) {
        log.info(
            "SINGLE text={} composition={}",
            singleState.text.toString().replace("\n", "\\n"),
            singleState.composition?.toString() ?: "null",
        )
    }
    LaunchedEffect(trigger) {
        delay(120)
        runCatching { focusRequester.requestFocus() }
        delay(120)
        runCatching { applySimulatedComposition(singleState, SINGLE_COMPOSE_START, SINGLE_COMPOSE_END) }
            .onFailure { log.warn("SIMULATE composition failed", it) }
    }

    Label("D. Single-line BasicTextField (addStyle only, no replace): IME composing underline over span color")
    Box(Modifier.width(420.dp).height(48.dp).background(Color(0xFF263238)).padding(4.dp)) {
        BasicTextField(
            state = singleState,
            modifier = Modifier.fillMaxSize().focusRequester(focusRequester),
            textStyle = Style.EMPTY.withColor(Color(0xFFECEFF1)).withFont(MinecraftFonts.FusionPixelMono),
            cursorBrush = SolidColor(Color.White),
            lineLimits = TextFieldLineLimits.SingleLine,
            outputTransformation = singleTransformation,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { trigger++ }) { Text("Re-apply composing") }
        Button(onClick = {
            runCatching { clearSimulatedComposition(singleState) }
                .onFailure { log.warn("SIMULATE clear composition failed", it) }
        }) { Text("Clear composing") }
        Button(onClick = {
            singleState.edit {
                val end = length
                replace(end, end, " + 13")
            }
            scope.launch { delay(80); runCatching { focusRequester.requestFocus() } }
        }) { Text("Append + 13") }
        Button(onClick = {
            singleState.edit { if (length > 0) replace(length - 1, length, "") }
            scope.launch { delay(80); runCatching { focusRequester.requestFocus() } }
        }) { Text("Delete last") }
        Button(onClick = {
            singleState.edit {
                val end = length
                selection = TextRange((end - 12).coerceAtLeast(0), end)
            }
            scope.launch { delay(80); runCatching { focusRequester.requestFocus() } }
        }) { Text("Select tail") }
    }
    Label("selection=${singleState.selection} composition=${singleState.composition?.toString() ?: "null"} (expected 4..10 = single)")
    Label("single text: ${singleState.text}")
}

@Composable
private fun RichTextPage() {
    val rich = remember {
        buildAnnotatedString {
            append("Color ")
            withStyle(SpanStyle(color = Color(0xFFE06C75))) { append("red ") }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("bold ") }
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append("italic ") }
            withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append("underline ") }
            withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append("strike ") }
            withStyle(SpanStyle(fontSize = 26.sp)) { append("26sp ") }
            withStyle(SpanStyle(fontSize = 10.sp)) { append("10sp ") }
            withStyle(
                SpanStyle(
                    color = Color(0xFF98C379),
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough)),
                ),
            ) { append("combined") }
        }
    }
    val component = remember {
        Component.empty()
            .append(Component.literal("Component: ").withStyle(Style.EMPTY.withColor(0xE5C07B)))
            .append(Component.literal("bold ").withStyle(Style.EMPTY.withBold(true)))
            .append(Component.literal("italic ").withStyle(Style.EMPTY.withItalic(true).withColor(0x61AFEF)))
            .append(Component.literal(" underline").withStyle(Style.EMPTY.withUnderlined(true)))
            .append(Component.literal(" strike").withStyle(Style.EMPTY.withStrikethrough(true).withColor(0xC678DD)))
    }
    val ellipsisText = remember {
        buildAnnotatedString {
            append("Ellipsis: ")
            withStyle(SpanStyle(color = Color(0xFFE5C07B), fontWeight = FontWeight.Bold)) {
                append("this long colored line must truncate with an ellipsis marker at the right edge of a 360dp box")
            }
        }
    }

    Label("BasicText(AnnotatedString): color / bold / italic / underline / strikethrough / span fontSize")
    BasicText(rich, style = TextStyle(color = Color(0xFFECEFF1), fontSize = 16.sp))

    Label("BasicText(Component): color / bold / italic / underline / strikethrough")
    BasicText(component = component, defaultStyle = Style.EMPTY.withColor(Color(0xFFECEFF1)), fontSize = 20.sp)

    Label("textAlign Center (full width)")
    BasicText(
        "Centered line one\nCentered line two",
        modifier = Modifier.fillMaxWidth(),
        style = TextStyle(color = Color(0xFFECEFF1), fontSize = 16.sp, textAlign = TextAlign.Center),
    )
    Label("textAlign End (full width)")
    BasicText(
        "End aligned line",
        modifier = Modifier.fillMaxWidth(),
        style = TextStyle(color = Color(0xFFECEFF1), fontSize = 16.sp, textAlign = TextAlign.End),
    )

    Label("overflow = Ellipsis, maxLines = 1, width 360dp")
    BasicText(
        ellipsisText,
        modifier = Modifier.width(360.dp),
        style = TextStyle(color = Color(0xFFECEFF1), fontSize = 16.sp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )

    Label("IbukiGourd TextField hint (placeholder) with empty state")
    val hintState = rememberTextFieldState("")
    TextField(
        state = hintState,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        lineLimits = TextFieldLineLimits.SingleLine,
        hint = Component.literal("Placeholder hint"),
    )
}

private val editAsUserMethod: Method by lazy {
    TextFieldState::class.java.methods.first { it.name.startsWith("editAsUser$") && it.parameterCount == 4 }
}

private val undoBehaviorConstant: Any by lazy {
    Class.forName(
        "androidx.compose.foundation.text.input.internal.undo.TextFieldEditUndoBehavior",
        false,
        TextFieldState::class.java.classLoader,
    ).enumConstants.first()
}

private val setCompositionMethod: Method by lazy {
    TextFieldBuffer::class.java.methods.first { it.name.startsWith("setComposition$") && it.parameterCount == 3 }
}

private val commitCompositionMethod: Method by lazy {
    TextFieldBuffer::class.java.methods.first { it.name.startsWith("commitComposition$") && it.parameterCount == 0 }
}

private fun applySimulatedComposition(state: TextFieldState, start: Int, end: Int) {
    val block: (TextFieldBuffer) -> Unit = { buffer ->
        val startOffset = start.coerceIn(0, buffer.length)
        val endOffset = end.coerceIn(startOffset, buffer.length)
        setCompositionMethod.invoke(buffer, startOffset, endOffset, null)
        buffer.selection = TextRange(startOffset, startOffset)
    }
    editAsUserMethod.invoke(state, null, false, undoBehaviorConstant, block)
    log.info("SIMULATE composition requested=[{}, {}) state.composition={} selection={}", start, end, state.composition?.toString() ?: "null", state.selection)
}

private fun clearSimulatedComposition(state: TextFieldState) {
    val block: (TextFieldBuffer) -> Unit = { buffer -> commitCompositionMethod.invoke(buffer) }
    editAsUserMethod.invoke(state, null, false, undoBehaviorConstant, block)
    log.info("SIMULATE composition cleared state.composition={}", state.composition?.toString() ?: "null")
}
