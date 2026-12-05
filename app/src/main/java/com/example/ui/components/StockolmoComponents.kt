package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.Blue900
import com.example.ui.theme.Blue950
import com.example.ui.theme.BlueBorder
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.DeliveredBg
import com.example.ui.theme.DeliveredBorder
import com.example.ui.theme.DeliveredText
import com.example.ui.theme.InputBackground
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PaidAccent
import com.example.ui.theme.PaidBg
import com.example.ui.theme.PaidBorder
import com.example.ui.theme.PaidText
import com.example.ui.theme.PendingAccent
import com.example.ui.theme.PendingBg
import com.example.ui.theme.PendingBorder
import com.example.ui.theme.PendingText
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.Yellow400

@Composable
fun SorrentinosLogo(
    size: Dp,
    modifier: Modifier = Modifier,
    borderWidth: Dp = 1.5.dp,
    borderColor: Color = Yellow400,
    cornerRadius: Dp = 14.dp
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        color = Color(0xFF354560),
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Image(
            painter = painterResource(id = R.drawable.sorrentinos_logo),
            contentDescription = stringResource(id = R.string.logo_content_description),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .padding(2.dp)
                .clip(RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(4.dp)))
        )
    }
}

@Composable
fun GoldenPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = Yellow400,
            contentColor = Blue950,
            disabledContainerColor = Color(0xFFE2E8F0),
            disabledContentColor = Color(0xFF94A3B8)
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
        shape = RoundedCornerShape(14.dp),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp
        ),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (enabled) Blue950 else Color(0xFF94A3B8)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OrderIdChip(
    orderId: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = BlueSoftBg,
        border = BorderStroke(1.dp, BlueBorder)
    ) {
        Text(
            text = orderId,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = Blue900,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun OrderStatusPill(
    isPaid: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val bg = if (isPaid) PaidBg else PendingBg
    val border = if (isPaid) PaidBorder else PendingBorder
    val dotColor = if (isPaid) PaidAccent else PendingAccent
    val textColor = if (isPaid) PaidText else PendingText
    val label = if (isPaid) "PAGADO" else "PENDIENTE"

    Surface(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor
            )
        }
    }
}

@Composable
fun DeliveredCheckPill(
    isDelivered: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isDelivered) DeliveredBg else InputBackground
    val border = if (isDelivered) DeliveredBorder else BlueBorder
    val textColor = if (isDelivered) DeliveredText else TextSecondary

    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isDelivered) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (isDelivered) "Entregado" else "Marcar como entregado",
                tint = textColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Entregado",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isDelivered) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = textColor,
                maxLines = 1
            )
            if (isDelivered) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = DeliveredText,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
