package com.zulvaza.sellercenter.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import com.zulvaza.sellercenter.ui.icons.DeleteOutline
import com.zulvaza.sellercenter.ui.icons.Devices
import com.zulvaza.sellercenter.ui.icons.ErrorOutline
import com.zulvaza.sellercenter.ui.icons.HourglassTop
import androidx.compose.material.icons.filled.Notifications
import com.zulvaza.sellercenter.ui.icons.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
import com.zulvaza.sellercenter.ui.icons.ShoppingBag
import com.zulvaza.sellercenter.ui.icons.SystemUpdate
import com.zulvaza.sellercenter.ui.icons.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zulvaza.sellercenter.data.model.NotificationEventKey
import com.zulvaza.sellercenter.data.model.SellerNotificationItem
import com.zulvaza.sellercenter.ui.components.SignedRemoteImage
import com.zulvaza.sellercenter.ui.theme.ErrorRed
import com.zulvaza.sellercenter.ui.theme.ErrorRedLight
import com.zulvaza.sellercenter.ui.theme.ErrorRedSoft
import com.zulvaza.sellercenter.ui.theme.SuccessGreen
import com.zulvaza.sellercenter.ui.theme.SuccessGreenLight
import com.zulvaza.sellercenter.ui.theme.WarningAmber
import com.zulvaza.sellercenter.ui.theme.WarningAmberLight
import com.zulvaza.sellercenter.ui.theme.statusForeground
import com.zulvaza.sellercenter.ui.theme.statusSoftContainer
import com.zulvaza.sellercenter.util.Formatters

@Composable
fun NotificationsScreen(
    notifications: List<SellerNotificationItem>,
    isLoading: Boolean,
    isActionBusy: Boolean = false,
    errorMessage: String?,
    systemNotificationsReady: Boolean = true,
    onEnableSystemNotifications: () -> Unit = {},
    onRefresh: () -> Unit,
    onMarkRead: (List<String>) -> Unit = {},
    onMarkAllRead: () -> Unit = {},
    onDeleteNotifications: (List<String>) -> Unit = {},
    onClearAll: () -> Unit = {},
    onNotificationClick: (SellerNotificationItem) -> Unit,
    onBack: () -> Unit
) {
    var selectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }

    val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
    val validIds = remember(notifications) { notifications.map { it.id }.toSet() }
    LaunchedEffect(validIds) {
        selectedIds = selectedIds.intersect(validIds)
        if (validIds.isEmpty()) selectMode = false
    }

    BackHandler {
        if (selectMode) {
            selectMode = false
            selectedIds = emptySet()
        } else {
            onBack()
        }
    }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text("Clear all notifications?") },
            text = {
                Text("This removes all notifications from your inbox. This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearAllConfirm = false
                        onClearAll()
                        selectMode = false
                        selectedIds = emptySet()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ErrorRed,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("notifications_clear_all_confirm_button")
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearAllConfirm = false },
                    modifier = Modifier.testTag("notifications_clear_all_cancel_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = {
                                if (selectMode) {
                                    selectMode = false
                                    selectedIds = emptySet()
                                } else {
                                    onBack()
                                }
                            },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("notifications_back_button")
                        ) {
                            Icon(
                                imageVector = if (selectMode) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (selectMode) "Cancel selection" else "Back"
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (selectMode) "${selectedIds.size} selected" else "Notifications",
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!selectMode) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onRefresh,
                                enabled = !isLoading && !isActionBusy,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("notifications_refresh_button")
                            ) {
                                if (isLoading || isActionBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Refresh notifications",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Box {
                                IconButton(
                                    onClick = { showTopMenu = true },
                                    enabled = notifications.isNotEmpty() && !isActionBusy,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("notifications_overflow_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Notification actions",
                                        tint = if (notifications.isNotEmpty()) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                        }
                                    )
                                }
                                DropdownMenu(
                                    expanded = showTopMenu,
                                    onDismissRequest = { showTopMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Mark all as read") },
                                        enabled = unreadCount > 0 && !isActionBusy,
                                        leadingIcon = {
                                            Icon(Icons.Default.Check, contentDescription = null)
                                        },
                                        onClick = {
                                            showTopMenu = false
                                            onMarkAllRead()
                                        },
                                        modifier = Modifier.testTag("notifications_mark_all_read_menu")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Select") },
                                        enabled = notifications.isNotEmpty() && !isActionBusy,
                                        leadingIcon = {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                                        },
                                        onClick = {
                                            showTopMenu = false
                                            selectMode = true
                                            selectedIds = emptySet()
                                        },
                                        modifier = Modifier.testTag("notifications_select_mode_menu")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Clear all", color = ErrorRed) },
                                        enabled = notifications.isNotEmpty() && !isActionBusy,
                                        leadingIcon = {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = ErrorRed)
                                        },
                                        onClick = {
                                            showTopMenu = false
                                            showClearAllConfirm = true
                                        },
                                        modifier = Modifier.testTag("notifications_clear_all_menu")
                                    )
                                }
                            }
                        }
                    } else {
                        TextButton(
                            onClick = {
                                selectedIds = if (selectedIds.size == notifications.size) {
                                    emptySet()
                                } else {
                                    notifications.map { it.id }.toSet()
                                }
                            },
                            enabled = !isActionBusy,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("notifications_select_all_toggle")
                        ) {
                            Text(
                                text = if (selectedIds.size == notifications.size) "None" else "All",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (selectMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                val ids = selectedIds.toList()
                                onMarkRead(ids)
                                selectMode = false
                                selectedIds = emptySet()
                            },
                            enabled = selectedIds.isNotEmpty() && !isActionBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("notifications_bulk_read_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mark read", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val ids = selectedIds.toList()
                                onDeleteNotifications(ids)
                                selectMode = false
                                selectedIds = emptySet()
                            },
                            enabled = selectedIds.isNotEmpty() && !isActionBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ErrorRed,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("notifications_bulk_delete_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete", maxLines = 1)
                        }
                    }
                } else if (notifications.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (unreadCount > 0) "$unreadCount unread" else "All caught up",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = onMarkAllRead,
                                enabled = unreadCount > 0 && !isActionBusy,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("notifications_quick_mark_all_read")
                            ) {
                                Text("Mark all read", maxLines = 1)
                            }
                            TextButton(
                                onClick = { showClearAllConfirm = true },
                                enabled = notifications.isNotEmpty() && !isActionBusy,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("notifications_quick_clear_all")
                            ) {
                                Text(
                                    "Clear all",
                                    color = if (notifications.isNotEmpty() && !isActionBusy) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                isLoading && notifications.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Loading notifications...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                !errorMessage.isNullOrBlank() && notifications.isEmpty() -> {
                    val errFg = statusForeground(ErrorRed, ErrorRedLight)
                    Column(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, errFg.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Notification load error",
                                    tint = errFg,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Unable to load notifications",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = errFg
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = onRefresh,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("notifications_retry_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }

                notifications.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            modifier = Modifier.size(76.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsNone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No notifications yet",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Updates for verification reviews, product approvals, new device logins, and app releases will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (!systemNotificationsReady) {
                            Spacer(modifier = Modifier.height(18.dp))
                            SystemNotificationsDisabledBanner(onEnableClick = onEnableSystemNotifications)
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!systemNotificationsReady) {
                            item {
                                SystemNotificationsDisabledBanner(onEnableClick = onEnableSystemNotifications)
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            item {
                                val errFg = statusForeground(ErrorRed, ErrorRedLight)
                                Surface(
                                    color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, errFg.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.ErrorOutline,
                                            contentDescription = null,
                                            tint = errFg,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = errorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = errFg,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = onRefresh,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                        ) {
                                            Text("Retry", color = errFg)
                                        }
                                    }
                                }
                            }
                        }

                        items(notifications, key = { it.id }) { item ->
                            val isSelected = selectedIds.contains(item.id)
                            NotificationItemCard(
                                item = item,
                                selectMode = selectMode,
                                isSelected = isSelected,
                                actionsEnabled = !isActionBusy,
                                onToggleSelect = {
                                    selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                },
                                onMarkReadSingle = { onMarkRead(listOf(item.id)) },
                                onDeleteSingle = { onDeleteNotifications(listOf(item.id)) },
                                onClick = {
                                    if (selectMode) {
                                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                    } else {
                                        onNotificationClick(item)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationItemCard(
    item: SellerNotificationItem,
    selectMode: Boolean = false,
    isSelected: Boolean = false,
    actionsEnabled: Boolean = true,
    onToggleSelect: () -> Unit = {},
    onMarkReadSingle: () -> Unit = {},
    onDeleteSingle: () -> Unit = {},
    onClick: () -> Unit
) {
    var showItemMenu by remember { mutableStateOf(false) }
    val warnFg = statusForeground(WarningAmber, WarningAmberLight)
    val okFg = statusForeground(SuccessGreen, SuccessGreenLight)
    val errFg = statusForeground(ErrorRed, ErrorRedLight)
    val (icon, iconTint) = when (item.eventKey) {
        NotificationEventKey.VERIFICATION_SUBMITTED -> Icons.Default.HourglassTop to warnFg
        NotificationEventKey.VERIFICATION_APPROVED -> Icons.Default.VerifiedUser to okFg
        NotificationEventKey.VERIFICATION_REJECTED,
        NotificationEventKey.VERIFICATION_SUSPENDED -> Icons.Default.Warning to errFg
        NotificationEventKey.PRODUCT_APPROVED -> Icons.Default.CheckCircle to okFg
        NotificationEventKey.PRODUCT_REJECTED,
        NotificationEventKey.PRODUCT_SUSPENDED -> Icons.Default.ShoppingBag to errFg
        NotificationEventKey.NEW_DEVICE_LOGIN -> Icons.Default.Devices to MaterialTheme.colorScheme.primary
        NotificationEventKey.APP_UPDATE_AVAILABLE -> Icons.Default.SystemUpdate to MaterialTheme.colorScheme.primary
        NotificationEventKey.GENERAL -> Icons.Default.Notifications to MaterialTheme.colorScheme.secondary
    }

    val safeImageUrl = item.imageUrl?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                !item.isRead -> MaterialTheme.colorScheme.surface
                else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
            }
        ),
        border = BorderStroke(
            width = if (isSelected || !item.isRead) 1.5.dp else 1.dp,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                !item.isRead -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("notification_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (selectMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    enabled = actionsEnabled,
                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = iconTint.copy(alpha = 0.14f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = item.heading,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.heading,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (item.isRead) FontWeight.SemiBold else FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!item.isRead) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!item.createdAt.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = Formatters.formatIsoTimestamp(item.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }

            if (!safeImageUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                SignedRemoteImage(
                    url = safeImageUrl,
                    contentDescription = "Notification product preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }

            if (!selectMode) {
                Box {
                    IconButton(
                        onClick = { showItemMenu = true },
                        enabled = actionsEnabled,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("notification_menu_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showItemMenu,
                        onDismissRequest = { showItemMenu = false }
                    ) {
                        if (!item.isRead) {
                            DropdownMenuItem(
                                text = { Text("Mark as read") },
                                leadingIcon = { Icon(Icons.Default.Check, contentDescription = null) },
                                onClick = {
                                    showItemMenu = false
                                    onMarkReadSingle()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Delete", color = ErrorRed) },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = ErrorRed) },
                            onClick = {
                                showItemMenu = false
                                onDeleteSingle()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemNotificationsDisabledBanner(
    onEnableClick: () -> Unit
) {
    val warnFg = statusForeground(WarningAmber, WarningAmberLight)
    Surface(
        color = warnFg.copy(alpha = 0.12f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, warnFg.copy(alpha = 0.40f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("system_notifications_disabled_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Phone notifications turned off",
                tint = warnFg,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Phone notifications are off",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Allow notifications so status-bar alerts appear outside Seller Center.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onEnableClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("enable_system_notifications_button")
            ) {
                Text("Enable", maxLines = 1)
            }
        }
    }
}
