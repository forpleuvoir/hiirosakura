package moe.forpleuvoir.hiirosakura.functional.customradialmenu

import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.runBlocking
import moe.forpleuvoir.hiirosakura.HSLang
import moe.forpleuvoir.hiirosakura.common.HSProfileDataStart
import moe.forpleuvoir.hiirosakura.common.HSProfileDataSupport
import moe.forpleuvoir.hiirosakura.config.hsConfigProfileScope
import moe.forpleuvoir.hiirosakura.lang.CustomRadialMenuLang
import moe.forpleuvoir.hiirosakura.util.logger
import moe.forpleuvoir.ibukigourd.config.profile.ConfigProfileScope
import moe.forpleuvoir.ibukigourd.config.profile.ProfileCreateChoice
import moe.forpleuvoir.ibukigourd.config.profile.ProfileCreateOptionGroup
import moe.forpleuvoir.ibukigourd.config.profile.ProfileParticipant
import moe.forpleuvoir.ibukigourd.config.profile.ProfileSelection
import moe.forpleuvoir.ibukigourd.event.events.client.ClientLifecycleEvent
import moe.forpleuvoir.ibukigourd.text.InlineStyleText
import moe.forpleuvoir.nebula.common.api.Initializable
import moe.forpleuvoir.nebula.common.util.ioLaunch
import moe.forpleuvoir.nebula.serialization.json.JsonDialect
import net.minecraft.network.chat.Component
import java.nio.file.Path

object CustomRadialMenuManager : Initializable {

    private val logger = logger()

    internal var editing = false

    val customRadialMenus = mutableStateMapOf<String, CustomRadialMenu>()

    override fun init() {
        ClientLifecycleEvent.Starting.register {
            runBlocking {
                RadialMenuProfileParticipant.ensureLoaded(hsConfigProfileScope, hsConfigProfileScope.selection.value)
            }
        }
        ClientLifecycleEvent.Stopping.register { save() }
        ClientLifecycleEvent.OpenGameMenu.register { ioLaunch { asyncSave() } }
    }

    // --- 名称校验 ---

    private fun normalizeName(name: String): String = name.trim()

    private fun isValidFileName(name: String): Boolean {
        if (name.isEmpty()) return false
        val invalidChars = setOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')
        return name.none { it in invalidChars } && name != "." && name != ".."
    }

    fun validateMenuName(name: String): Component? {
        val normalized = normalizeName(name)
        if (normalized.isEmpty()) return CustomRadialMenuLang.nameEmpty
        if (!isValidFileName(normalized)) return CustomRadialMenuLang.nameInvalid
        if (normalized in customRadialMenus) return CustomRadialMenuLang.exists(normalized)
        return null
    }

    // --- 增删改 API ---

    fun add(name: String, menu: CustomRadialMenu): Result<Unit> = runCatching {
        val normalized = normalizeName(name)
        require(normalized.isNotEmpty()) { "Name cannot be empty" }
        require(isValidFileName(normalized)) { "Name contains invalid characters" }
        require(normalized !in customRadialMenus) { "Menu [$normalized] already exists" }
        customRadialMenus[normalized] = menu
        menu.shortcuts.name = InlineStyleText(normalized)
    }

    fun rename(oldName: String, newName: String): Result<Unit> = runCatching {
        val normalizedNew = normalizeName(newName)
        val normalizedOld = normalizeName(oldName)
        if (normalizedOld == normalizedNew) return@runCatching
        require(normalizedNew.isNotEmpty()) { "Name cannot be empty" }
        require(isValidFileName(normalizedNew)) { "Name contains invalid characters" }
        require(normalizedNew !in customRadialMenus) { "Menu [$normalizedNew] already exists" }

        val menu = customRadialMenus.remove(normalizedOld)
            ?: throw NoSuchElementException("Menu [$normalizedOld] not found")
        customRadialMenus[normalizedNew] = menu
        menu.shortcuts.name = InlineStyleText(normalizedNew)
        val oldFile = currentRadialDir().resolve("$normalizedOld.json").toFile()
        if (oldFile.exists() && !oldFile.delete()) {
            logger.warn("Failed to delete old file: ${oldFile.absolutePath}")
        }
    }

    fun remove(name: String): Result<CustomRadialMenu> = runCatching {
        val normalized = normalizeName(name)
        val menu = customRadialMenus.remove(normalized)
            ?: throw NoSuchElementException("Menu [$normalized] not found")
        menu.unload()
        val file = currentRadialDir().resolve("$normalized.json").toFile()
        if (file.exists() && !file.delete()) {
            logger.warn("Failed to delete file: ${file.absolutePath}")
        }
        menu
    }

    fun updateSetting(name: String, setting: RadialMenuSetting): Result<Unit> = runCatching {
        val normalized = normalizeName(name)
        val menu = customRadialMenus[normalized]
            ?: throw NoSuchElementException("Menu [$normalized] not found")
        menu.setting = setting
    }

    // --- 加载/保存 ---

    private fun currentRadialDir(): Path =
        HSProfileDataSupport.radialDir(hsConfigProfileScope, hsConfigProfileScope.selection.value)

    fun load() {
        runBlocking {
            logger.info("Loading Custom Radial Menu...")
            asyncLoad()
        }
    }

    fun save() {
        runBlocking {
            asyncSave()
        }
    }

    suspend fun asyncLoad() {
        RadialMenuProfileParticipant.activate(hsConfigProfileScope, hsConfigProfileScope.selection.value)
            .onFailure { logger.warn(it) }
    }

    suspend fun asyncSave() {
        if (editing) return
        RadialMenuProfileParticipant.saveCurrent(hsConfigProfileScope)
            .onFailure { logger.warn("Failed to save custom radial menu data", it) }
    }

    internal fun clearMenus() {
        customRadialMenus.values.forEach { it.unload() }
        customRadialMenus.clear()
    }

    internal fun snapshotJson(): Map<String, String> =
        customRadialMenus.mapValues { (_, menu) ->
            JsonDialect.encode(CustomRadialMenu.serialization(menu))
        }

    internal fun loadFromJson(entries: List<Pair<String, String>>): Result<Unit> = runCatching {
        val loaded = entries.map { (name, json) ->
            if (!isValidFileName(name)) error("Invalid radial menu name: $name")
            val menu = CustomRadialMenu.deserialization(JsonDialect.decode(json).getOrThrow()).getOrThrow()
            name to menu
        }
        clearMenus()
        loaded.forEach { (name, menu) ->
            menu.shortcuts.name = InlineStyleText(name)
            menu.load()
            add(name, menu).getOrThrow()
        }
    }

}

object RadialMenuProfileParticipant : ProfileParticipant {

    override val id: String = "custom_radial_menu"

    internal var loadedSelection: ProfileSelection? = null

    override fun createOptions(): ProfileCreateOptionGroup = HSProfileDataSupport.optionGroup("radial_menus")

    override suspend fun saveCurrent(scope: ConfigProfileScope): Result<Unit> =
        saveTo(scope, scope.selection.value)

    override suspend fun activate(scope: ConfigProfileScope, target: ProfileSelection): Result<Unit> {
        val loaded = HSProfileDataSupport.readRadialFiles(HSProfileDataSupport.radialDir(scope, target))
        if (loaded.isFailure) {
            HSProfileDataSupport.reportLoadFailure(HSLang.Profile.loadRadialMenusFailed, loaded.exceptionOrNull())
            CustomRadialMenuManager.clearMenus()
            loadedSelection = target
            return Result.success(Unit)
        }
        val entries = loaded.getOrNull()
        if (entries == null) {
            CustomRadialMenuManager.clearMenus()
            loadedSelection = target
            return Result.success(Unit)
        }
        CustomRadialMenuManager.loadFromJson(entries).onFailure {
            HSProfileDataSupport.reportLoadFailure(HSLang.Profile.loadRadialMenusFailed, it)
            CustomRadialMenuManager.clearMenus()
        }
        loadedSelection = target
        return Result.success(Unit)
    }

    override suspend fun create(scope: ConfigProfileScope, profile: String, choice: ProfileCreateChoice?): Result<Unit> {
        val start = HSProfileDataSupport.resolveStart(choice).getOrElse { return Result.failure(it) }
        val targetDir = HSProfileDataSupport.radialDir(scope, ProfileSelection.Custom(profile))
        return when (start) {
            HSProfileDataStart.Empty -> Result.success(Unit)
            is HSProfileDataStart.Copy -> {
                if (start.source == scope.selection.value) {
                    val files = runCatching { CustomRadialMenuManager.snapshotJson() }.getOrElse { return Result.failure(it) }
                    HSProfileDataSupport.writeRadialFiles(targetDir, files)
                } else {
                    val sourceDir = HSProfileDataSupport.radialDir(scope, start.source)
                    HSProfileDataSupport.copyDirectory(sourceDir, targetDir)
                }
            }
        }
    }

    override suspend fun delete(scope: ConfigProfileScope, profile: String): Result<Unit> =
        HSProfileDataSupport.deleteDirectory(HSProfileDataSupport.radialDir(scope, ProfileSelection.Custom(profile)))

    internal suspend fun ensureLoaded(scope: ConfigProfileScope, target: ProfileSelection) {
        if (loadedSelection != target) activate(scope, target)
    }

    private suspend fun saveTo(scope: ConfigProfileScope, target: ProfileSelection): Result<Unit> {
        val files = runCatching { CustomRadialMenuManager.snapshotJson() }.getOrElse { return Result.failure(it) }
        return HSProfileDataSupport.writeRadialFiles(HSProfileDataSupport.radialDir(scope, target), files)
    }

}