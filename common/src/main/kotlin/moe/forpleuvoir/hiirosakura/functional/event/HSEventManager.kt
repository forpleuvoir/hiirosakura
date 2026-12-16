package moe.forpleuvoir.hiirosakura.functional.event

import androidx.compose.runtime.mutableStateListOf
import moe.forpleuvoir.hiirosakura.HSLang
import moe.forpleuvoir.hiirosakura.common.HiiroSakuraData
import moe.forpleuvoir.hiirosakura.common.HSProfileDataStart
import moe.forpleuvoir.hiirosakura.common.HSProfileDataSupport
import moe.forpleuvoir.hiirosakura.functional.task.HSTickTaskScheduler
import moe.forpleuvoir.ibukigourd.config.profile.ConfigProfileScope
import moe.forpleuvoir.ibukigourd.config.profile.ProfileCreateChoice
import moe.forpleuvoir.ibukigourd.config.profile.ProfileCreateOptionGroup
import moe.forpleuvoir.ibukigourd.config.profile.ProfileParticipant
import moe.forpleuvoir.ibukigourd.config.profile.ProfileSelection
import moe.forpleuvoir.ibukigourd.ui.util.Keyed
import moe.forpleuvoir.ibukigourd.ui.util.values
import moe.forpleuvoir.ibukigourd.util.moveElement
import moe.forpleuvoir.nebula.common.util.checkType
import moe.forpleuvoir.nebula.serialization.base.SerializeElement
import moe.forpleuvoir.nebula.serialization.base.SerializeObject
import moe.forpleuvoir.nebula.serialization.base.builder.build
import moe.forpleuvoir.nebula.serialization.json.JsonDialect

object HSEventManager : HiiroSakuraData {

    override val key: String get() = "event_manager"

    private var nextKey = 0L

    val subscribers: List<Keyed<HSEventSubscriber>>
        field = mutableStateListOf()

    fun add(eventSubscriber: HSEventSubscriber) {
        eventSubscriber.unsubscribe()
        subscribers.add(Keyed(nextKey++, eventSubscriber))
        eventSubscriber.subscribe()
    }

    operator fun set(index: Int, task: HSEventSubscriber) {
        subscribers.getOrNull(index)?.value?.unsubscribe()
        subscribers[index] = Keyed(nextKey++, task)
        task.subscribe()
    }

    /**
     * 切换启用状态并同步事件注册：关闭时注销，开启时重新注册。
     *
     * [HSEventSubscriber.subscribe] 内部先注销、再按当前状态决定是否注册，两个方向都只需调它。
     */
    fun setEnabled(subscriber: HSEventSubscriber, enabled: Boolean) {
        subscriber.enabled = enabled
        subscriber.subscribe()
    }

    /** 按下标切换启用状态，见 [setEnabled]。 */
    fun setEnabled(index: Int, enabled: Boolean) {
        subscribers.getOrNull(index)?.value?.let { setEnabled(it, enabled) }
    }

    fun moveElement(fromIndex: Int, toIndex: Int) {
        subscribers.moveElement(fromIndex, toIndex)
    }

    fun remove(index: Int) {
        subscribers.getOrNull(index)?.value?.unsubscribe()
        subscribers.removeAt(index)
    }

    fun subscribeAll() {
        subscribers.values().forEach { it.subscribe() }
    }

    fun unsubscribeAll() {
        subscribers.values().forEach { it.unsubscribe() }
    }

    override fun serialization(): SerializeElement = SerializeObject.build {
        "subscribers" arr {
            subscribers.values().forEach {
                add(HSEventSubscriber.serialization(it))
            }
        }
    }

    override fun deserialization(data: SerializeElement) {
        loadSerialized(data).getOrThrow()
    }

    internal fun loadSerialized(data: SerializeElement): Result<Unit> = runCatching {
        var loaded: List<HSEventSubscriber>? = null
        data.checkType<SerializeObject, Unit> { obj ->
            val array = obj["subscribers"]?.asArray ?: error("Missing event subscribers")
            loaded = array.map { element -> HSEventSubscriber.deserialization(element).getOrThrow() }
        }
        unsubscribeAll()
        subscribers.clear()
        loaded.orEmpty().forEach { add(it) }
    }

    internal fun clearToEmpty() {
        unsubscribeAll()
        subscribers.clear()
    }

}

object EventProfileParticipant : ProfileParticipant {

    override val id: String = "event_manager"

    internal var loadedSelection: ProfileSelection? = null

    override fun createOptions(): ProfileCreateOptionGroup = HSProfileDataSupport.optionGroup("events")

    override suspend fun saveCurrent(scope: ConfigProfileScope): Result<Unit> =
        saveTo(scope, scope.selection.value)

    override suspend fun activate(scope: ConfigProfileScope, target: ProfileSelection): Result<Unit> {
        HSTickTaskScheduler.clearAll()
        val file = HSProfileDataSupport.dataFile(scope, target, "${HSEventManager.key}.json")
        val loaded = HSProfileDataSupport.readJsonIfExists(file)
        if (loaded.isFailure) {
            HSProfileDataSupport.reportLoadFailure(HSLang.Profile.loadEventsFailed, loaded.exceptionOrNull())
            HSEventManager.clearToEmpty()
            loadedSelection = target
            return Result.success(Unit)
        }
        val element = loaded.getOrNull()
        if (element == null) {
            HSEventManager.clearToEmpty()
            loadedSelection = target
            return Result.success(Unit)
        }
        HSEventManager.loadSerialized(element).onFailure {
            HSProfileDataSupport.reportLoadFailure(HSLang.Profile.loadEventsFailed, it)
            HSEventManager.clearToEmpty()
        }
        loadedSelection = target
        return Result.success(Unit)
    }

    override suspend fun create(scope: ConfigProfileScope, profile: String, choice: ProfileCreateChoice?): Result<Unit> {
        val start = HSProfileDataSupport.resolveStart(choice).getOrElse { return Result.failure(it) }
        return when (start) {
            HSProfileDataStart.Empty -> Result.success(Unit)
            is HSProfileDataStart.Copy -> {
                val targetFile = HSProfileDataSupport.dataFile(scope, ProfileSelection.Custom(profile), "${HSEventManager.key}.json")
                if (start.source == scope.selection.value) {
                    val json = runCatching { JsonDialect.encode(HSEventManager.serialization()) }.getOrElse { return Result.failure(it) }
                    HSProfileDataSupport.writeText(targetFile, json)
                } else {
                    val sourceFile = HSProfileDataSupport.dataFile(scope, start.source, "${HSEventManager.key}.json")
                    HSProfileDataSupport.copyFile(sourceFile, targetFile)
                }
            }
        }
    }

    override suspend fun delete(scope: ConfigProfileScope, profile: String): Result<Unit> =
        HSProfileDataSupport.deleteFile(
            HSProfileDataSupport.dataFile(scope, ProfileSelection.Custom(profile), "${HSEventManager.key}.json")
        )

    internal suspend fun ensureLoaded(scope: ConfigProfileScope, target: ProfileSelection) {
        if (loadedSelection != target) activate(scope, target)
    }

    private suspend fun saveTo(scope: ConfigProfileScope, target: ProfileSelection): Result<Unit> {
        val file = HSProfileDataSupport.dataFile(scope, target, "${HSEventManager.key}.json")
        val json = runCatching { JsonDialect.encode(HSEventManager.serialization()) }.getOrElse { return Result.failure(it) }
        return HSProfileDataSupport.writeText(file, json)
    }

}
