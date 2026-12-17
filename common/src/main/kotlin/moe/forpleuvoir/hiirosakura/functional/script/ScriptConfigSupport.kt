package moe.forpleuvoir.hiirosakura.functional.script

import kotlinx.coroutines.runBlocking
import moe.forpleuvoir.hiirosakura.common.HSProfileDataSupport
import moe.forpleuvoir.hiirosakura.config.HSConfig
import moe.forpleuvoir.hiirosakura.config.hsConfigProfileScope
import moe.forpleuvoir.hiirosakura.functional.task.TaskManager
import moe.forpleuvoir.ibukigourd.config.profile.ProfileSelection
import moe.forpleuvoir.nebula.config.Config
import moe.forpleuvoir.nebula.config.flat
import moe.forpleuvoir.nebula.config.path
import moe.forpleuvoir.nebula.config.util.getPath
import moe.forpleuvoir.nebula.config.util.putPath
import moe.forpleuvoir.nebula.serialization.base.SerializeArray
import moe.forpleuvoir.nebula.serialization.base.SerializeElement
import moe.forpleuvoir.nebula.serialization.base.SerializeObject
import moe.forpleuvoir.nebula.serialization.json.JsonDialect
import java.nio.file.Files

/** 脚本按档案读取配置时返回的只读视图。 */
class ScriptConfigView internal constructor(
    val path: String,
    val profile: String,
    private val value: Any?,
    private val defaultValue: Any?,
) {

    fun getValue(): Any? = value

    @Suppress("unused")
    fun getDefaultValue(): Any? = defaultValue

    override fun toString(): String = value?.toString() ?: "null"
}

/** 配置项所在的数据位置：主配置树或任务数据快照中的任务设置段。 */
internal sealed interface ScriptConfigLocation {

    val config: Config<*>

    data class MainConfig(override val config: Config<*>) : ScriptConfigLocation

    data class TaskConfig(override val config: Config<*>, val relativePath: String) : ScriptConfigLocation
}

/** 脚本配置读写的档案解析与持久化。 */
internal object ScriptConfigSupport {

    private const val GLOBAL = "global"
    private const val PROFILE_PREFIX = "profile:"
    private const val ILLEGAL_NAME_CHARS = "\\/:*?\"<>|"

    fun findLocation(key: String): ScriptConfigLocation? {
        HSConfig.flat.firstOrNull { it is Config<*> && it.path == key }?.let {
            return ScriptConfigLocation.MainConfig(it as Config<*>)
        }
        val prefix = "${TaskManager.Config.name}."
        if (key.startsWith(prefix)) {
            TaskManager.Config.flat.firstOrNull { it is Config<*> && it.path == key }?.let {
                return ScriptConfigLocation.TaskConfig(it as Config<*>, key.removePrefix(prefix))
            }
        }
        return null
    }

    fun currentProfile(): String = labelOf(hsConfigProfileScope.selection.value)

    fun profileNames(): List<String> = hsConfigProfileScope.profileNames.value

    fun readConfig(key: String, profile: String?): Result<ScriptConfigView?> = runCatching {
        val location = findLocation(key) ?: return@runCatching null
        val target = resolveTarget(profile).getOrThrow()
        val value = readValue(location, target)
        ScriptConfigView(
            path = key,
            profile = labelOf(target),
            value = value,
            defaultValue = defaultValueOf(location.config),
        )
    }

    fun setConfig(location: ScriptConfigLocation, value: Any, profile: String?): Result<Unit> = runCatching {
        val target = resolveTarget(profile).getOrThrow()
        val coerced = coerceValue(location.config, value)
        if (target == hsConfigProfileScope.selection.value) {
            applyLive(location.config, coerced)
        } else {
            val element = encodeValue(location.config, coerced)
            when (location) {
                is ScriptConfigLocation.MainConfig -> writeInactiveMain(location.config, element, target)
                is ScriptConfigLocation.TaskConfig -> writeInactiveTask(location.relativePath, element, target)
            }
        }
    }

    private fun resolveTarget(profile: String?): Result<ProfileSelection> {
        val raw = profile?.trim()
        if (raw.isNullOrEmpty()) return Result.success(hsConfigProfileScope.selection.value)
        if (raw == GLOBAL) return Result.success(ProfileSelection.Global)
        val name = if (raw.startsWith(PROFILE_PREFIX)) raw.removePrefix(PROFILE_PREFIX) else raw
        if (name.isEmpty()) return Result.failure(IllegalArgumentException("Profile name cannot be empty"))
        if (name.any { it in ILLEGAL_NAME_CHARS || it.code < 0x20 } || name.endsWith('.')) {
            return Result.failure(IllegalArgumentException("Invalid profile name: $name"))
        }
        val dir = hsConfigProfileScope.profileDir(name)
        if (!Files.isDirectory(dir)) {
            return Result.failure(IllegalArgumentException("Profile does not exist: $name"))
        }
        return Result.success(ProfileSelection.Custom(name))
    }

    private fun labelOf(target: ProfileSelection): String = when (target) {
        ProfileSelection.Global -> GLOBAL
        is ProfileSelection.Custom -> PROFILE_PREFIX + target.name
    }

    private fun readValue(location: ScriptConfigLocation, target: ProfileSelection): Any? {
        if (target == hsConfigProfileScope.selection.value) return location.config.getValue()
        val element = when (location) {
            is ScriptConfigLocation.MainConfig -> readMainElement(location.config, target)
            is ScriptConfigLocation.TaskConfig -> readTaskElement(location.relativePath, target)
        }
        return if (element != null) decodeValue(location.config, element) else defaultValueOf(location.config)
    }

    private fun readMainElement(config: Config<*>, target: ProfileSelection): SerializeElement? {
        val path = config.path
        return when (target) {
            ProfileSelection.Global -> HSConfig.globalSource.document?.getPath(path)
            is ProfileSelection.Custom -> {
                val source = HSConfig.profileSource(hsConfigProfileScope.profileDir(target.name))
                runBlocking { source.load() }.getOrThrow()
                source.document?.getPath(path) ?: HSConfig.globalSource.document?.getPath(path)
            }
        }
    }

    private fun readTaskElement(relativePath: String, target: ProfileSelection): SerializeElement? {
        val file = taskDataFile(target)
        if (!Files.isRegularFile(file)) return null
        val root = JsonDialect.decode(Files.readString(file)).getOrThrow() as? SerializeObject
            ?: error("Invalid task data format: $file")
        if (root["tasks"] !is SerializeArray) error("Task data is missing the task list: $file")
        val config = root["config"] as? SerializeObject ?: error("Task data is missing the config section: $file")
        return config.getPath(relativePath)
    }

    private fun writeInactiveMain(config: Config<*>, element: SerializeElement, target: ProfileSelection) {
        when (target) {
            ProfileSelection.Global -> {
                val source = HSConfig.globalSource
                val doc = source.document ?: error("Global config is not loaded")
                doc.putPath(config.path, element)
                source.markDirty()
                HSConfig.resolve()
                val failures = runBlocking { HSConfig.saveDirty() }
                failures.values.firstOrNull()?.let { throw it }
            }
            is ProfileSelection.Custom -> {
                val source = HSConfig.profileSource(hsConfigProfileScope.profileDir(target.name))
                runBlocking { source.load() }.getOrThrow()
                val doc = source.document ?: error("Profile config failed to load: ${target.name}")
                doc.putPath(config.path, element)
                source.markDirty()
                runBlocking { source.save() }.getOrThrow()
            }
        }
    }

    private fun writeInactiveTask(relativePath: String, element: SerializeElement, target: ProfileSelection) {
        val file = taskDataFile(target)
        val root = if (Files.isRegularFile(file)) {
            JsonDialect.decode(Files.readString(file)).getOrThrow() as? SerializeObject
                ?: error("Invalid task data format: $file")
        } else {
            SerializeObject().apply {
                this["config"] = SerializeObject()
                this["tasks"] = SerializeArray()
            }
        }
        if (root["tasks"] !is SerializeArray) error("Task data is missing the task list: $file")
        val config = root["config"] as? SerializeObject ?: error("Task data is missing the config section: $file")
        config.putPath(relativePath, element)
        val encoded = JsonDialect.encode(root)
        file.parent?.let { Files.createDirectories(it) }
        Files.writeString(file, encoded)
    }

    private fun taskDataFile(target: ProfileSelection) =
        HSProfileDataSupport.dataFile(hsConfigProfileScope, target, "${TaskManager.key}.json")

    @Suppress("UNCHECKED_CAST")
    private fun applyLive(config: Config<*>, value: Any) {
        (config as Config<Any>).setValue(value)
    }

    private fun coerceValue(config: Config<*>, value: Any): Any {
        val expected = config.valueType ?: return value
        if (expected.isInstance(value)) return value
        val converted: Any? = when (expected) {
            Int::class -> (value as? Number)?.toExactLongOrNull()?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()
            Long::class -> (value as? Number)?.toExactLongOrNull()
            Short::class -> (value as? Number)?.toExactLongOrNull()?.takeIf { it in Short.MIN_VALUE..Short.MAX_VALUE }?.toShort()
            Byte::class -> (value as? Number)?.toExactLongOrNull()?.takeIf { it in Byte.MIN_VALUE..Byte.MAX_VALUE }?.toByte()
            Float::class -> (value as? Number)?.toFloat()
            Double::class -> (value as? Number)?.toDouble()
            Boolean::class -> (value as? String)?.takeIf { it.equals("true", ignoreCase = true) || it.equals("false", ignoreCase = true) }?.toBoolean()
            Char::class -> when (value) {
                is Char -> value
                is String -> value.singleOrNull()
                else -> null
            }
            String::class -> when (value) {
                is Char -> value.toString()
                is Boolean, is Number -> value.toString()
                else -> null
            }
            else -> null
        }
        return converted ?: throw IllegalArgumentException(
            "Config value type mismatch: expected ${expected.simpleName}, got ${value::class.simpleName}"
        )
    }

    private fun Number.toExactLongOrNull(): Long? = when (this) {
        is Byte, is Short, is Int, is Long -> toLong()
        else -> toDouble().takeIf { it.isFinite() && it % 1.0 == 0.0 && it >= Long.MIN_VALUE && it <= Long.MAX_VALUE }?.toLong()
    }

    @Suppress("UNCHECKED_CAST")
    private fun encodeValue(config: Config<*>, value: Any): SerializeElement {
        val typed = config as Config<Any>
        return typed.serializationOf(typed.normalizer(value))
    }

    @Suppress("UNCHECKED_CAST")
    private fun decodeValue(config: Config<*>, element: SerializeElement): Any {
        val typed = config as Config<Any>
        return typed.normalizer(typed.deserializeValue(element))
    }

    private fun defaultValueOf(config: Config<*>): Any? = config.defaultValue
}
