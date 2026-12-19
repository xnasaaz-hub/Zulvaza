package com.zulvaza.sellercenter.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import com.zulvaza.sellercenter.ui.icons.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import com.zulvaza.sellercenter.ui.icons.Error
import com.zulvaza.sellercenter.ui.icons.HourglassTop
import androidx.compose.material.icons.filled.Settings
import com.zulvaza.sellercenter.ui.icons.ShoppingBag
import com.zulvaza.sellercenter.ui.icons.Storefront
import com.zulvaza.sellercenter.ui.icons.SystemUpdate
import com.zulvaza.sellercenter.ui.icons.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulvaza.sellercenter.R
import com.zulvaza.sellercenter.data.model.ProductItem
import com.zulvaza.sellercenter.data.model.ProductStatus
import com.zulvaza.sellercenter.data.model.SellerVerification
import com.zulvaza.sellercenter.data.model.VerificationStatus
import com.zulvaza.sellercenter.ui.components.ProductStatusBadge
import com.zulvaza.sellercenter.ui.components.ShimmerBox
import com.zulvaza.sellercenter.ui.components.SignedRemoteImage
import com.zulvaza.sellercenter.ui.components.ZulvazaPillFieldShape
import com.zulvaza.sellercenter.ui.theme.ErrorRed
import com.zulvaza.sellercenter.ui.theme.ErrorRedLight
import com.zulvaza.sellercenter.ui.theme.ErrorRedSoft
import com.zulvaza.sellercenter.ui.theme.JetBrainsMonoFontFamily
import com.zulvaza.sellercenter.ui.theme.SuccessGreen
import com.zulvaza.sellercenter.ui.theme.SuccessGreenLight
import com.zulvaza.sellercenter.ui.theme.WarningAmber
import com.zulvaza.sellercenter.ui.theme.WarningAmberLight
import com.zulvaza.sellercenter.ui.theme.WarningAmberSoft
import com.zulvaza.sellercenter.ui.theme.statusForeground
import com.zulvaza.sellercenter.ui.theme.statusSoftContainer
import com.zulvaza.sellercenter.util.ApkUpdateUiState
import com.zulvaza.sellercenter.util.Formatters

// Dashboard uses MaterialTheme.colorScheme tokens so Dark Mode & Theme Presets apply live.

@Composable
fun DashboardScreen(
    verification: SellerVerification,
    products: List<ProductItem>,
    isDataLoading: Boolean,
    resolveProductImage: (String) -> String?,
    onAddProduct: () -> Unit,
    onOpenProducts: () -> Unit,
    onFixVerification: () -> Unit,
    onOpenProductDetail: (ProductItem) -> Unit,
    onQuickRestock: (ProductItem, Int) -> Unit,
    onOpenStore: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    updateState: ApkUpdateUiState = ApkUpdateUiState(),
    onOpenAppUpdates: () -> Unit = {}
) {
    val totalProducts = products.size
    val approvedCount = products.count { it.status == ProductStatus.APPROVED }
    val pendingCount = products.count { it.status == ProductStatus.PENDING }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Daraz Seller Center style 4-tile Seller Tools Bar
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp)) {
                        Text(
                            text = "Seller Tools",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            SellerQuickToolItem(
                                label = "Add Product",
                                icon = Icons.Default.AddCircleOutline,
                                accent = MaterialTheme.colorScheme.primary,
                                onClick = onAddProduct,
                                modifier = Modifier.weight(1f)
                            )
                            SellerQuickToolItem(
                                label = "Products",
                                icon = Icons.Default.ShoppingBag,
                                accent = MaterialTheme.colorScheme.secondary,
                                onClick = onOpenProducts,
                                modifier = Modifier.weight(1f)
                            )
                            SellerQuickToolItem(
                                label = "My Store",
                                icon = Icons.Default.Storefront,
                                accent = MaterialTheme.colorScheme.tertiary,
                                onClick = onOpenStore,
                                modifier = Modifier.weight(1f)
                            )
                            SellerQuickToolItem(
                                label = if (verification.status == VerificationStatus.APPROVED) "Settings" else "Verify KYC",
                                icon = if (verification.status == VerificationStatus.APPROVED) Icons.Default.Settings else Icons.Default.VerifiedUser,
                                accent = if (verification.status == VerificationStatus.APPROVED) MaterialTheme.colorScheme.onSurfaceVariant else statusForeground(WarningAmber, WarningAmberLight),
                                onClick = if (verification.status == VerificationStatus.APPROVED) onOpenSettings else onFixVerification,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Verification Alerts (pending / rejected / suspended)
            if (verification.status == VerificationStatus.PENDING) {
                item {
                    val warnFg = statusForeground(WarningAmber, WarningAmberLight)
                    Surface(
                        color = statusSoftContainer(WarningAmberLight, WarningAmberSoft),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, warnFg.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verification_pending_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.HourglassTop, contentDescription = null, tint = warnFg)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Verification Under Review",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = warnFg,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Our KYC team is reviewing your CNIC & store details. You can continue drafting products.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (verification.status == VerificationStatus.REJECTED || verification.status == VerificationStatus.SUSPENDED) {
                item {
                    val errFg = statusForeground(ErrorRed, ErrorRedLight)
                    Surface(
                        color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, errFg.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Error, contentDescription = null, tint = errFg)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (verification.status == VerificationStatus.REJECTED) "Verification Rejected" else "Verification Suspended",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = errFg,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!verification.reason.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(verification.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (verification.status == VerificationStatus.REJECTED) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = onFixVerification,
                                    shape = ZulvazaPillFieldShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Update & Resubmit KYC", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            val pendingRelease = updateState.release
            if (updateState.updateAvailable && pendingRelease != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenAppUpdates)
                            .testTag("dashboard_app_update_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.SystemUpdate,
                                        contentDescription = "App update available",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Update Available (v${pendingRelease.versionName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (pendingRelease.mandatory) {
                                        "Required release — tap to download and install safely."
                                    } else {
                                        "New Seller Center version is ready to download."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Store Overview Header + KPI Grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Store Overview",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = onOpenProducts,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Manage Products", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (isDataLoading && products.isEmpty()) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShimmerBox(modifier = Modifier.weight(1f).height(98.dp), shape = RoundedCornerShape(20.dp))
                        ShimmerBox(modifier = Modifier.weight(1f).height(98.dp), shape = RoundedCornerShape(20.dp))
                        ShimmerBox(modifier = Modifier.weight(1f).height(98.dp), shape = RoundedCornerShape(20.dp))
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatKpiCard(
                            label = "All Products",
                            value = totalProducts.toString(),
                            icon = Icons.Default.ShoppingBag,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onOpenProducts,
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiCard(
                            label = "Approved",
                            value = approvedCount.toString(),
                            icon = Icons.Default.CheckCircle,
                            accent = statusForeground(SuccessGreen, SuccessGreenLight),
                            onClick = onOpenProducts,
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiCard(
                            label = "Pending",
                            value = pendingCount.toString(),
                            icon = Icons.Default.HourglassTop,
                            accent = statusForeground(WarningAmber, WarningAmberLight),
                            onClick = onOpenProducts,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Recent Listings Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Listings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (products.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenProducts,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("See All", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (products.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_catalog_1795381797836),
                                contentDescription = "Empty product studio",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(148.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Ready to launch your first listing?",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Upload 2+ crisp photos, a showcase video, and set your PKR price.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onAddProduct,
                                shape = ZulvazaPillFieldShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                            ) {
                                Text(
                                    text = "Create First Product",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                items(products.take(4), key = { it.id }) { product ->
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenProductDetail(product) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SignedRemoteImage(
                                url = product.imagePaths.firstOrNull()?.let(resolveProductImage),
                                contentDescription = product.name,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = Formatters.formatPkr(product.price),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Stock: ${product.stock}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            ProductStatusBadge(status = product.status)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerQuickToolItem(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = accent.copy(alpha = 0.11f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.16f)),
            modifier = Modifier.size(50.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.13f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
