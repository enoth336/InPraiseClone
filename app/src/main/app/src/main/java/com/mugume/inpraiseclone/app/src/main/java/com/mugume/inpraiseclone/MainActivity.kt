package com.mugume.inpraiseclone

import android.content.Context
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ChannelState(
    val id: Int,
    val name: String,
    val accent: Color,
    val volume: Float,
    val reverb: Float = 0.3f,
    val muted: Boolean = false,
    val solo: Boolean = false
)

class MainActivity : ComponentActivity() {
    private val padEngine = PadAudioEngine()
    private var midiStatus by mutableStateOf("No MIDI")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        padEngine.start()
        checkMidiDevices()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                InPraiseCloneApp(padEngine = padEngine, midiStatus = midiStatus)
            }
        }
    }

    private fun checkMidiDevices() {
        val midiManager = getSystemService(Context.MIDI_SERVICE) as? MidiManager ?: return
        val devices: Array<MidiDeviceInfo> = midiManager.devices
        midiStatus = if (devices.isNotEmpty()) {
            val name = devices[0].properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "USB MIDI"
            "MIDI: $name"
        } else {
            "MIDI: Ready (Connect USB)"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        padEngine.stop()
    }
}

@Composable
fun InPraiseCloneApp(padEngine: PadAudioEngine, midiStatus: String) {
    val cyan = Color(0xFF00E5FF)
    val bgDark = Color(0xFF0A0D12)
    val panelDark = Color(0xFF131924)

    var activeState by remember { mutableStateOf("VERSE") }
    var transpose by remember { mutableStateOf(0) }
    var selectedPadKey by remember { mutableStateOf<Int?>(null) }
    var padCutoff by remember { mutableStateOf(0.45f) }
    var masterVol by remember { mutableStateOf(0.8f) }

    val keys = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val states = listOf("INTRO", "VERSE", "CHORUS", "BRIDGE")

    var channels by remember {
        mutableStateOf(
            listOf(
                ChannelState(1, "GRAND", Color(0xFF00E5FF), 0.85f),
                ChannelState(2, "EP / RHODES", Color(0xFF40C4FF), 0.55f),
                ChannelState(3, "WARM PAD", Color(0xFF7C4DFF), 0.65f),
                ChannelState(4, "SHIMMER", Color(0xFFB388FF), 0.35f),
                ChannelState(5, "STRINGS", Color(0xFF1DE9B6), 0.40f),
                ChannelState(6, "ORGAN", Color(0xFFFFD740), 0.0f, muted = true),
                ChannelState(7, "SUB BASS", Color(0xFFFF6E40), 0.30f),
                ChannelState(8, "SYNTH LEAD", Color(0xFFFF4081), 0.0f, muted = true)
            )
        )
    }

    // Apply Pad engine params
    LaunchedEffect(selectedPadKey, padCutoff, masterVol, channels) {
        val warmPadCh = channels.find { it.id == 3 }
        padEngine.masterVolume = masterVol
        padEngine.padVolume = if (warmPadCh?.muted == true) 0f else (warmPadCh?.volume ?: 0.65f)
        padEngine.cutoff = padCutoff
        padEngine.setKey(selectedPadKey)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgDark)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // TOP BAR: Brand + States + Transpose + MIDI status
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(panelDark)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("InPraise Keys", color = cyan, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(midiStatus, color = Color(0xFF8FA3BF), fontSize = 10.sp)
            }

            // States Switcher
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                states.forEach { stateName ->
                    val isActive = activeState == stateName
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isActive) cyan else Color(0xFF1E293B))
                            .clickable {
                                activeState = stateName
                                channels = when (stateName) {
                                    "INTRO" -> channels.map {
                                        it.copy(volume = when (it.id) { 1 -> 0.5f; 3 -> 0.75f; 4 -> 0.45f; else -> 0.0f })
                                    }
                                    "VERSE" -> channels.map {
                                        it.copy(volume = when (it.id) { 1 -> 0.85f; 2 -> 0.55f; 3 -> 0.65f; else -> 0.1f })
                                    }
                                    "CHORUS" -> channels.map {
                                        it.copy(volume = when (it.id) { 1 -> 0.95f; 2 -> 0.7f; 3 -> 0.8f; 5 -> 0.75f; 7 -> 0.5f; else -> 0.4f })
                                    }
                                    else -> channels.map {
                                        it.copy(volume = when (it.id) { 1 -> 1.0f; 3 -> 0.85f; 4 -> 0.85f; 5 -> 0.9f; 6 -> 0.6f; else -> 0.5f })
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            stateName,
                            color = if (isActive) Color.Black else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Transpose
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("KEY", color = Color(0xFF8FA3BF), fontSize = 10.sp)
                Button(
                    onClick = { transpose-- },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B))
                ) { Text("-", fontSize = 14.sp) }
                Text(
                    if (transpose > 0) "+$transpose" else "$transpose",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Button(
                    onClick = { transpose++ },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B))
                ) { Text("+", fontSize = 14.sp) }
            }
        }

        // CENTER: 8-Channel Mixer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            channels.forEachIndexed { idx, ch ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(panelDark)
                        .border(1.dp, if (ch.muted) Color(0xFF263244) else ch.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(ch.name, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)

                    // Mute / Solo
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (ch.muted) Color(0xFFE53935) else Color(0xFF1E293B))
                                .clickable {
                                    channels = channels.toMutableList().also { list ->
                                        list[idx] = ch.copy(muted = !ch.muted)
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) { Text("M", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold) }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (ch.solo) Color(0xFFFFB300) else Color(0xFF1E293B))
                                .clickable {
                                    channels = channels.toMutableList().also { list ->
                                        list[idx] = ch.copy(solo = !ch.solo)
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) { Text("S", color = if (ch.solo) Color.Black else Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                    }

                    // Vertical Fader
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Slider(
                            value = ch.volume,
                            onValueChange = { newVal ->
                                channels = channels.toMutableList().also { list ->
                                    list[idx] = ch.copy(volume = newVal)
                                }
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = ch.accent,
                                activeTrackColor = ch.accent,
                                inactiveTrackColor = Color(0xFF1E293B)
                            ),
                            modifier = Modifier
                                .graphicsLayer {
                                    rotationZ = 270f
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                }
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(
                                        Constraints(
                                            minWidth = constraints.minHeight,
                                            maxWidth = constraints.maxHeight,
                                            minHeight = constraints.minWidth,
                                            maxHeight = constraints.maxWidth
                                        )
                                    )
                                    layout(placeable.height, placeable.width) {
                                        placeable.place(-placeable.width / 2 + placeable.height / 2, -placeable.height / 2 + placeable.width / 2)
                                    }
                                }
                                .fillMaxHeight(0.85f)
                        )
                    }

                    Text("${(ch.volume * 100).toInt()}%", color = ch.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // BOTTOM: 12-Key Ambient Worship Pad Deck + Filter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(panelDark)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("PAD", color = cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)

            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                keys.forEachIndexed { index, keyName ->
                    val isSelected = selectedPadKey == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) cyan else Color(0xFF1E293B))
                            .clickable {
                                selectedPadKey = if (isSelected) null else index
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            keyName,
                            color = if (isSelected) Color.Black else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(120.dp)) {
                Text("LPF", color = Color(0xFF8FA3BF), fontSize = 9.sp)
                Slider(
                    value = padCutoff,
                    onValueChange = { padCutoff = it },
                    colors = SliderDefaults.colors(thumbColor = cyan, activeTrackColor = cyan),
                    modifier = Modifier.height(24.dp)
                )
            }
        }
    }
}
