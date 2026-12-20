package com.nungil.devices

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.nungil.R
import com.nungil.contract.Buzz
import com.nungil.core.devices.CameraAddress
import com.nungil.core.devices.DevicePhrases
import com.nungil.databinding.DevicesFragmentBinding
import com.nungil.design.setHeading
import com.nungil.shell.MainActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Owner I. Connecting glasses and headphones: what is connected now, and one big button for each thing to do. */
class DevicesFragment : Fragment() {
    private var _binding: DevicesFragmentBinding? = null
    private val binding get() = _binding!!
    private lateinit var store: GlassesStore
    private val main get() = requireActivity() as MainActivity
    private val center get() = main.devices
    private val lang get() = main.lang

    /** A search or a connection that is going on. */
    private var work: Job? = null
    private var shownAt = 0L

    /** The link's thread: the picture on the page, a few times a second. */
    private val viewer = GlassesLink.Viewer { bitmap ->
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - shownAt < PICTURE_MS) return@Viewer
        shownAt = now
        _binding?.devicesPicture?.post { _binding?.devicesPicture?.setImageBitmap(bitmap) }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DevicesFragmentBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) = with(binding) {
        store = GlassesStore(requireContext())
        devicesSound.setHeading()
        devicesGlasses.setHeading()
        devicesBluetooth.setOnClickListener { center.openBluetooth() }
        devicesTestSound.setOnClickListener { main.speaker.sayNow(DevicePhrases.testSound(lang)) }
        devicesMic.isChecked = AudioRoute.wantsMic
        devicesMic.setOnCheckedChangeListener { _, on ->
            AudioRoute.useMic(on)
            main.speaker.sayNow(if (on) DevicePhrases.headsetMic(lang) else DevicePhrases.phoneMic(lang))
        }
        devicesFind.setOnClickListener { find() }
        devicesWifi.setOnClickListener { center.openWifi() }
        devicesConnect.setOnClickListener { connectTyped() }
        devicesAddress.setOnEditorActionListener { _, action, _ ->
            (action == EditorInfo.IME_ACTION_DONE).also { if (it) connectTyped() }
        }
        devicesUse.setOnCheckedChangeListener { button, on ->
            // Set from the stored value too (show): only a change by the user counts.
            if (button.isPressed || button.isAccessibilityFocused) use(on)
        }
        devicesTurn.setOnClickListener {
            store.turn += 90
            GlassesLink.restart(requireContext())
        }
        devicesForget.setOnClickListener {
            stopWatching()
            center.turnOff()
            store.address = null
            store.turn = 0
            show()
        }
        show()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                watchPicture()
                launch { combine(AudioRoute.headset, AudioRoute.micOn) { headset, _ -> headset }.collect { showHeadset(it) } }
                launch { GlassesLink.state.collect { showGlasses() } }
            }
        }
        if (center.takePendingFind()) find()
    }

    override fun onStop() {
        stopWatching()
        super.onStop()
    }

    private fun showHeadset(headset: AudioRoute.Headset?) = with(binding) {
        devicesSoundState.text = when {
            headset == null -> getString(R.string.devices_headset_none)
            headset.name.isBlank() -> getString(R.string.devices_headset_on)
            else -> getString(R.string.devices_headset_named, headset.name)
        }
        devicesMicState.text = getString(if (AudioRoute.micOn.value) R.string.devices_mic_headset else R.string.devices_mic_phone)
    }

    /** What belongs to glasses that are set up is there only then. */
    private fun show() = with(binding) {
        val address = store.address
        devicesUse.isVisible = address != null
        devicesUse.isChecked = store.on
        devicesTurn.isVisible = address != null
        devicesForget.isVisible = address != null
        if (address != null && devicesAddress.text.isNullOrEmpty()) devicesAddress.setText(CameraAddress.shown(address))
        if (address == null) devicesAddress.text = null
        showGlasses()
    }

    private fun showGlasses() {
        val b = _binding ?: return
        val state = GlassesLink.state.value
        b.devicesUse.isChecked = store.on
        b.devicesPicture.isVisible = store.on && state == GlassesLink.State.LIVE
        b.devicesGlassesState.text = getString(
            when {
                work?.isActive == true -> R.string.devices_glasses_looking
                store.address == null -> R.string.devices_glasses_none
                !store.on -> R.string.devices_glasses_off
                state == GlassesLink.State.LIVE -> R.string.devices_glasses_on
                state == GlassesLink.State.LOST -> R.string.devices_glasses_lost
                else -> R.string.devices_glasses_connecting
            },
        )
    }

    private fun watchPicture() {
        if (store.on && work?.isActive != true) GlassesLink.open(requireContext(), viewer)
    }

    private fun stopWatching() = GlassesLink.drop(viewer)

    private fun use(on: Boolean) {
        if (on) {
            connect(listOfNotNull(store.address))
        } else {
            stopWatching()
            center.turnOff()
            show()
        }
    }

    private fun connectTyped() {
        val typed = binding.devicesAddress.text?.toString().orEmpty()
        val saved = store.address
        // The address on the screen is without its password.
        val urls = if (saved != null && typed == CameraAddress.shown(saved)) listOf(saved) else CameraAddress.candidates(typed)
        if (urls.isEmpty()) {
            main.haptics.buzz(Buzz.ERROR)
            main.speaker.sayNow(DevicePhrases.badAddress(lang))
        } else {
            connect(urls)
        }
    }

    private fun connect(urls: List<String>) = begin(DevicePhrases.connecting(lang)) {
        val picture = center.look(urls)
        if (picture == null) failed(DevicePhrases.noAnswer(lang)) else done(picture)
    }

    private fun find() = begin(DevicePhrases.looking(lang)) {
        val found = GlassesFinder.find(requireContext())
        when (found.size) {
            0 -> failed(DevicePhrases.notFound(lang))
            1 -> {
                list(found)
                val one = found.single()
                main.askYesNo(viewLifecycleOwner, DevicePhrases.found(one.name, lang)) { yes ->
                    if (yes) done(one.picture) else main.speaker.say(DevicePhrases.cancelled(lang))
                }
            }
            else -> {
                list(found)
                main.speaker.sayNow(DevicePhrases.foundMany(found.size, lang))
            }
        }
    }

    /** One thing at a time, with the page's own picture off: many small cameras serve one viewer only. */
    private fun begin(sentence: String, job: suspend () -> Unit) {
        if (work?.isActive == true) return
        main.speaker.sayNow(sentence)
        binding.devicesFound.removeAllViews()
        stopWatching()
        work = viewLifecycleOwner.lifecycleScope.launch {
            buttons(false)
            try {
                delay(FREE_MS)
                job()
            } finally {
                work = null
                if (_binding != null) {
                    buttons(true)
                    show()
                    watchPicture()
                }
            }
        }
        showGlasses()
    }

    private fun buttons(on: Boolean) = with(binding) {
        listOf(devicesFind, devicesConnect, devicesTurn, devicesForget, devicesUse).forEach { it.isEnabled = on }
    }

    private fun failed(sentence: String) {
        main.haptics.buzz(Buzz.ERROR)
        main.speaker.sayNow(sentence)
    }

    private fun done(picture: GlassesLink.Picture) {
        if (_binding == null) return
        binding.devicesFound.removeAllViews()
        binding.devicesAddress.setText(CameraAddress.shown(picture.url))
        center.connected(picture)
        show()
        watchPicture()
    }

    private fun list(found: List<GlassesFinder.Found>) {
        for (one in found) {
            val button = layoutInflater.inflate(R.layout.devices_found_button, binding.devicesFound, false) as MaterialButton
            button.text = getString(R.string.devices_connect_to, one.name ?: CameraAddress.host(one.picture.url))
            button.setOnClickListener { done(one.picture) }
            binding.devicesFound.addView(button)
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private companion object {
        const val PICTURE_MS = 100L

        /** For the camera to notice that the page's own connection is gone. */
        const val FREE_MS = 500L
    }
}
