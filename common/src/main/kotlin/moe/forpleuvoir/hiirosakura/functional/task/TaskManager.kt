package moe.forpleuvoir.hiirosakura.functional.task

import androidx.compose.runtime.mutableStateListOf
import moe.forpleuvoir.hiirosakura.HSLang
import moe.forpleuvoir.hiirosakura.common.HiiroSakuraData
import moe.forpleuvoir.hiirosakura.common.HSProfileDataStart
import moe.forpleuvoir.hiirosakura.common.HSProfileDataSupport
import moe.forpleuvoir.hiirosakura.ui.configwrapper.CodeConfigWrapper
import moe.forpleuvoir.ibukigourd.config.profile.ConfigProfileScope
import moe.forpleuvoir.ibukigourd.config.profile.ProfileCreateChoice
import moe.forpleuvoir.ibukigourd.config.profile.ProfileCreateOptionGroup
import moe.forpleuvoir.ibukigourd.config.profile.ProfileParticipant
import moe.forpleuvoir.ibukigourd.config.profile.ProfileSelection
import moe.forpleuvoir.ibukigourd.input.InputHandler
import moe.forpleuvoir.ibukigourd.ui.configwrapper.uiWrapper
import moe.forpleuvoir.ibukigourd.ui.util.Keyed
import moe.forpleuvoir.ibukigourd.ui.util.copyValue
import moe.forpleuvoir.ibukigourd.util.moveElement
import moe.forpleuvoir.nebula.common.util.checkType
import moe.forpleuvoir.nebula.common.util.requireKey
import moe.forpleuvoir.nebula.common.util.requireType
import moe.forpleuvoir.nebula.config.ConfigGroup
import moe.forpleuvoir.nebula.config.item.configString
import moe.forpleuvoir.nebula.serialization.base.SerializeArray
import moe.forpleuvoir.nebula.serialization.base.SerializeElement
import moe.forpleuvoir.nebula.serialization.base.SerializeObject
import moe.forpleuvoir.nebula.serialization.base.builder.build
import moe.forpleuvoir.nebula.serialization.json.JsonDialect

object TaskManager : HiiroSakuraData {

    object Config : ConfigGroup("hiirosakura.data.task_manager") {

        val scriptCommonLib by configString("script_common_lib", "")
            .uiWrapper { CodeConfigWrapper(it) }

        init {
            addConfig(QuickTickTaskExecuteScreen)
        }

    }

    init {
        Config.init()
    }

    override val key: String = "task_manager"

    private var nextKey: Long = 0

    val taskList: List<Keyed<KeybindTickTask>>
        field = mutableStateListOf()

    fun add(task: KeybindTickTask) {
        taskList.add(Keyed(nextKey++, task))
        InputHandler.register(task.keybind)
    }

    fun add(index: Int, task: Keyed<KeybindTickTask>) {
        taskList.add(index, task)
        InputHandler.register(task.value.keybind)
    }

    fun add(index: Int, task: KeybindTickTask) {
        taskList.add(index, Keyed(nextKey++, task))
        InputHandler.register(task.keybind)
    }

    fun update(index: Int, task: KeybindTickTask) {
        taskList.getOrNull(index)?.let {
            InputHandler.unregister(it.value.keybind)
            taskList[index] = it.copyValue(task)
            InputHandler.register(taskList[index].value.keybind)
        } ?: add(index, task)
    }

    fun moveElement(fromIndex: Int, toIndex: Int) {
        taskList.moveElement(fromIndex, toIndex)
    }

    fun removeAt(index: Int): Keyed<KeybindTickTask> =
        taskList.removeAt(index).apply { InputHandler.unregister(value.keybind) }

    fun clear() {
        taskList.forEach {
            InputHandler.unregister(it.value.keybind)
        }
        taskList.clear()
    }

    fun reBindKey() {
        taskList.forEach {
            InputHandler.unregister(it.value.keybind)
            InputHandler.register(it.value.keybind)
        }
    }

    override fun serialization(): SerializeObject = SerializeObject.build {
        "config"(Config)
        "tasks" arr {
            taskList.forEach { add(it.value) }
        }
    }

    override fun deserialization(data: SerializeElement) {
        loadSerialized(data).getOrThrow()
    }

    internal fun loadSerialized(data: SerializeElement): Result<Unit> = runCatching {
        var configElement: SerializeElement? = null
        var tasks: List<KeybindTickTask>? = null
        data.checkType<SerializeObject, Unit> { obj ->
            configElement = obj.requireKey("config")
            tasks = obj.requireKey("tasks").requireType<SerializeArray>().map { element ->
                KeybindTickTask.deserialization(element).getOrThrow()
            }
        }
        Config.resetDefault()
        Config.deserialization(configElement ?: error("Missing task config"))
        clear()
        tasks.orEmpty().forEach { add(it) }
    }

    internal fun clearToEmpty() {
        clear()
        Config.resetDefault()
    }

}

object TaskProfileParticipant : ProfileParticipant {

    override val id: String = "task_manager"

    internal var loadedSelection: ProfileSelection? = null

    override fun createOptions(): ProfileCreateOptionGroup = HSProfileDataSupport.optionGroup("tasks")

    override suspend fun saveCurrent(scope: ConfigProfileScope): Result<Unit> =
        saveTo(scope, scope.selection.value)

    override suspend fun activate(scope: ConfigProfileScope, target: ProfileSelection): Result<Unit> {
        HSTickTaskScheduler.clearAll()
        val file = HSProfileDataSupport.dataFile(scope, target, "${TaskManager.key}.json")
        val loaded = HSProfileDataSupport.readJsonIfExists(file)
        if (loaded.isFailure) {
            HSProfileDataSupport.reportLoadFailure(HSLang.Profile.loadTasksFailed, loaded.exceptionOrNull())
            TaskManager.clearToEmpty()
            loadedSelection = target
            return Result.success(Unit)
        }
        val element = loaded.getOrNull()
        if (element == null) {
            TaskManager.clearToEmpty()
            loadedSelection = target
            return Result.success(Unit)
        }
        TaskManager.loadSerialized(element).onFailure {
            HSProfileDataSupport.reportLoadFailure(HSLang.Profile.loadTasksFailed, it)
            TaskManager.clearToEmpty()
        }
        loadedSelection = target
        return Result.success(Unit)
    }

    override suspend fun create(scope: ConfigProfileScope, profile: String, choice: ProfileCreateChoice?): Result<Unit> {
        val start = HSProfileDataSupport.resolveStart(choice).getOrElse { return Result.failure(it) }
        return when (start) {
            HSProfileDataStart.Empty -> Result.success(Unit)
            is HSProfileDataStart.Copy -> {
                val targetFile = HSProfileDataSupport.dataFile(scope, ProfileSelection.Custom(profile), "${TaskManager.key}.json")
                if (start.source == scope.selection.value) {
                    val json = runCatching { JsonDialect.encode(TaskManager.serialization()) }.getOrElse { return Result.failure(it) }
                    HSProfileDataSupport.writeText(targetFile, json)
                } else {
                    val sourceFile = HSProfileDataSupport.dataFile(scope, start.source, "${TaskManager.key}.json")
                    HSProfileDataSupport.copyFile(sourceFile, targetFile)
                }
            }
        }
    }

    override suspend fun delete(scope: ConfigProfileScope, profile: String): Result<Unit> =
        HSProfileDataSupport.deleteFile(
            HSProfileDataSupport.dataFile(scope, ProfileSelection.Custom(profile), "${TaskManager.key}.json")
        )

    internal suspend fun ensureLoaded(scope: ConfigProfileScope, target: ProfileSelection) {
        if (loadedSelection != target) activate(scope, target)
    }

    private suspend fun saveTo(scope: ConfigProfileScope, target: ProfileSelection): Result<Unit> {
        val file = HSProfileDataSupport.dataFile(scope, target, "${TaskManager.key}.json")
        val json = runCatching { JsonDialect.encode(TaskManager.serialization()) }.getOrElse { return Result.failure(it) }
        return HSProfileDataSupport.writeText(file, json)
    }

}
