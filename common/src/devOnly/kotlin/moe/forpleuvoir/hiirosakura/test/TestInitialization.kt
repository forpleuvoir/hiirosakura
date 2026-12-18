package moe.forpleuvoir.hiirosakura.test

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Button
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Surface
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import moe.forpleuvoir.hiirosakura.ui.widget.textcomponenteditor.RichTextEditor
import moe.forpleuvoir.hiirosakura.ui.widget.textcomponenteditor.RichTextEditorState
import moe.forpleuvoir.ibukigourd.input.InputHandler
import moe.forpleuvoir.ibukigourd.input.KeyEnvironment
import moe.forpleuvoir.ibukigourd.input.KeybindSetting
import moe.forpleuvoir.ibukigourd.input.Keyboard
import moe.forpleuvoir.ibukigourd.platform.services.ModInitialization
import moe.forpleuvoir.ibukigourd.text.Literal
import moe.forpleuvoir.ibukigourd.ui.sokitsu.FlexibleDialog
import moe.forpleuvoir.ibukigourd.ui.sokitsu.SimpleAlertDialog
import moe.forpleuvoir.ibukigourd.util.logger
import moe.forpleuvoir.ibukigourd.util.mc
import moe.forpleuvoir.ibukigourd.ui.sokitsu.theme.SokitsuTheme
import moe.forpleuvoir.hiirosakura.ui.compat.openComposeScreen
import java.nio.file.Files
import java.nio.file.Path

class TestInitialization : ModInitialization {
    internal val log = logger("HS TEST")

    override fun init() {
        TestCommand.init()
        startAcceptanceAutorunIfRequested()
        InputHandler.apply {
            register(Keyboard.KP_1) {
                testItemEditor()
            }
            register(
                Keyboard.KP_2, defaultSetting = KeybindSetting(
                    env = KeyEnvironment.Any
                )
            ) {
                openBlockMacherEditor()
            }
            register(
                Keyboard.KP_3, defaultSetting = KeybindSetting(
                    env = KeyEnvironment.Any
                )
            ) {
                openItemMacherEditor()
            }
            register(
                Keyboard.LEFT_CONTROL, Keyboard.KP_3, defaultSetting = KeybindSetting(
                    env = KeyEnvironment.Any
                )
            ) {
                openComposeScreen {
                    SokitsuTheme {
                        var showDialog by remember { mutableStateOf(true) }

                        var text by remember { mutableStateOf(Literal("待到秋来九月八，我花开后百花杀。\n冲天香阵透长安，满城尽带黄金甲。")) }
                        Button(onClick = {
                            showDialog = true
                        }) {
                            Text("点我")
                        }


                        if (showDialog) {
                            val state = remember { RichTextEditorState.fromMcText(text) }
                            FlexibleDialog(
                                { showDialog = false },
                                modifier = Modifier.padding(24.dp).height(520.dp).width(720.dp),
                                onConfirmRequest = {
                                    text = state.mcText
                                    true
                                },
                                title = {
                                    Text("文本编辑器")
                                },
                                content = {
                                    RichTextEditor(
                                        state = state
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    /** 运行目录存在 acceptance-autorun.flag 时，在玩家进入世界后自动打开语法高亮验收屏并移除标记文件。 */
    private fun startAcceptanceAutorunIfRequested() {
        val flag = Path.of("acceptance-autorun.flag")
        if (!Files.exists(flag)) return
        Thread({
            while (!Thread.currentThread().isInterrupted) {
                if (mc.player != null && mc.gui.screen() == null) {
                    runCatching { Files.deleteIfExists(flag) }
                        .onFailure { log.warn("Failed to remove acceptance autorun flag", it) }
                    mc.execute { openTextFieldHighlightTest() }
                    return@Thread
                }
                Thread.sleep(250)
            }
        }, "HSTestAcceptanceAutorun").apply { isDaemon = true }.start()
    }
}
