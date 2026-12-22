package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Egg
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AisleCategory
import com.example.data.FamilyPortionTarget
import com.example.ui.theme.AisleBakery
import com.example.ui.theme.AisleDairy
import com.example.ui.theme.AisleFrozen
import com.example.ui.theme.AislePantry
import com.example.ui.theme.AisleProduce
import com.example.ui.theme.AisleProtein

fun AisleCategory.accentColor(): Color = when (this) {
    AisleCategory.PRODUCE -> AisleProduce
    AisleCategory.DAIRY -> AisleDairy
    AisleCategory.PROTEIN -> AisleProtein
    AisleCategory.PANTRY -> AislePantry
    AisleCategory.BAKERY -> AisleBakery
    AisleCategory.FROZEN -> AisleFrozen
}

fun AisleCategory.icon(): ImageVector = when (this) {
    AisleCategory.PRODUCE -> Icons.Rounded.Eco
    AisleCategory.DAIRY -> Icons.Rounded.Egg
    AisleCategory.PROTEIN -> Icons.Rounded.SetMeal
    AisleCategory.PANTRY -> Icons.Rounded.Inventory2
    AisleCategory.BAKERY -> Icons.Rounded.BakeryDining
    AisleCategory.FROZEN -> Icons.Rounded.AcUnit
}

@Composable
fun PortionTogglePill(
    current: FamilyPortionTarget,
    onToggle: (FamilyPortionTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("portion_toggle_pill"),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .clickable {
                    val next = if (current == FamilyPortionTarget.FAMILY_3_5) {
                        FamilyPortionTarget.FAMILY_4
                    } else {
                        FamilyPortionTarget.FAMILY_3_5
                    }
                    onToggle(next)
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Groups,
                contentDescription = "Gezinsporties aanpassen",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = current.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun PrepTimeBadge(
    minutes: Int,
    isQuick: Boolean,
    modifier: Modifier = Modifier
) {
    val container = if (isQuick) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val content = if (isQuick) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(content)
            )
            Text(
                text = "$minutes min",
                style = MaterialTheme.typography.labelSmall,
                color = content,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun AisleBadgeDot(
    category: AisleCategory,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(category.accentColor())
    )
}

@Composable
fun BottomNavSpacer() {
    Spacer(modifier = Modifier.height(24.dp))
}
