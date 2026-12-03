package com.sixlink.app

import android.app.Application
import android.hardware.input.InputManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sixlink.core.model.Xbox360HidDescriptor
import com.sixlink.shizuku.GamepadState
import com.sixlink.shizuku.InputService
import com.sixlink.shizuku.ShizukuAvailability
import com.sixlink.shizuku.ShizukuInputManager
import com.sixlink.shizuku.UhidController
import com.sixlink.usb.ds3.Ds3UsbRepository
import com.sixlink.usb.ds3.Ds3UsbState
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SixLinkUiState(
    val shizuku: ShizukuAvailability = ShizukuAvailability.NOT_INSTALLED,
    val usb: Ds3UsbState = Ds3UsbState.Idle,
    val gamepad: GamepadState = GamepadState.Stopped,
    /** Set only after InputManager reports a 045E:028E device. */
    val verified: Boolean = false,
    val message: String? = null
)

class SixLinkViewModel(application: Application) : AndroidViewModel(application) {
    private val manager = ShizukuInputManager(application)
    private val usb = Ds3UsbRepository(application)

    private val _ui = MutableStateFlow(SixLinkUiState(shizuku = manager.availability()))
    val ui: StateFlow<SixLinkUiState> = _ui.asStateFlow()

    private val controller = MutableStateFlow<UhidController?>(null)
    private var verifyJob: Job? = null

    private val libraryPath: String
        get() = File(
            getApplication<Application>().applicationInfo.nativeLibraryDir,
            "libuhid_bridge.so"
        ).absolutePath

    init {
        viewModelScope.launch {
            usb.state.collect { state ->
                _ui.update {
                    it.copy(
                        usb = state,
                        message = if (state is Ds3UsbState.Failed) state.reason else it.message
                    )
                }
            }
        }
        viewModelScope.launch {
            usb.reports.collect { report -> controller.value?.send(report) }
        }
    }

    fun refresh() {
        _ui.update { it.copy(shizuku = manager.availability()) }
    }

    fun requestShizukuPermission() {
        manager.ensurePermission()
        refresh()
        _ui.update { it.copy(message = "Answer the Shizuku prompt, then press Start") }
    }

    fun start() {
        refresh()
        when (_ui.value.shizuku) {
            ShizukuAvailability.NOT_INSTALLED ->
                _ui.update { it.copy(message = "Shizuku is not installed") }
            ShizukuAvailability.NOT_RUNNING ->
                _ui.update { it.copy(message = "Start the Shizuku service, then press Start") }
            ShizukuAvailability.PERMISSION_REQUIRED -> {
                requestShizukuPermission()
                return
            }
            ShizukuAvailability.READY -> Unit
        }

        val existing = manager.currentService()
        if (existing != null) {
            startGamepad(existing)
            return
        }

        manager.onConnected = { service ->
            if (service == null) {
                _ui.update { it.copy(message = "Shizuku user service disconnected") }
            } else {
                startGamepad(service)
            }
        }
        manager.connect()
        _ui.update { it.copy(message = "Binding Shizuku user service…") }
    }

    fun stop() {
        controller.value?.stop()
        controller.value = null
        verifyJob?.cancel()
        usb.stop()
        _ui.update { it.copy(gamepad = GamepadState.Stopped, verified = false) }
    }

    fun requestUsbPermission() {
        val device = usb.findDevice() ?: return
        usb.requestPermission(device)
    }

    /** Called for USB attach, detach and permission broadcasts. */
    fun onUsbChanged() {
        val device = usb.findDevice()
        if (device == null) {
            if (_ui.value.usb !is Ds3UsbState.Streaming) usb.stop()
            return
        }
        if (controller.value == null) return
        if (usb.hasPermission(device)) usb.connect(device)
    }

    fun onShizukuPermissionResult() {
        refresh()
        when (_ui.value.shizuku) {
            ShizukuAvailability.READY -> start()
            ShizukuAvailability.PERMISSION_REQUIRED ->
                _ui.update { it.copy(message = "Shizuku permission was denied") }
            else -> Unit
        }
    }

    private fun startGamepad(service: InputService) {
        val controller = UhidController(service)
        this.controller.value = controller
        val result = controller.start(libraryPath)
        _ui.update {
            it.copy(
                gamepad = result,
                message = when (result) {
                    is GamepadState.Active -> "Virtual gamepad requested (${result.mode.name})"
                    is GamepadState.Failed -> result.reason
                    GamepadState.Stopped -> it.message
                }
            )
        }
        if (result is GamepadState.Active) {
            startVerify(controller)
            onUsbChanged()
        }
    }

    private fun startVerify(active: UhidController) {
        if (verifyJob?.isActive == true) return
        verifyJob = viewModelScope.launch {
            while (controller.value === active && active.state.value is GamepadState.Active) {
                _ui.update { it.copy(verified = hasXboxDevice()) }
                delay(1000)
            }
        }
    }

    private fun hasXboxDevice(): Boolean {
        val inputManager = getApplication<Application>().getSystemService(InputManager::class.java)
        return inputManager.inputDeviceIds.any { id ->
            val device = inputManager.getInputDevice(id) ?: return@any false
            device.vendorId == Xbox360HidDescriptor.VENDOR_ID &&
                device.productId == Xbox360HidDescriptor.PRODUCT_ID
        }
    }

    override fun onCleared() {
        stop()
        manager.onConnected = null
        manager.disconnect()
        usb.close()
    }

}
