package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.sync.SyncStatus

@Composable
fun FirebaseSyncBanner(
    syncStatus: SyncStatus,
    onSyncNowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = when (syncStatus) {
                is SyncStatus.Synced -> Color(0xFFE8F5E9)
                is SyncStatus.Offline -> Color(0xFFFFF3E0)
                is SyncStatus.Syncing -> MaterialTheme.colorScheme.surfaceVariant
                is SyncStatus.Error -> Color(0xFFFFEBEE)
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("firebase_sync_banner_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Status Indicator Dot & Icon
                Box(contentAlignment = Alignment.Center) {
                    Surface(
                        shape = CircleShape,
                        color = when (syncStatus) {
                            is SyncStatus.Synced -> Color(0xFF2E7D32)
                            is SyncStatus.Offline -> Color(0xFFE65100)
                            is SyncStatus.Syncing -> MaterialTheme.colorScheme.primary
                            is SyncStatus.Error -> Color(0xFFC62828)
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (syncStatus) {
                                    is SyncStatus.Synced -> Icons.Default.CloudDone
                                    is SyncStatus.Offline -> Icons.Default.CloudOff
                                    is SyncStatus.Syncing -> Icons.Default.CloudQueue
                                    else -> Icons.Default.CloudQueue
                                },
                                contentDescription = "Firebase Sync",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = when (syncStatus) {
                                is SyncStatus.Synced -> "Firebase RTDB Synced"
                                is SyncStatus.Offline -> "Offline Mode (Room DB)"
                                is SyncStatus.Syncing -> "Syncing with Firebase..."
                                is SyncStatus.Error -> "Sync Alert"
                                else -> "Firebase Realtime DB"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = when (syncStatus) {
                                is SyncStatus.Synced -> Color(0xFF1B5E20)
                                is SyncStatus.Offline -> Color(0xFFE65100)
                                is SyncStatus.Error -> Color(0xFFB71C1C)
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }

                    Text(
                        text = when (syncStatus) {
                            is SyncStatus.Synced -> "Cloud backup active • ${syncStatus.count} logs safe"
                            is SyncStatus.Offline -> syncStatus.message
                            is SyncStatus.Syncing -> "Pushing local changes to RTDB..."
                            is SyncStatus.Error -> syncStatus.message
                            else -> "mylog-6c060-default-rtdb.asia-southeast1.firebasedatabase.app"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Sync Button or Loading Spinner
            if (syncStatus is SyncStatus.Syncing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("sync_loading_indicator"),
                    strokeWidth = 2.5.dp
                )
            } else {
                IconButton(
                    onClick = onSyncNowClick,
                    modifier = Modifier.testTag("btn_trigger_firebase_sync")
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = "Sync with Firebase",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
