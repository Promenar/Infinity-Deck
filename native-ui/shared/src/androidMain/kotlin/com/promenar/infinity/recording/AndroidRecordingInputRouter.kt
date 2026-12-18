package com.promenar.infinity.recording

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioRouting
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal interface CaptureRouteLease : AutoCloseable {
    val selectedDevice: RecordingInputDevice?
    val routedDevice: RecordingInputDevice?
    val ownsAudioMode: Boolean
    suspend fun awaitReady(timeoutMs: Long = 2_500L): Boolean
    fun verifyPostStart(audioRecord: AudioRecord): Boolean
}

internal class AndroidRecordingInputRouter(context: Context) : RecordingInputRouter, AutoCloseable {
    private val context = context.applicationContext
    private val audioManager = this.context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val executor = this.context.mainExecutor
    private val lock = Any()
    private val devicesValue = MutableStateFlow<List<RecordingInputDevice>>(emptyList())
    private val activeDeviceValue = MutableStateFlow<RecordingInputDevice?>(null)
    private var selectedDeviceId: String? = null
    private var activeLease: RouteLease? = null
    private var closed = false

    override val devices: StateFlow<List<RecordingInputDevice>> = devicesValue.asStateFlow()
    override val activeDevice: StateFlow<RecordingInputDevice?> = activeDeviceValue.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            onDevicesChanged(emptySet())
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            onDevicesChanged(removedDevices.map { it.id }.toSet())
        }
    }

    init {
        synchronized(lock) {
            refreshDevices()
            audioManager.registerAudioDeviceCallback(deviceCallback, handler)
        }
    }

    override suspend fun select(deviceId: String): Boolean = synchronized(lock) {
        if (closed) return@synchronized false
        refreshDevices()
        val device = devicesValue.value.firstOrNull { it.id == deviceId } ?: return@synchronized false
        selectedDeviceId = deviceId
        if (activeLease == null) activeDeviceValue.value = device
        true
    }

    override suspend fun clearSelection(): Unit = synchronized(lock) {
        selectedDeviceId = null
        if (activeLease == null) activeDeviceValue.value = null
    }

    fun bindForCapture(
        audioRecord: AudioRecord,
        preferredDeviceId: String?,
        onEvent: (RecordingAudioSystemEvent) -> Unit,
    ): CaptureRouteLease = synchronized(lock) {
        check(!closed)
        check(activeLease == null)
        val snapshot = refreshDevices()
        val requestedId = preferredDeviceId ?: selectedDeviceId
        val target = snapshot.all.firstOrNull { it.id.toString() == requestedId }
        val lease = RouteLease(audioRecord, target, onEvent)
        activeLease = lease
        activeDeviceValue.value = null
        if (requestedId != null && target == null) {
            lease.failPreparation()
        } else {
            lease.prepare(snapshot)
        }
        lease
    }

    override fun close(): Unit = synchronized(lock) {
        if (closed) return@synchronized
        closed = true
        activeLease?.close()
        runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
        activeDeviceValue.value = null
    }

    private data class DeviceSnapshot(
        val inputs: List<AudioDeviceInfo>,
        val communication: List<AudioDeviceInfo>,
    ) {
        val all = (inputs + communication).distinctBy { it.id }
    }

    private fun refreshDevices(): DeviceSnapshot {
        val snapshot = DeviceSnapshot(
            inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS).toList(),
            communication = runCatching { audioManager.availableCommunicationDevices }.getOrDefault(emptyList()),
        )
        devicesValue.value = snapshot.all.map { it.toRecordingDevice() }
        return snapshot
    }

    private fun onDevicesChanged(removedIds: Set<Int>) {
        val notification = synchronized(lock) {
            if (closed) return
            val snapshot = refreshDevices()
            val lease = activeLease
            if (lease == null) {
                activeDeviceValue.value = devicesValue.value.firstOrNull { it.id == selectedDeviceId }
                return
            }
            lease.onDevicesChanged(snapshot, removedIds)?.let { lease to it }
        }
        notification?.let { (lease, event) -> lease.emit(event) }
    }

    private enum class Readiness { PENDING, READY, FAILED }

    private inner class RouteLease(
        private val audioRecord: AudioRecord,
        private val target: AudioDeviceInfo?,
        private val onEvent: (RecordingAudioSystemEvent) -> Unit,
    ) : CaptureRouteLease {
        override val selectedDevice = target?.toRecordingDevice()
        private val readiness = MutableStateFlow(Readiness.PENDING)
        private var inputTarget: AudioDeviceInfo? = null
        private var routed: RecordingInputDevice? = null
        private var ownedCommunicationDevice: AudioDeviceInfo? = null
        private var previousMode = AudioManager.MODE_NORMAL
        private var ownedAudioMode = false
        private var communicationListenerRegistered = false
        private var routingListenerRegistered = false
        private var verified = false
        @Volatile private var released = false

        override val routedDevice: RecordingInputDevice?
            get() = synchronized(lock) { routed }
        override val ownsAudioMode: Boolean
            get() = synchronized(lock) { ownedAudioMode }

        private val communicationListener = AudioManager.OnCommunicationDeviceChangedListener {
            val event = synchronized(lock) { onCommunicationChanged() }
            event?.let(::emit)
        }

        private val routingListener = AudioRouting.OnRoutingChangedListener { routing ->
            val event = synchronized(lock) {
                if (released || !verified || readiness.value == Readiness.FAILED) null
                else onRouteChanged(routing.routedDevice)
            }
            event?.let(::emit)
        }

        fun prepare(snapshot: DeviceSnapshot) {
            try {
                when {
                    target == null -> readiness.value = Readiness.READY
                    selectedDevice?.supportsCommunicationRouting == true -> prepareCommunication(snapshot, target)
                    else -> {
                        inputTarget = target.findEndpoint(snapshot.inputs)
                        if (inputTarget?.let { audioRecord.setPreferredDevice(it) } == true) {
                            readiness.value = Readiness.READY
                        } else {
                            failPreparation()
                        }
                    }
                }
            } catch (_: SecurityException) {
                failPreparation()
            } catch (error: RuntimeException) {
                failPreparation()
                close()
                throw error
            }
        }

        private fun prepareCommunication(snapshot: DeviceSnapshot, target: AudioDeviceInfo) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                failPreparation()
                return
            }
            // 通信路由选择输出端，录音偏好必须使用对应的输入端。
            val communicationTarget = target.findEndpoint(snapshot.communication)
            if (communicationTarget == null) {
                failPreparation()
                return
            }
            previousMode = audioManager.mode
            if (previousMode != AudioManager.MODE_NORMAL && previousMode != AudioManager.MODE_IN_COMMUNICATION) {
                failPreparation()
                return
            }
            if (previousMode == AudioManager.MODE_NORMAL) {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                ownedAudioMode = true
            }
            registerCommunicationListener()
            if (!audioManager.setCommunicationDevice(communicationTarget)) {
                failPreparation()
                return
            }
            ownedCommunicationDevice = communicationTarget
            completeCommunicationRoute(refreshDevices())
        }

        private fun registerCommunicationListener() {
            if (!communicationListenerRegistered) {
                audioManager.addOnCommunicationDeviceChangedListener(executor, communicationListener)
                communicationListenerRegistered = true
            }
        }

        private fun completeCommunicationRoute(snapshot: DeviceSnapshot) {
            val communicationTarget = ownedCommunicationDevice ?: return
            if (readiness.value != Readiness.PENDING ||
                audioManager.communicationDevice?.id != communicationTarget.id
            ) return
            val input = target?.findEndpoint(snapshot.inputs) ?: return
            if (audioRecord.setPreferredDevice(input)) {
                inputTarget = input
                readiness.value = Readiness.READY
            } else {
                failPreparation()
            }
        }

        override suspend fun awaitReady(timeoutMs: Long): Boolean {
            val result = withTimeoutOrNull(timeoutMs) { readiness.first { it != Readiness.PENDING } }
            return synchronized(lock) {
                if (result == null && readiness.value == Readiness.PENDING) failPreparation()
                !released && readiness.value == Readiness.READY
            }
        }

        override fun verifyPostStart(audioRecord: AudioRecord): Boolean = synchronized(lock) {
            if (released || readiness.value != Readiness.READY || this.audioRecord !== audioRecord) {
                return@synchronized false
            }
            try {
                registerCommunicationListener()
                if (!routingListenerRegistered) {
                    audioRecord.addOnRoutingChangedListener(routingListener, handler)
                    routingListenerRegistered = true
                }
                val actual = audioRecord.routedDevice
                routed = actual?.toRecordingDevice()
                activeDeviceValue.value = routed
                val communicationId = ownedCommunicationDevice?.id
                if ((target != null && (actual == null || actual.id != inputTarget?.id)) ||
                    (communicationId != null && audioManager.communicationDevice?.id != communicationId)
                ) {
                    readiness.value = Readiness.FAILED
                    return@synchronized false
                }
                verified = true
                true
            } catch (_: SecurityException) {
                readiness.value = Readiness.FAILED
                false
            }
        }

        fun onDevicesChanged(snapshot: DeviceSnapshot, removedIds: Set<Int>): RecordingAudioSystemEvent? {
            if (released || readiness.value == Readiness.FAILED) return null
            val current = routed
            if (removedIds.any { id ->
                    id.toString() == current?.id || id == target?.id || id == inputTarget?.id ||
                        id == ownedCommunicationDevice?.id
                }
            ) {
                readiness.value = Readiness.FAILED
                routed = null
                activeDeviceValue.value = null
                return RecordingAudioSystemEvent.InputDisconnected(current?.id ?: selectedDevice?.id)
            }
            try {
                completeCommunicationRoute(snapshot)
            } catch (_: SecurityException) {
                failPreparation()
            }
            return null
        }

        private fun onCommunicationChanged(): RecordingAudioSystemEvent? {
            if (released || readiness.value == Readiness.FAILED) return null
            try {
                val communicationTarget = ownedCommunicationDevice ?: return null
                val actual = audioManager.communicationDevice
                if (readiness.value == Readiness.PENDING) {
                    completeCommunicationRoute(refreshDevices())
                } else if (actual?.id != communicationTarget.id) {
                    readiness.value = Readiness.FAILED
                    val previous = routed ?: selectedDevice
                    // 通信输出已切换时，录音输入可能尚未来得及报告新路由。
                    val current = if (verified) {
                        audioRecord.routedDevice?.toRecordingDevice()?.takeUnless { it.id == previous?.id }
                    } else {
                        null
                    }
                    routed = current
                    activeDeviceValue.value = current
                    return RecordingAudioSystemEvent.InputRouteChanged(previous?.id, current?.id, current?.kind)
                }
            } catch (_: SecurityException) {
                val previous = routed ?: selectedDevice
                failPreparation()
                return RecordingAudioSystemEvent.InputDisconnected(previous?.id)
            }
            return null
        }

        private fun onRouteChanged(actual: AudioDeviceInfo?): RecordingAudioSystemEvent? {
            val previous = routed
            val current = actual?.toRecordingDevice()
            routed = current
            activeDeviceValue.value = current
            if (previous == null || previous.id == current?.id) return null
            if (previous.kind != RecordingInputDeviceKind.BUILTIN_MIC || target != null) {
                readiness.value = Readiness.FAILED
                return RecordingAudioSystemEvent.InputRouteChanged(previous.id, current?.id, current?.kind)
            }
            return null
        }

        fun emit(event: RecordingAudioSystemEvent) {
            if (!released) onEvent(event)
        }

        fun failPreparation() {
            readiness.value = Readiness.FAILED
            releaseRouting()
        }

        private fun releaseRouting() {
            if (routingListenerRegistered) {
                routingListenerRegistered = false
                runCatching { audioRecord.removeOnRoutingChangedListener(routingListener) }
            }
            if (communicationListenerRegistered) {
                communicationListenerRegistered = false
                runCatching { audioManager.removeOnCommunicationDeviceChangedListener(communicationListener) }
            }
            if (ownedCommunicationDevice != null) {
                ownedCommunicationDevice = null
                runCatching { audioManager.clearCommunicationDevice() }
            }
            if (ownedAudioMode) {
                ownedAudioMode = false
                runCatching { audioManager.mode = previousMode }
            }
        }

        override fun close(): Unit = synchronized(lock) {
            if (released) return@synchronized
            released = true
            readiness.value = Readiness.FAILED
            releaseRouting()
            routed = null
            if (activeLease === this) {
                activeLease = null
                activeDeviceValue.value = devicesValue.value.firstOrNull { it.id == selectedDeviceId }
            }
        }
    }
}

// 同一硬件的输入、输出端可能有不同 ID，地址缺失时仅接受类型唯一且无地址冲突的候选。
private fun AudioDeviceInfo.findEndpoint(candidates: List<AudioDeviceInfo>): AudioDeviceInfo? {
    candidates.firstOrNull { it.id == id }?.let { return it }
    val sameType = candidates.filter { it.type == type }
    if (address.isNotEmpty()) {
        sameType.singleOrNull { it.address == address }?.let { return it }
    }
    return sameType.singleOrNull()?.takeIf { address.isEmpty() || it.address.isEmpty() }
}

private fun AudioDeviceInfo.toRecordingDevice(): RecordingInputDevice {
    val kind = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> RecordingInputDeviceKind.BUILTIN_MIC
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> RecordingInputDeviceKind.WIRED_HEADSET
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> RecordingInputDeviceKind.USB_MIC
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_HEARING_AID -> RecordingInputDeviceKind.BLUETOOTH
        else -> RecordingInputDeviceKind.OTHER
    }
    return RecordingInputDevice(
        id = id.toString(),
        label = productName.toString(),
        kind = kind,
        supportsCommunicationRouting = kind == RecordingInputDeviceKind.BLUETOOTH,
    )
}
