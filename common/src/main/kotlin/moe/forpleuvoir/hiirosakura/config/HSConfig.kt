package moe.forpleuvoir.hiirosakura.config

import moe.forpleuvoir.hiirosakura.HiiroSakura
import moe.forpleuvoir.hiirosakura.functional.chataddons.ChatConfig
import moe.forpleuvoir.hiirosakura.functional.gameplay.GamePlay
import moe.forpleuvoir.hiirosakura.functional.renderaddons.RenderInfoAddon
import moe.forpleuvoir.hiirosakura.functional.utility.UtilityTools
import moe.forpleuvoir.hiirosakura.platform.PLATFORM
import moe.forpleuvoir.hiirosakura.ui.OpenHiiroSakuraScreen
import moe.forpleuvoir.ibukigourd.config.ClientModConfigManager
import moe.forpleuvoir.ibukigourd.config.profile.ConfigProfileScope
import moe.forpleuvoir.ibukigourd.config.item.configKeybind
import moe.forpleuvoir.ibukigourd.input.Keybind
import moe.forpleuvoir.ibukigourd.input.Keyboard
import moe.forpleuvoir.ibukigourd.util.mc
import moe.forpleuvoir.nebula.config.item.configBoolean
import moe.forpleuvoir.nebula.config.item.configEnum
import moe.forpleuvoir.nebula.config.persistence.yaml
import net.minecraft.client.tutorial.TutorialSteps
import java.io.File

val hsConfigProfileScope: ConfigProfileScope = ConfigProfileScope(
    id = HiiroSakura.MOD_ID,
    rootDir = File(PLATFORM.getConfigDir(), HiiroSakura.MOD_ID).toPath(),
)

object HSConfig : ClientModConfigManager(HiiroSakura.MOD_ID, "config", persistence = { yaml() }, profileScope = hsConfigProfileScope) {

    private val _openScreen by configKeybind("open_screen", Keybind(Keyboard.H, Keyboard.S) {
        OpenHiiroSakuraScreen()
    })

    val tutorialStep: TutorialSteps by configEnum("tutorial_step", TutorialSteps.NONE).apply {
        observe {
            mc.tutorial.setStep(it.getValue())
        }
    }


    val pickPlayerHeadOnCreative by configBoolean("pick_player_head_on_creative", false)

    init {
        addConfig(RenderInfoAddon)
        addConfig(GamePlay)
        addConfig(ChatConfig)
        addConfig(UtilityTools)
    }

}
