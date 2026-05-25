package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import com.example.sensor.ImuDataSnapshot
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import com.example.data.database.TrialEntity
import com.example.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val users by viewModel.usersList.collectAsStateWithLifecycle()
    val selectedUser by viewModel.selectedUser.collectAsStateWithLifecycle()
    val activities = viewModel.activitiesList
    val selectedActivity by viewModel.selectedActivity.collectAsStateWithLifecycle()

    val isRecording by viewModel.isRecordingState.collectAsStateWithLifecycle()
    val trialNumber by viewModel.currentTrialNumber.collectAsStateWithLifecycle()
    val currentFileName by viewModel.currentFileName.collectAsStateWithLifecycle()

    val elapsedTime by viewModel.elapsedTimeText.collectAsStateWithLifecycle()
    val countRow by viewModel.rowCount.collectAsStateWithLifecycle()

    val deviceStatusMsg by viewModel.deviceStatusMessage.collectAsStateWithLifecycle()
    val errorMsg by viewModel.errorMessage.collectAsStateWithLifecycle()

    // Stable high-visibility indicator for active recording state (prevents main thread starvation and test looper freezes)
    val recordingPulseAlpha = 1.0f

    // Base background brush (Geometric Balance Light Lavender Canvas)
    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFFEF7FF), // Primary Canvas Background
            Color(0xFFF3EDF7), // Neutral Soft Gray/Purple
            Color(0xFFFEF7FF)
        )
    )

    // Main Scaffold handling top Status Bars & bottom Nav Safe insets
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = Color.Transparent
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. APPLICATION HEADER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "IMU TRACKING",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D1B20), // Charcoal Major title
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Samsung Galaxy A73 5G Optimized",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF49454F), // Muted dark purple/gray text
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Core configuration badge (Fixed 50Hz and ZOH status)
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = if (isRecording) Color(0xFFFFDAD9) else Color(0xFFE8DEF8),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isRecording) Color(0xFFBA1A1A) else Color(0xFFCAC4D0)
                        ),
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isRecording) Color(0xFFBA1A1A).copy(alpha = recordingPulseAlpha)
                                        else Color(0xFF6750A4)
                                    )
                            )
                            Text(
                                text = if (isRecording) "RECORDING" else "50Hz (ZOH)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isRecording) Color(0xFF410002) else Color(0xFF6750A4)
                            )
                        }
                    }
                }

                // 2. INLINE NOTIFICATIONS (Naturally shifts layout contents down under Header without clipping buttons)
                AnimatedVisibility(
                    visible = errorMsg != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFDAD9)),
                        border = BorderStroke(1.dp, Color(0xFFBA1A1A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Error Info",
                                tint = Color(0xFF410002)
                            )
                            Text(
                                text = errorMsg ?: "",
                                color = Color(0xFF410002),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.dismissErrorMessage() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Dismiss Error",
                                    tint = Color(0xFF410002),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = deviceStatusMsg != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE8DEF8)),
                        border = BorderStroke(1.dp, Color(0xFF6750A4)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Status Details",
                                tint = Color(0xFF6750A4)
                            )
                            Text(
                                text = deviceStatusMsg ?: "",
                                color = Color(0xFF21005D),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.dismissStatusMessage() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Dismiss Status",
                                    tint = Color(0xFF21005D),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // 2. CONFIGURATION SELECTION PANEL (USER & ACTIVITY DROPDOWNS)
            Card(
                shape = RoundedCornerShape(28.dp), // Highly rounded geometric balance card
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFF3EDF7) // Balanced Off-White Purple Accent
                ),
                border = BorderStroke(1.dp, Color(0xFFCAC4D0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Cấu hình Đo (IMU Configuration)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D1B20)
                    )

                    // User Selector Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ImuDropdown(
                            label = "Quản lý Hồ sơ (Dropdown User)",
                            selectedValue = selectedUser,
                            options = users,
                            onValueChange = { viewModel.selectUser(it) },
                            enabled = !isRecording,
                            modifier = Modifier.weight(1f)
                        )

                        // [+] button to create new users automatically as per FR2.1
                        Button(
                            onClick = { viewModel.addNewUser() },
                            enabled = !isRecording,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF6750A4),
                                contentColor = Color.White,
                                disabledContainerColor = Color(0xFFE7E0EC),
                                disabledContentColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier
                                .size(52.dp)
                                .border(
                                    width = 1.dp,
                                    color = if (!isRecording) Color(0xFF6750A4).copy(alpha = 0.5f) else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Thêm Người Dùng Mới",
                                tint = if (!isRecording) Color.White else Color(0xFF94A3B8)
                            )
                        }
                    }

                    // Activity Selector Row (10 fixed items activity_01 to activity_10)
                    ImuDropdown(
                        label = "Nhãn Hoạt động (Dropdown Activity)",
                        selectedValue = selectedActivity,
                        options = activities,
                        onValueChange = { viewModel.selectActivity(it) },
                        enabled = !isRecording,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 4. DISPLAY REAL-TIME STATUS & METRICS CARD
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isRecording) Color(0xFFEADDFF) else Color(0xFFF3EDF7) // Balanced accent card
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isRecording) Color(0xFF6750A4) else Color(0xFFCAC4D0)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isRecording) "● ĐANG GHI DỮ LIỆU" else "TRẠNG THÁI HỆ THỐNG",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isRecording) Color(0xFF21005D) else Color(0xFF49454F)
                    )

                    // Target filename path
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, Color(0xFFCAC4D0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "File sắp lưu:",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF49454F)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = currentFileName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF21005D),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Large Watch digits and written row count
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = elapsedTime,
                                style = MaterialTheme.typography.displayMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF21005D)
                            )
                            Text(
                                text = "Thời gian (MM:SS)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF49454F)
                            )
                        }

                        // Divider
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .width(1.dp)
                                .background(Color(0xFFCAC4D0))
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = countRow.toString(),
                                style = MaterialTheme.typography.displayMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (isRecording) Color(0xFF10B981) else Color(0xFF21005D)
                            )
                            Text(
                                text = "Số điểm (50Hz rows)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF49454F)
                            )
                        }
                    }
                }
            }

            // 5. CONTROL BUTTONS (SAFETY SHIELD MECHANICAL STATE)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // START Record BUTTON
                Button(
                    onClick = { viewModel.startRecordingFlow() },
                    enabled = !isRecording,
                    shape = RoundedCornerShape(100.dp), // Dynamic pill button
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF6750A4),
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFFE7E0EC),
                        disabledContentColor = Color(0xFF94A3B8)
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Bắt đầu thu"
                        )
                        Text(
                            text = "BẮT ĐẦU",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                // FINISH Record BUTTON
                Button(
                    onClick = { viewModel.stopRecordingFlow() },
                    enabled = isRecording,
                    shape = RoundedCornerShape(100.dp), // Dynamic stop tracking pill
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFBA1A1A), // Pure high contrast alert deep red
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFFE7E0EC),
                        disabledContentColor = Color(0xFF94A3B8)
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Kết thúc thu"
                        )
                        Text(
                            text = "KẾT THÚC",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            // 6. REAL-TIME TELEMETRY PANEL (CLEAN WHITE & PURPLE SCIENTIFIC GRAPHIC PANEL ISOLATED FOR HIGH-FREQUENCY RECOMPOSITION SAFETY)
            RealTimeTelemetryPanel(telemetryFlow = viewModel.realTimeTelemetry)
        }
    }
}
}

@Composable
fun RealTimeTelemetryPanel(
    telemetryFlow: StateFlow<ImuDataSnapshot>
) {
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White // Elegant clean white background
        ),
        border = BorderStroke(1.2.dp, Color(0xFFE8DEF8)), // Beautiful soft light purple border
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth()
        ) {
            Text(
                text = "BỘ ĐO GIÁ TRỊ CẢM BIẾN REAL-TIME",
                style = MaterialTheme.typography.titleSmall,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF6750A4), // Active primary purple accent title
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Accelerometer (m/s²)
                SensorDisplayRow(
                    title = "Accelerometer (m/s²)",
                    titleColor = Color(0xFF6750A4), // Modern purple label
                    x = telemetry.ax,
                    y = telemetry.ay,
                    z = telemetry.az
                )

                HorizontalDivider(
                    color = Color(0xFFE8DEF8), // Soft lavender divider
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // 2. Gyroscope (rad/s)
                SensorDisplayRow(
                    title = "Gyroscope (rad/s)",
                    titleColor = Color(0xFF745B8B), // Vibrant orchid/purple label
                    x = telemetry.gx,
                    y = telemetry.gy,
                    z = telemetry.gz
                )

                HorizontalDivider(
                    color = Color(0xFFE8DEF8), // Soft lavender divider
                    thickness = 1.dp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // 3. Magnetometer (μT)
                SensorDisplayRow(
                    title = "Magnetometer (μT)",
                    titleColor = Color(0xFF53457A), // Deep royal purple/indigo label
                    x = telemetry.mx,
                    y = telemetry.my,
                    z = telemetry.mz
                )
            }
        }
    }
}

@Composable
fun SensorDisplayRow(
    title: String,
    titleColor: Color,
    x: Float,
    y: Float,
    z: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = titleColor,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SensorAxisText(label = "X", value = x, modifier = Modifier.weight(1f))
            SensorAxisText(label = "Y", value = y, modifier = Modifier.weight(1f))
            SensorAxisText(label = "Z", value = z, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun SensorAxisText(
    label: String,
    value: Float,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Text(
            text = "$label: ",
            fontSize = 15.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF65558F) // Elegant Slate-Purple Label
        )
        Text(
            text = String.format(java.util.Locale.US, "%+.4f", value),
            fontSize = 15.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF21005D) // Deep Majestic Midnight Purple for high legibility
        )
    }
}


@Composable
fun ImuDropdown(
    label: String,
    selectedValue: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color(0xFF49454F) else Color(0xFF94A3B8),
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (enabled) Color.White else Color(0xFFE7E0EC).copy(alpha = 0.5f)
                )
                .border(
                    width = 1.dp,
                    color = if (enabled) Color(0xFFCAC4D0) else Color(0xFFE7E0EC),
                    shape = RoundedCornerShape(16.dp)
                )
                .clickable(enabled = enabled) { expanded = true }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = selectedValue,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) Color(0xFF1D1B20) else Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Dropdown Trigger",
                    tint = if (enabled) Color(0xFF6750A4) else Color(0xFF94A3B8)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .background(Color.White)
                    .border(1.dp, Color(0xFFCAC4D0), RoundedCornerShape(16.dp))
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                color = Color(0xFF1D1B20),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        onClick = {
                            onValueChange(option)
                            expanded = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                    )
                }
            }
        }
    }
}
