package com.example.ui

import android.opengl.GLSurfaceView
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.engine.RealDriveRenderer
import com.example.systems.AppScreen
import com.example.systems.GameViewModel

@Composable
fun OpenGlViewport(
    viewModel: GameViewModel,
    screen: AppScreen,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(viewModel, context) {
        RealDriveRenderer(
            context = context.applicationContext,
            world = viewModel.world,
            onFrameTick = { dt -> viewModel.onGlFrameTick(dt) },
            onAssetStatus = { loading, err -> viewModel.reportGarageAssetStatus(loading, err) }
        )
    }
    val glSurfaceViewState = remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(lifecycleOwner, glSurfaceViewState.value) {
        val view = glSurfaceViewState.value
        if (view != null && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            view.onResume()
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glSurfaceViewState.value?.onResume()
                Lifecycle.Event.ON_PAUSE -> glSurfaceViewState.value?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glSurfaceViewState.value?.onPause()
        }
    }

    val gestureModifier = if (screen == AppScreen.GARAGE || screen == AppScreen.MAIN_MENU) {
        modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                viewModel.orbitGarageCamera(
                    deltaYaw = -pan.x * 0.0065f,
                    deltaPitch = pan.y * 0.005f,
                    zoomDelta = (1f - zoom) * 4.2f
                )
            }
        }
    } else modifier

    AndroidView(
        modifier = gestureModifier.fillMaxSize(),
        factory = { context ->
            object : GLSurfaceView(context) {
                init {
                    setEGLContextClientVersion(3)
                    setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                    holder.setFormat(android.graphics.PixelFormat.OPAQUE)
                    setRenderer(renderer)
                    renderMode = RENDERMODE_CONTINUOUSLY
                    isFocusable = true
                    isFocusableInTouchMode = true
                }

                override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
                    if (handleHardwareKey(viewModel, keyCode, true, event.repeatCount > 0)) return true
                    return super.onKeyDown(keyCode, event)
                }

                override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
                    if (handleHardwareKey(viewModel, keyCode, false, false)) return true
                    return super.onKeyUp(keyCode, event)
                }

                override fun onGenericMotionEvent(event: MotionEvent): Boolean {
                    if ((event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
                        event.action == MotionEvent.ACTION_MOVE
                    ) {
                        val steerAxis = event.getAxisValue(MotionEvent.AXIS_X)
                        val gasAxis = event.getAxisValue(MotionEvent.AXIS_RTRIGGER)
                            .coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_GAS))
                        val brakeAxis = event.getAxisValue(MotionEvent.AXIS_LTRIGGER)
                            .coerceAtLeast(event.getAxisValue(MotionEvent.AXIS_BRAKE))
                        val steer = if (kotlin.math.abs(steerAxis) < 0.08f) 0f else -steerAxis
                        viewModel.updateControlInput(throttle = gasAxis, brake = brakeAxis, steer = steer)
                        return true
                    }
                    return super.onGenericMotionEvent(event)
                }
            }.also { glSurfaceViewState.value = it }
        }
    )
}

fun handleHardwareKey(
    viewModel: GameViewModel,
    keyCode: Int,
    pressed: Boolean,
    isRepeat: Boolean
): Boolean {
    when (keyCode) {
        KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> {
            viewModel.updateControlInput(throttle = if (pressed) 1f else 0f)
            return true
        }
        KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> {
            viewModel.updateControlInput(brake = if (pressed) 1f else 0f)
            return true
        }
        KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
            viewModel.updateControlInput(steer = if (pressed) 1f else 0f)
            return true
        }
        KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
            viewModel.updateControlInput(steer = if (pressed) -1f else 0f)
            return true
        }
        KeyEvent.KEYCODE_SPACE -> {
            viewModel.updateControlInput(handbrake = pressed)
            return true
        }
    }
    if (!pressed || isRepeat) return false
    return when (keyCode) {
        KeyEvent.KEYCODE_C -> { viewModel.cycleCamera(); true }
        KeyEvent.KEYCODE_H -> { viewModel.toggleHeadlights(); true }
        KeyEvent.KEYCODE_E -> {
            if (viewModel.uiState.value.nearbyLandmark != null) {
                viewModel.openNearbyServiceStation()
            } else {
                viewModel.toggleEnterExitVehicle()
            }
            true
        }
        KeyEvent.KEYCODE_M -> { viewModel.navigateTo(AppScreen.WORLD_MAP); true }
        KeyEvent.KEYCODE_G -> { viewModel.toggleTransmissionMode(); true }
        KeyEvent.KEYCODE_R -> { viewModel.resetVehicleToNearestRoad(); true }
        KeyEvent.KEYCODE_ESCAPE -> { viewModel.togglePause(); true }
        else -> false
    }
}
