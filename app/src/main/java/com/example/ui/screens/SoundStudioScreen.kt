package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AudioDspState
import com.example.model.EqPresetDefinition
import com.example.model.SyncedEqPreset
import com.example.model.Track
import com.example.model.UiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundStudioScreen(
  currentTrack: Track?,
  dspState: AudioDspState,
  builtInPresets: List<EqPresetDefinition>,
  cloudPresetsState: UiState<List<SyncedEqPreset>>,
  aiEnhanceState: UiState<String>,
  onUpdateLoudnessBoost: (Int) -> Unit,
  onUpdateEqBand: (Int, Int) -> Unit,
  onUpdateBassBoost: (Int) -> Unit,
  onUpdateSpatializer: (Int) -> Unit,
  onUpdateCrossfade: (Int) -> Unit,
  onApplyPreset: (EqPresetDefinition) -> Unit,
  onSavePresetToCloud: (String, String) -> Unit,
  onDeleteCloudPreset: (String) -> Unit,
  onEnhanceWithAi: (String, String) -> Unit,
) {
  val outputDevices = listOf("In-Ear Earbuds", "Studio Headphones", "Phone Speaker", "Car Audio", "Party Bluetooth")
  var selectedDevice by remember { mutableStateOf(outputDevices.first()) }
  var soundGoal by remember { mutableStateOf("") }
  var showSavePresetDialog by remember { mutableStateOf(false) }

  val cloudPresets = (cloudPresetsState as? UiState.Success)?.data ?: emptyList()

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            Color(0xFF141824),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background,
          )
        )
      )
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 148.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Sound DSP Studio",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = if (currentTrack != null) {
              "Mastering '${currentTrack.title}' • ${if (dspState.hardwareEqActive) "Hardware DSP Active" else "Software Profile"}"
            } else {
              "Volume Booster, 5-Band EQ & AI Mastering"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // 1. Super Volume Booster Card (Beyond System Max)
      item {
        val boostDb = dspState.loudnessBoostMb / 100f
        val loudnessPercent = 100 + ((dspState.loudnessBoostMb / 1500f) * 100).toInt()
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(
                modifier = Modifier
                  .size(42.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
              }
              Column {
                Text("Super Volume Booster", style = MaterialTheme.typography.titleLarge)
                Text(
                  text = "Pushes output beyond 100% phone max",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = "+%.1f dB".format(boostDb),
                style = MaterialTheme.typography.titleLarge,
                color = if (dspState.loudnessBoostMb > 1000) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "$loudnessPercent% Output",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Slider(
            value = dspState.loudnessBoostMb.toFloat(),
            onValueChange = { onUpdateLoudnessBoost(it.toInt()) },
            valueRange = 0f..1500f,
            colors = SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.tertiary,
              activeTrackColor = MaterialTheme.colorScheme.tertiary,
              inactiveTrackColor = MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier.testTag("volume_booster_slider"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf("0 dB" to 0, "+6 dB" to 600, "+10 dB" to 1000, "MAX +15 dB" to 1500).forEach { (label, mb) ->
              val active = kotlin.math.abs(dspState.loudnessBoostMb - mb) <= 75
              Surface(
                color = if (active) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { onUpdateLoudnessBoost(mb) },
              ) {
                Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }
        }
      }
    }

    // 2. Gemini AI Sound Mastering Card
    item {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Column {
              Text("AI Sound Mastering", style = MaterialTheme.typography.titleLarge)
              Text(
                text = "Auto-tunes EQ, loudness & clarity for your gear",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            outputDevices.forEach { device ->
              FilterChip(
                selected = device == selectedDevice,
                onClick = { selectedDevice = device },
                label = { Text(device) },
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
              )
            }
          }

          OutlinedTextField(
            value = soundGoal,
            onValueChange = { soundGoal = it },
            placeholder = { Text("Goal (e.g. 'Malakas na bass pero malinaw vocals')") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_sound_goal_input"),
          )

          Button(
            onClick = { onEnhanceWithAi(selectedDevice, soundGoal) },
            enabled = aiEnhanceState !is UiState.Loading,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.secondary,
              contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(50.dp)
              .testTag("ai_enhance_sound_button"),
          ) {
            if (aiEnhanceState is UiState.Loading) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onSecondary, strokeWidth = 2.dp)
              Spacer(modifier = Modifier.width(10.dp))
              Text("Mastering audio curve...")
            } else {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("AI Enhance Sound", fontWeight = FontWeight.Bold)
            }
          }

          val reasonBanner = when (aiEnhanceState) {
            is UiState.Success -> aiEnhanceState.data
            is UiState.Error -> "Error: ${aiEnhanceState.message}"
            else -> dspState.aiEnhanceReason
          }
          if (reasonBanner.isNotBlank()) {
            Surface(
              color = if (aiEnhanceState is UiState.Error) MaterialTheme.colorScheme.error.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = reasonBanner,
                style = MaterialTheme.typography.bodyMedium,
                color = if (aiEnhanceState is UiState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }
      }
    }

    // 3. 5-Band Parametric Equalizer & Presets
    item {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text("5-Band Equalizer", style = MaterialTheme.typography.titleLarge)
              Text(
                text = "Active: ${dspState.eqPresetName}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            TextButton(
              onClick = { showSavePresetDialog = true },
              modifier = Modifier.testTag("save_eq_preset_button"),
            ) {
              Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Save & Sync")
            }
          }

          // Live EQ Frequency Response Curve Canvas
          val primaryColor = MaterialTheme.colorScheme.primary
          val secondaryColor = MaterialTheme.colorScheme.secondary
          val outlineColor = MaterialTheme.colorScheme.outline
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(110.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(MaterialTheme.colorScheme.background)
              .padding(horizontal = 14.dp, vertical = 12.dp),
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val midY = size.height / 2f
              drawLine(
                color = outlineColor,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.5f,
              )
              val bands = dspState.bandGainsMb
              if (bands.size >= 2) {
                val points = bands.mapIndexed { idx, gainMb ->
                  val x = (idx.toFloat() / (bands.size - 1)) * size.width
                  val normalized = ((gainMb - dspState.minBandLevelMb).toFloat() /
                    (dspState.maxBandLevelMb - dspState.minBandLevelMb).coerceAtLeast(1))
                    .coerceIn(0f, 1f)
                  val y = size.height - (normalized * size.height)
                  Offset(x, y)
                }
                val path = Path().apply {
                  moveTo(points.first().x, points.first().y)
                  for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                  }
                }
                drawPath(
                  path = path,
                  brush = Brush.horizontalGradient(listOf(primaryColor, secondaryColor)),
                  style = Stroke(width = 5f, cap = StrokeCap.Round),
                )
                points.forEach { pt ->
                  drawCircle(color = primaryColor, radius = 8f, center = pt)
                }
              }
            }
          }

          // Band Sliders
          dspState.bandGainsMb.forEachIndexed { idx, gainMb ->
            val hz = dspState.bandCenterFreqsHz.getOrElse(idx) { 1000 }
            val freqLabel = if (hz >= 1000) "%.1fkHz".format(hz / 1000f) else "${hz}Hz"
            val gainDb = gainMb / 100f
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = freqLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(62.dp),
              )
              Slider(
                value = gainMb.toFloat(),
                onValueChange = { onUpdateEqBand(idx, it.toInt()) },
                valueRange = dspState.minBandLevelMb.toFloat()..dspState.maxBandLevelMb.toFloat(),
                modifier = Modifier.weight(1f),
              )
              Text(
                text = "%+.1fdB".format(gainDb),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(58.dp),
              )
            }
          }

          // Preset Chips (Built-in + Cloud Synced)
          Text("Sound Presets", style = MaterialTheme.typography.titleMedium)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            builtInPresets.forEach { preset ->
              FilterChip(
                selected = dspState.eqPresetName == preset.name,
                onClick = { onApplyPreset(preset) },
                label = { Text(preset.name) },
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  selectedContainerColor = MaterialTheme.colorScheme.primary,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
              )
            }
            cloudPresets.forEach { cp ->
              val domain = EqPresetDefinition(
                id = cp.id,
                name = cp.name,
                description = cp.description,
                bandGainsMb = cp.bandGainsMb.map { it.toInt() },
                loudnessBoostMb = cp.loudnessBoostMb.toInt(),
                bassBoostStrength = cp.bassBoostStrength.toInt(),
                spatializerStrength = cp.spatializerStrength.toInt(),
                aiTuned = cp.aiTuned,
              )
              FilterChip(
                selected = dspState.eqPresetName == cp.name,
                onClick = { onApplyPreset(domain) },
                label = { Text(cp.name) },
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  selectedContainerColor = MaterialTheme.colorScheme.primary,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                trailingIcon = {
                  IconButton(
                    onClick = { onDeleteCloudPreset(cp.id) },
                    modifier = Modifier.size(18.dp),
                  ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Delete preset", modifier = Modifier.size(14.dp))
                  }
                },
              )
            }
          }
        }
      }
    }

    // 4. Bass Boost, 3D Spatializer & DJ Crossfade Card
    item {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.SurroundSound, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Bass, Spatial 3D & DJ Crossfade", style = MaterialTheme.typography.titleLarge)
          }

          // Bass Boost
          Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("Sub-Bass Engine", style = MaterialTheme.typography.titleMedium)
              Text("${dspState.bassBoostStrength / 10}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
              value = dspState.bassBoostStrength.toFloat(),
              onValueChange = { onUpdateBassBoost(it.toInt()) },
              valueRange = 0f..1000f,
            )
          }

          // 3D Spatializer
          Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("3D Spatial Surround", style = MaterialTheme.typography.titleMedium)
              Text("${dspState.spatializerStrength / 10}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
            Slider(
              value = dspState.spatializerStrength.toFloat(),
              onValueChange = { onUpdateSpatializer(it.toInt()) },
              valueRange = 0f..1000f,
            )
          }

          // Crossfade Slider + Equal Power Curve
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("DJ Crossfade Overlap", style = MaterialTheme.typography.titleMedium)
              }
              Text(
                text = if (dspState.crossfadeSeconds == 0) "Off (Gapless)" else "${dspState.crossfadeSeconds}s Smooth",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Slider(
              value = dspState.crossfadeSeconds.toFloat(),
              onValueChange = { onUpdateCrossfade(it.toInt()) },
              valueRange = 0f..12f,
              steps = 11,
              modifier = Modifier.testTag("crossfade_slider"),
            )

            val c1 = MaterialTheme.colorScheme.primary
            val c2 = MaterialTheme.colorScheme.secondary
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.background)
                .padding(10.dp),
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val outPath = Path()
                val inPath = Path()
                val steps = 32
                for (i in 0..steps) {
                  val t = i.toFloat() / steps
                  val x = t * size.width
                  val outY = size.height * (1f - cos(t * PI / 2.0).toFloat())
                  val inY = size.height * (1f - sin(t * PI / 2.0).toFloat())
                  if (i == 0) {
                    outPath.moveTo(x, outY)
                    inPath.moveTo(x, inY)
                  } else {
                    outPath.lineTo(x, outY)
                    inPath.lineTo(x, inY)
                  }
                }
                drawPath(outPath, color = c1, style = Stroke(width = 4f, cap = StrokeCap.Round))
                drawPath(inPath, color = c2, style = Stroke(width = 4f, cap = StrokeCap.Round))
              }
            }
          }
        }
      }
    }
    }
  }

  if (showSavePresetDialog) {
    var presetName by remember { mutableStateOf("") }
    var presetDesc by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showSavePresetDialog = false },
      title = { Text("Save & Sync EQ Profile") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = presetName,
            onValueChange = { presetName = it },
            label = { Text("Preset Name") },
            singleLine = true,
          )
          OutlinedTextField(
            value = presetDesc,
            onValueChange = { presetDesc = it },
            label = { Text("Description (optional)") },
            singleLine = true,
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onSavePresetToCloud(presetName, presetDesc)
            showSavePresetDialog = false
          },
        ) {
          Text("Save to Cloud")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSavePresetDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }
}
