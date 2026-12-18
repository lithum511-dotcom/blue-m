package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.CallSessionState
import com.example.ui.theme.BiueCobalt
import com.example.ui.theme.BiueCyan
import com.example.ui.theme.BiueError
import com.example.ui.theme.BiueMidnight
import com.example.ui.theme.BiueObsidian
import com.example.ui.theme.BiueSuccess
import com.example.ui.theme.BiueSurfaceElevated
import com.example.util.CallAlertHelper
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun BiueVideoCallStage(
    session: CallSessionState,
    ringtoneId: String,
    highQuality3D: Boolean,
    onAcceptCall: () -> Unit,
    onEndCall: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current.density

    var isMuted by remember { mutableStateOf(false) }
    var isVideoEnabled by remember(session.isVideo) { mutableStateOf(session.isVideo) }
    var isSpeakerOn by remember { mutableStateOf(true) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var cameraFlipCount by remember { mutableIntStateOf(0) }
    var callSeconds by remember { mutableIntStateOf(0) }
    var voiceLevel by remember { mutableFloatStateOf(0.25f) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true || hasCameraPermission
        hasMicPermission = grants[Manifest.permission.RECORD_AUDIO] == true || hasMicPermission
    }

    BackHandler { onEndCall() }

    DisposableEffect(session.isIncomingRinging, ringtoneId) {
        if (session.isIncomingRinging) {
            CallAlertHelper.startRingingPulse(context, ringtoneId)
        } else {
            CallAlertHelper.stopRingingPulse(context)
        }
        onDispose {
            CallAlertHelper.stopRingingPulse(context)
        }
    }

    LaunchedEffect(session.isIncomingRinging, isMuted) {
        if (!session.isIncomingRinging) {
            while (true) {
                delay(180L)
                voiceLevel = if (isMuted) 0.06f else (0.28f + 0.52f * abs(sin(System.currentTimeMillis() / 260.0)).toFloat())
            }
        } else {
            while (true) {
                delay(220L)
                voiceLevel = 0.35f + 0.45f * abs(sin(System.currentTimeMillis() / 320.0)).toFloat()
            }
        }
    }

    LaunchedEffect(session.isIncomingRinging) {
        if (!session.isIncomingRinging) {
            while (true) {
                delay(1000L)
                callSeconds++
            }
        }
    }

    DisposableEffect(isSpeakerOn, session.isIncomingRinging) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (!session.isIncomingRinging && audioManager != null) {
            try {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = isSpeakerOn
            } catch (_: Exception) {
            }
        }
        onDispose {
            try {
                if (audioManager != null) {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                    audioManager.mode = AudioManager.MODE_NORMAL
                }
            } catch (_: Exception) {
            }
        }
    }

    val stageFloat = if (highQuality3D) {
        val stageTransition = rememberInfiniteTransition(label = "callStage3d")
        val anim by stageTransition.animateFloat(
            initialValue = -2.2f,
            targetValue = 2.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "stageTilt"
        )
        anim
    } else {
        0f
    }

    val flipRotationY by animateFloatAsState(
        targetValue = if (highQuality3D) cameraFlipCount * 180f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "cameraFlip"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(BiueObsidian, BiueMidnight, BiueObsidian)
                )
            )
            .systemBarsPadding()
    ) {
        // 3D floating stage geometry in background
        Icosahedron3DCanvas(
            modifier = Modifier.fillMaxSize(),
            highQuality3D = highQuality3D,
            accentIntensity = if (session.isIncomingRinging) 1.2f else 0.75f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top peer header
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = BiueSurfaceElevated.copy(alpha = 0.85f)
                ) {
                    val modeTag = if (highQuality3D) "3D ENGINE" else "2D ECO"
                    Text(
                        text = if (session.isIncomingRinging) "INCOMING ${if (session.isVideo) "VIDEO" else "VOICE"} CALL • $modeTag"
                        else "${if (isVideoEnabled) "VIDEO" else "VOICE"} • ${"%02d:%02d".format(callSeconds / 60, callSeconds % 60)} • $modeTag",
                        style = MaterialTheme.typography.labelMedium,
                        color = BiueCyan,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = session.peerName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = session.peerBiueUid,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Center 3D Stage (Ringing Orb OR Depth-layered CameraX Video Preview)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (session.isIncomingRinging || !isVideoEnabled || !hasCameraPermission) {
                    Box(contentAlignment = Alignment.Center) {
                        if (session.isIncomingRinging) {
                            IncomingCallRingWave3D(
                                modifier = Modifier.size(310.dp),
                                highQuality3D = highQuality3D,
                                isRinging = true
                            )
                        }
                        SpatialVoiceRings3D(
                            modifier = Modifier.size(270.dp),
                            voiceActivity = voiceLevel,
                            highQuality3D = highQuality3D
                        )
                        BiueAvatar(
                            name = session.peerName,
                            avatarPreset = "cyan",
                            size = 112.dp
                        )
                    }
                    if (!session.isIncomingRinging && isVideoEnabled && !hasCameraPermission) {
                        Button(
                            onClick = {
                                permLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .testTag("grant_call_camera_button")
                        ) {
                            Text("Enable Camera & Mic for 3D Video")
                        }
                    }
                } else {
                    // Depth-layered 3D Video Stage with real CameraX preview
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationX = if (highQuality3D) stageFloat * 0.5f else 0f
                                rotationY = (flipRotationY % 360f) + stageFloat
                                cameraDistance = 14f * density
                            }
                            .clip(RoundedCornerShape(28.dp))
                            .border(2.dp, BiueCyan.copy(alpha = 0.65f), RoundedCornerShape(28.dp))
                            .background(BiueSurfaceElevated)
                    ) {
                        CameraXLivePreview(
                            useFrontCamera = useFrontCamera,
                            lifecycleOwner = lifecycleOwner,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Floating 3D remote PIP card
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(14.dp)
                                .size(width = 116.dp, height = 148.dp),
                            shape = RoundedCornerShape(20.dp),
                            color = BiueMidnight.copy(alpha = 0.88f),
                            tonalElevation = 8.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                SpatialVoiceRings3D(
                                    modifier = Modifier.size(104.dp),
                                    voiceActivity = voiceLevel,
                                    highQuality3D = highQuality3D
                                )
                                BiueAvatar(
                                    name = session.peerName,
                                    avatarPreset = "cobalt",
                                    size = 52.dp
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Controls
            if (session.isIncomingRinging) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledIconButton(
                            onClick = onEndCall,
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("decline_call_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = BiueError)
                        ) {
                            Icon(Icons.Filled.CallEnd, contentDescription = "Decline call", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Decline", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledIconButton(
                            onClick = {
                                if (!hasMicPermission || (session.isVideo && !hasCameraPermission)) {
                                    permLauncher.launch(
                                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                    )
                                }
                                onAcceptCall()
                            },
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("accept_call_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = BiueSuccess)
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Accept call", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Answer", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = BiueSurfaceElevated.copy(alpha = 0.92f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledIconButton(
                            onClick = {
                                if (!hasMicPermission) {
                                    permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                } else {
                                    isMuted = !isMuted
                                }
                            },
                            modifier = Modifier.size(52.dp).testTag("call_mute_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isMuted) BiueCobalt else BiueMidnight
                            )
                        ) {
                            Icon(
                                if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = "Toggle mute",
                                tint = Color.White
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                if (!hasCameraPermission) {
                                    permLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                                } else {
                                    isVideoEnabled = !isVideoEnabled
                                }
                            },
                            modifier = Modifier.size(52.dp).testTag("call_video_toggle_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isVideoEnabled) BiueCobalt else BiueMidnight
                            )
                        ) {
                            Icon(
                                if (isVideoEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                contentDescription = "Toggle video",
                                tint = Color.White
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                useFrontCamera = !useFrontCamera
                                cameraFlipCount++
                            },
                            modifier = Modifier.size(52.dp).testTag("call_flip_camera_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = BiueMidnight)
                        ) {
                            Icon(
                                Icons.Filled.Cameraswitch,
                                contentDescription = "Flip camera with 3D transition",
                                tint = Color.White
                            )
                        }

                        FilledIconButton(
                            onClick = { isSpeakerOn = !isSpeakerOn },
                            modifier = Modifier.size(52.dp).testTag("call_speaker_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isSpeakerOn) BiueCobalt else BiueMidnight
                            )
                        ) {
                            Icon(
                                Icons.Filled.VolumeUp,
                                contentDescription = "Toggle speaker",
                                tint = Color.White
                            )
                        }

                        FilledIconButton(
                            onClick = onEndCall,
                            modifier = Modifier.size(56.dp).testTag("end_call_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = BiueError)
                        ) {
                            Icon(
                                Icons.Filled.CallEnd,
                                contentDescription = "End call",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraXLivePreview(
    useFrontCamera: Boolean,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewView = remember { PreviewView(context) }

    LaunchedEffect(useFrontCamera) {
        try {
            val providerFuture = ProcessCameraProvider.getInstance(context)
            providerFuture.addListener({
                try {
                    val cameraProvider = providerFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview)
                } catch (_: Exception) {
                }
            }, ContextCompat.getMainExecutor(context))
        } catch (_: Exception) {
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}
