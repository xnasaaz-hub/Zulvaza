package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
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
import com.example.R
import com.example.data.model.ProductItem
import com.example.data.model.ProductStatus
import com.example.data.model.SellerVerification
import com.example.data.model.VerificationStatus
import com.example.ui.components.ProductStatusBadge
import com.example.ui.components.ShimmerBox
import com.example.ui.components.SignedRemoteImage
import com.example.ui.components.ZulvazaPillFieldShape
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberSoft
import com.example.ui.theme.ZulvazaNavy
import com.example.util.Formatters

private val DashboardHairlineBorder = Color(0xFFE5E7EB)
private val DashboardOrangePrimary = Color(0xFFFF5500)
private val DashboardOrangeLink = Color(0xFFD9480F)
private val DashboardHeadingDark = Color(0xFF1F2937)
private val DashboardMutedText = Color(0xFF6B7280)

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
    onOpenSettings: () -> Unit = {}
) {
    val totalProducts = products.size
    val approvedCount = products.count { it.status == ProductStatus.APPROVED }
    val pendingCount = products.count { it.status == ProductStatus.PENDING }
    val lowStockProducts = products.filter { it.stock <= 5 }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Daraz Seller Center style 4-tile Seller Tools Bar
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, DashboardHairlineBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)) {
                        Text(
                            text = "Seller Tools",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = DashboardHeadingDark,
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
                                accent = DashboardOrangePrimary,
                                onClick = onAddProduct,
                                modifier = Modifier.weight(1f)
                            )
                            SellerQuickToolItem(
                                label = "Products",
                                icon = Icons.Default.ShoppingBag,
                                accent = ZulvazaNavy,
                                onClick = onOpenProducts,
                                modifier = Modifier.weight(1f)
                            )
                            SellerQuickToolItem(
                                label = "My Store",
                                icon = Icons.Default.Storefront,
                                accent = AccentTeal,
                                onClick = onOpenStore,
                                modifier = Modifier.weight(1f)
                            )
                            SellerQuickToolItem(
                                label = if (verification.status == VerificationStatus.APPROVED) "Settings" else "Verify KYC",
                                icon = if (verification.status == VerificationStatus.APPROVED) Icons.Default.Settings else Icons.Default.VerifiedUser,
                                accent = if (verification.status == VerificationStatus.APPROVED) DashboardMutedText else WarningAmber,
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
                    Surface(
                        color = WarningAmberSoft,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verification_pending_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.HourglassTop, contentDescription = null, tint = WarningAmber)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Verification Under Review",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF78350F),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Our KYC team is reviewing your CNIC & store details. You can continue drafting products.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF92400E)
                                )
                            }
                        }
                    }
                }
            } else if (verification.status == VerificationStatus.REJECTED || verification.status == VerificationStatus.SUSPENDED) {
                item {
                    Surface(
                        color = ErrorRedSoft,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Error, contentDescription = null, tint = ErrorRed)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (verification.status == VerificationStatus.REJECTED) "Verification Rejected" else "Verification Suspended",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ErrorRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!verification.reason.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(verification.reason, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                            }
                            if (verification.status == VerificationStatus.REJECTED) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = onFixVerification,
                                    shape = ZulvazaPillFieldShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = DashboardOrangePrimary),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Update & Resubmit KYC", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Store Overview Header + 2x2 Bento KPI Grid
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
                        color = DashboardHeadingDark
                    )
                    TextButton(
                        onClick = onOpenProducts,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Manage Catalog", color = DashboardOrangeLink, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (isDataLoading && products.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ShimmerBox(modifier = Modifier.weight(1f).height(94.dp), shape = RoundedCornerShape(22.dp))
                            ShimmerBox(modifier = Modifier.weight(1f).height(94.dp), shape = RoundedCornerShape(22.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ShimmerBox(modifier = Modifier.weight(1f).height(94.dp), shape = RoundedCornerShape(22.dp))
                            ShimmerBox(modifier = Modifier.weight(1f).height(94.dp), shape = RoundedCornerShape(22.dp))
                        }
                    }
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatKpiCard(
                                label = "All Products",
                                value = totalProducts.toString(),
                                icon = Icons.Default.ShoppingBag,
                                accent = ZulvazaNavy,
                                onClick = onOpenProducts,
                                modifier = Modifier.weight(1f)
                            )
                            StatKpiCard(
                                label = "Live Listings",
                                value = approvedCount.toString(),
                                icon = Icons.Default.CheckCircle,
                                accent = SuccessGreen,
                                onClick = onOpenProducts,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatKpiCard(
                                label = "Pending Review",
                                value = pendingCount.toString(),
                                icon = Icons.Default.HourglassTop,
                                accent = WarningAmber,
                                onClick = onOpenProducts,
                                modifier = Modifier.weight(1f)
                            )
                            StatKpiCard(
                                label = "Low Stock (≤5)",
                                value = lowStockProducts.size.toString(),
                                icon = Icons.Default.Inventory2,
                                accent = if (lowStockProducts.isNotEmpty()) ErrorRed else AccentTeal,
                                onClick = onOpenProducts,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Low-Stock Quick Restock Strip
            if (lowStockProducts.isNotEmpty()) {
                item {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = WarningAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Low Stock Alerts",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DashboardHeadingDark
                                )
                            }
                            TextButton(
                                onClick = onOpenProducts,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Restock All", color = DashboardOrangeLink, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            lowStockProducts.take(6).forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .width(228.dp)
                                        .clickable { onOpenProductDetail(item) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = DashboardHeadingDark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${item.stock} left in stock",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ErrorRed,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = DashboardOrangePrimary.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onQuickRestock(item, 5) }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "+5",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = DashboardOrangeLink,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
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
                        color = DashboardHeadingDark
                    )
                    if (products.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenProducts,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("See All", color = DashboardOrangeLink, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (products.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, DashboardHairlineBorder),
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
                                color = DashboardHeadingDark,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Upload 2+ crisp photos, a showcase video, and set your PKR price.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DashboardMutedText,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onAddProduct,
                                shape = ZulvazaPillFieldShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = DashboardOrangePrimary,
                                    contentColor = Color.White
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
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, DashboardHairlineBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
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
                                    color = DashboardHeadingDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = Formatters.formatPkr(product.price),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = DashboardOrangeLink
                                )
                                Text(
                                    text = "Stock: ${product.stock}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DashboardMutedText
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
            shape = CircleShape,
            color = accent.copy(alpha = 0.12f),
            modifier = Modifier.size(46.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = DashboardHeadingDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, DashboardHairlineBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.12f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = DashboardHeadingDark
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = DashboardMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF9CA3AF),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
