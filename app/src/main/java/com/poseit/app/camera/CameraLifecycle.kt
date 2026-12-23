package com.poseit.app.camera

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry

/**
 * The lifecycle the camera is bound to: that of the [screen], but it doesn't stop in the middle of a photo. Without this
 * the photo is lost when the user leaves the screen right after the shutter. Main thread only.
 */
internal class CameraLifecycle(val screen: LifecycleOwner) : LifecycleOwner {

    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry

    private val observer = LifecycleEventObserver { _, event -> follow(event.targetState) }

    /** While true the camera stays on although the screen has gone. */
    var held = false
        set(value) {
            field = value
            if (!value) follow(screen.lifecycle.currentState)
        }

    init {
        screen.lifecycle.addObserver(observer)
    }

    private fun follow(wanted: Lifecycle.State) {
        val now = registry.currentState
        if (wanted == now || held && wanted < now) return
        // A lifecycle that never began can't end.
        if (now == Lifecycle.State.INITIALIZED && wanted == Lifecycle.State.DESTROYED) return
        registry.currentState = wanted
    }
}
