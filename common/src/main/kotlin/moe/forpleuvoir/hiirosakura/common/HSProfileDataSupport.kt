package moe.forpleuvoir.hiirosakura.common

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.forpleuvoir.hiirosakura.HiiroSakura
import moe.forpleuvoir.hiirosakura.platform.PLATFORM
import moe.forpleuvoir.hiirosakura.util.logger
import moe.forpleuvoir.ibukigourd.config.profile.ConfigProfileScope
import moe.forpleuvoir.ibukigourd.config.profile.ProfileCreateChoice
import moe.forpleuvoir.ibukigourd.config.profile.ProfileCreateOption
import moe.forpleuvoir.ibukigourd.config.profile.ProfileCreateOptionGroup
import moe.forpleuvoir.ibukigourd.config.profile.ProfileSelection
import moe.forpleuvoir.ibukigourd.config.profile.ProfileText
import moe.forpleuvoir.ibukigourd.text.MutableText
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Text
import moe.forpleuvoir.ibukigourd.ui.sokitsu.toast.ToastHandler
import moe.forpleuvoir.nebula.serialization.base.SerializeElement
import moe.forpleuvoir.nebula.serialization.json.JsonDialect
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

internal sealed interface HSProfileDataStart {
    data class Copy(val source: ProfileSelection) : HSProfileDataStart
    data object Empty : HSProfileDataStart
}

internal object HSProfileDataSupport {

    const val OPTION_COPY = "copy"
    const val OPTION_EMPTY = "empty"

    private const val LANG_PREFIX = "hiirosakura.profile."
    private const val DATA_DIR = "data"
    private const val RADIAL_MENU_DIR = "custom_radial_menu"

    private val log = logger()
    private val dataRoot: Path = File(PLATFORM.getConfigDir(), "${HiiroSakura.MOD_ID}/$DATA_DIR").toPath()
    private val radialRoot: Path = File(PLATFORM.getConfigDir(), "${HiiroSakura.MOD_ID}/$RADIAL_MENU_DIR").toPath()

    fun optionGroup(titleKey: String): ProfileCreateOptionGroup = ProfileCreateOptionGroup(
        title = ProfileText.Translatable("$LANG_PREFIX$titleKey"),
        options = listOf(
            ProfileCreateOption(OPTION_COPY, ProfileText.Translatable("${LANG_PREFIX}copy"), needsSource = true),
            ProfileCreateOption(OPTION_EMPTY, ProfileText.Translatable("${LANG_PREFIX}empty")),
        ),
    )

    fun resolveStart(choice: ProfileCreateChoice?): Result<HSProfileDataStart> {
        if (choice == null) return Result.success(HSProfileDataStart.Copy(ProfileSelection.Global))
        return when (choice.optionId) {
            OPTION_COPY -> Result.success(HSProfileDataStart.Copy(choice.source ?: ProfileSelection.Global))
            OPTION_EMPTY -> Result.success(HSProfileDataStart.Empty)
            else -> Result.failure(IllegalArgumentException("Unknown profile data option: ${choice.optionId}"))
        }
    }

    fun dataFile(scope: ConfigProfileScope, target: ProfileSelection, fileName: String): Path =
        when (target) {
            ProfileSelection.Global -> dataRoot.resolve(fileName)
            is ProfileSelection.Custom -> scope.profileDir(target.name).resolve(DATA_DIR).resolve(fileName)
        }

    fun radialDir(scope: ConfigProfileScope, target: ProfileSelection): Path =
        when (target) {
            ProfileSelection.Global -> radialRoot
            is ProfileSelection.Custom -> scope.profileDir(target.name).resolve(RADIAL_MENU_DIR)
        }

    suspend fun readJsonIfExists(file: Path): Result<SerializeElement?> = withContext(Dispatchers.IO) {
        runCatching {
            if (!Files.isRegularFile(file)) null
            else JsonDialect.decode(Files.readString(file)).getOrThrow()
        }
    }

    suspend fun writeText(file: Path, text: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            file.parent?.let { Files.createDirectories(it) }
            Files.writeString(file, text)
            Unit
        }
    }

    suspend fun copyFile(source: Path, target: Path): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (Files.isRegularFile(source)) {
                target.parent?.let { Files.createDirectories(it) }
                Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING)
            } else {
                Files.deleteIfExists(target)
            }
            Unit
        }
    }

    suspend fun copyDirectory(source: Path, target: Path): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (Files.isDirectory(source)) {
                deleteRecursively(target)
                copyPath(source, target)
            } else {
                deleteRecursively(target)
            }
            Unit
        }
    }

    suspend fun deleteFile(file: Path): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            Files.deleteIfExists(file)
            Unit
        }
    }

    suspend fun deleteDirectory(dir: Path): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            deleteRecursively(dir)
            Unit
        }
    }

    suspend fun readRadialFiles(dir: Path): Result<List<Pair<String, String>>?> = withContext(Dispatchers.IO) {
        runCatching {
            if (!Files.exists(dir)) return@runCatching null
            if (!Files.isDirectory(dir)) error("Not a directory: $dir")
            val files = Files.newDirectoryStream(dir, "*.json").use { entries ->
                entries.map { it }.sortedBy { it.fileName.toString() }
            }
            files.map { file -> file.fileName.toString().removeSuffix(".json") to Files.readString(file) }
        }
    }

    suspend fun writeRadialFiles(dir: Path, files: Map<String, String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (Files.exists(dir) && !Files.isDirectory(dir)) error("Not a directory: $dir")
            Files.createDirectories(dir)
            Files.newDirectoryStream(dir, "*.json").use { entries ->
                entries.forEach { Files.deleteIfExists(it) }
            }
            files.forEach { (name, json) -> Files.writeString(dir.resolve("$name.json"), json) }
            Unit
        }
    }

    fun reportLoadFailure(toast: MutableText, error: Throwable? = null) {
        if (error != null) log.warn("Profile data load failed", error) else log.warn("Profile data load failed")
        ToastHandler.showContent { Text(component = toast) }
    }

    private fun deleteRecursively(path: Path) {
        if (!Files.exists(path)) return
        if (!path.toFile().deleteRecursively() && Files.exists(path)) error("Failed to delete path: $path")
    }

    private fun copyPath(source: Path, target: Path) {
        if (Files.isDirectory(source)) {
            Files.createDirectories(target)
            Files.newDirectoryStream(source).use { entries ->
                entries.forEach { child -> copyPath(child, target.resolve(child.fileName.toString())) }
            }
        } else {
            target.parent?.let { Files.createDirectories(it) }
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }
}