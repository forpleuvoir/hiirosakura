package moe.forpleuvoir.hiirosakura.common

import kotlinx.coroutines.runBlocking
import moe.forpleuvoir.hiirosakura.config.hsConfigProfileScope
import moe.forpleuvoir.hiirosakura.functional.event.EventProfileParticipant
import moe.forpleuvoir.hiirosakura.functional.task.TaskProfileParticipant
import moe.forpleuvoir.hiirosakura.util.logger
import moe.forpleuvoir.ibukigourd.event.events.client.ClientLifecycleEvent
import moe.forpleuvoir.nebula.common.api.Initializable
import moe.forpleuvoir.nebula.common.util.ioLaunch

object HiiroSakuraDataManager : Initializable {

    private val log = logger()

    override fun init() {
        ClientLifecycleEvent.Starting.register {
            runBlocking {
                val target = hsConfigProfileScope.selection.value
                TaskProfileParticipant.ensureLoaded(hsConfigProfileScope, target)
                EventProfileParticipant.ensureLoaded(hsConfigProfileScope, target)
            }
        }
        ClientLifecycleEvent.Stopping.register { onSave() }
        ClientLifecycleEvent.OpenGameMenu.register { asyncSave() }
    }

    fun onSave() {
        runBlocking {
            TaskProfileParticipant.saveCurrent(hsConfigProfileScope).onFailure {
                log.warn("Failed to save task profile data", it)
            }
            EventProfileParticipant.saveCurrent(hsConfigProfileScope).onFailure {
                log.warn("Failed to save event profile data", it)
            }
        }
    }

    fun asyncSave() {
        ioLaunch {
            TaskProfileParticipant.saveCurrent(hsConfigProfileScope).onFailure {
                log.warn("Failed to save task profile data", it)
            }
            EventProfileParticipant.saveCurrent(hsConfigProfileScope).onFailure {
                log.warn("Failed to save event profile data", it)
            }
        }
    }

}