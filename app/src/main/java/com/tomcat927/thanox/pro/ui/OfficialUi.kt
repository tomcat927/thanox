package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 官方 Thanox 配色（module_common theme/Colors.kt）与通用 UI 原子件（顶栏/卡片/开关条/列表项）。
 * 浅色：primary #4D5C92 / primaryContainer #DCE1FF / bg #F5F5F5（Theme.kt 覆盖值）/ card #EAFFFFFF；
 * 深色：primary #B6C4FF / bg #121318 / card #72555555。
 */
object OxColors {
    /** 由 MainActivity 在组合根节点写入当前系统/模式是否深色（避免在非 @Composable getter 中调用 @Composable API）。 */
    var systemDark: Boolean = false

    val isDark: Boolean
        get() = when (ThemeMode.mode) {
            "dark" -> true
            "light" -> false
            else -> systemDark
        }

    val background: Color get() = if (isDark) Color(0xFF121318) else Color(0xFFF5F5F5)
    val surface: Color get() = background
    val onSurface: Color get() = if (isDark) Color(0xFFE3E1E9) else Color(0xFF1A1B21)
    val onSurfaceVariant: Color get() = if (isDark) Color(0xFFC6C5D0) else Color(0xFF45464F)
    val primary: Color get() = if (isDark) Color(0xFFB6C4FF) else Color(0xFF4D5C92)
    val onPrimary: Color get() = if (isDark) Color(0xFF1E2D61) else Color(0xFFFFFFFF)
    val primaryContainer: Color get() = if (isDark) Color(0xFF354479) else Color(0xFFDCE1FF)
    val onPrimaryContainer: Color get() = if (isDark) Color(0xFFDCE1FF) else Color(0xFF354479)
    val secondary: Color get() = if (isDark) Color(0xFFC2C5DD) else Color(0xFF595D72)
    val secondaryContainer: Color get() = if (isDark) Color(0xFF424659) else Color(0xFFDEE1F9)
    val onSecondaryContainer: Color get() = if (isDark) Color(0xFFDEE1F9) else Color(0xFF424659)
    val tertiary: Color get() = if (isDark) Color(0xFFE3BADA) else Color(0xFF75546F)
    val tracking: Color get() = if (isDark) Color(0xFF4A4D63) else Color(0xFFDCE1FF)
    val error: Color get() = if (isDark) Color(0xFFFFB4AB) else Color(0xFFBA1A1A)
    val surfaceVariant: Color get() = if (isDark) Color(0xFF45464F) else Color(0xFFE2E1EC)
    val surfaceContainer: Color get() = if (isDark) Color(0xFF1E1F25) else Color(0xFFEDEEF0)
    /** 官方 CardDefaults.cardBgColor 浅色 0xEAFFFFFF 叠在 #F5F5F5 上实测 #FEFEFE；深色 0x72555555 叠在 #121318 上约 #303133。 */
    val cardBg: Color get() = if (isDark) Color(0xFF303133) else Color(0xFFFEFEFE)
    /** 官方 themedTextColor 浅色 = 颜色 HSV 明度 *0.27 后的深色；用于分组标题与磁贴标签。 */
    val sectionTitle: Color get() = if (isDark) Color(0xFFE3E1E9) else Color(0xFF151927)
}

/** 官方 Theme.kt 浅色 ColorScheme（Colors.kt *Light 值）。 */
fun oxLightColorScheme() = lightColorScheme(
    primary = Color(0xFF4D5C92),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE1FF),
    onPrimaryContainer = Color(0xFF354479),
    secondary = Color(0xFF595D72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDEE1F9),
    onSecondaryContainer = Color(0xFF424659),
    tertiary = Color(0xFF75546F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD7F5),
    onTertiaryContainer = Color(0xFF5B3D57),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF1A1B21),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF1A1B21),
    surfaceVariant = Color(0xFFE2E1EC),
    onSurfaceVariant = Color(0xFF45464F),
    outline = Color(0xFF767680),
    outlineVariant = Color(0xFFC6C5D0),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2F3036),
    inverseOnSurface = Color(0xFFF1F0F7),
    inversePrimary = Color(0xFFB6C4FF),
    surfaceDim = Color(0xFFDAD9E0),
    surfaceBright = Color(0xFFFAF8FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F3FA),
    surfaceContainer = Color(0xFFEFEDF4),
    surfaceContainerHigh = Color(0xFFE9E7EF),
    surfaceContainerHighest = Color(0xFFE3E1E9)
)

/** 官方 Theme.kt 深色 ColorScheme（Colors.kt *Dark 值）。 */
fun oxDarkColorScheme() = darkColorScheme(
    primary = Color(0xFFB6C4FF),
    onPrimary = Color(0xFF1E2D61),
    primaryContainer = Color(0xFF354479),
    onPrimaryContainer = Color(0xFFDCE1FF),
    secondary = Color(0xFFC2C5DD),
    onSecondary = Color(0xFF2B3042),
    secondaryContainer = Color(0xFF424659),
    onSecondaryContainer = Color(0xFFDEE1F9),
    tertiary = Color(0xFFE3BADA),
    onTertiary = Color(0xFF43273F),
    tertiaryContainer = Color(0xFF5B3D57),
    onTertiaryContainer = Color(0xFFFFD7F5),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF121318),
    onBackground = Color(0xFFE3E1E9),
    surface = Color(0xFF121318),
    onSurface = Color(0xFFE3E1E9),
    surfaceVariant = Color(0xFF45464F),
    onSurfaceVariant = Color(0xFFC6C5D0),
    outline = Color(0xFF90909A),
    outlineVariant = Color(0xFF45464F),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE3E1E9),
    inverseOnSurface = Color(0xFF2F3036),
    inversePrimary = Color(0xFF4D5C92),
    surfaceDim = Color(0xFF121318),
    surfaceBright = Color(0xFF38393F),
    surfaceContainerLowest = Color(0xFF0D0E13),
    surfaceContainerLow = Color(0xFF1A1B21),
    surfaceContainer = Color(0xFF1E1F25),
    surfaceContainerHigh = Color(0xFF292A2F),
    surfaceContainerHighest = Color(0xFF34343A)
)

/** 官方 ThanoxCard（22dp 圆角 + cardBg）。tonal=true 用于设置页/列表页的浅灰容器。 */
@Composable
fun OxCard(tonal: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = if (tonal) OxColors.surfaceContainer else OxColors.cardBg)
    if (onClick != null) {
        Card(
            modifier = Modifier.fillMaxWidth().clickable { onClick() },
            shape = RoundedCornerShape(20.dp),
            colors = colors
        ) { content() }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = colors
        ) { content() }
    }
}

/** 官方 LargeTopAppBarX 布局：第一行 左导航(菜单) 右动作；第二行 26sp 大标题左 16dp。 */
@Composable
fun OxLargeTopBar(
    title: String,
    onNav: () -> Unit,
    onAction: (() -> Unit)? = null,
    actionIcon: ImageVector = Icons.Filled.Refresh
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable { onNav() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.FormatListBulleted, contentDescription = "菜单",
                    tint = OxColors.onSurface, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.weight(1f))
            if (onAction != null) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).clickable { onAction() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(actionIcon, contentDescription = "重启",
                        tint = OxColors.onSurfaceVariant, modifier = Modifier.size(24.dp))
                }
            }
        }
        Text(
            title,
            fontSize = 28.sp,
            color = OxColors.onSurface,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)
        )
    }
}

/** 官方 AioAppList 大标题顶栏：第一行 左返回箭头 + 右侧动作图标；第二行 headlineLarge(32sp) 大标题左 16dp。 */
@Composable
fun OxLargeTopBarBack(title: String, onBack: () -> Unit, actions: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back",
                    tint = OxColors.onSurface, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.weight(1f))
            actions()
        }
        Text(
            title,
            fontSize = 32.sp,
            color = OxColors.onSurface,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)
        )
    }
}

/** 官方中等顶栏：返回箭头 + 21sp 标题 + 右侧动作。 */
@Composable
fun OxMediumTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp, end = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Text("←", fontSize = 24.sp, color = OxColors.onSurface)
        }
        Text(
            title,
            fontSize = 21.sp,
            color = OxColors.onSurface,
            modifier = Modifier.weight(1f).padding(start = 4.dp, end = 8.dp),
            maxLines = 1
        )
        actions()
    }
}

/** 圆角 44dp 图标按钮（顶栏动作 / 搜索切换）。 */
@Composable
fun OxTopIconButton(icon: ImageVector, description: String? = null, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = OxColors.onSurfaceVariant, modifier = Modifier.size(22.dp))
    }
}

/**
 * 官方 SwitchBar：胶囊 32dp 圆角、min 64dp 高、整条可点、18sp W500 标题 + 右侧 Switch。
 * onInfo 非空时在标题右侧显示官方 ⓘ（点击弹功能说明，不触发开关）。
 */
@Composable
fun OxSwitchBar(
    title: String,
    isChecked: Boolean,
    onCheckChange: (Boolean) -> Unit,
    onInfo: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(OxColors.surfaceContainer)
            .clickable { onCheckChange(!isChecked) }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = OxColors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onInfo != null) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).clickable { onInfo() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = "Info",
                        tint = OxColors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Box(Modifier.padding(end = 4.dp)) {
            Switch(
                checked = isChecked,
                onCheckedChange = { onCheckChange(it) }
            )
        }
    }
}

/** 设置页分组标题：14sp primary W500 左 16dp。 */
@Composable
fun OxSectionHeader(title: String) {
    Text(
        title,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = OxColors.primary,
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 8.dp)
    )
}

/** 官方 ListItem 行：图标 + 16dp 间距 + 标题（+ 副文），右侧可放 Switch/文字。 */
@Composable
fun OxListItem(
    icon: ImageVector?,
    title: String,
    summary: String = "",
    enabled: Boolean = true,
    fade: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit
) {
    val rowMod = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
    val mod = if (onClick != null) rowMod.clickable { onClick() } else rowMod
    Row(mod, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null,
                    tint = if (fade || !enabled) OxColors.onSurfaceVariant else OxColors.primary,
                    modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.size(16.dp))
        }
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                title,
                fontSize = 16.sp,
                color = if (fade) OxColors.onSurfaceVariant else OxColors.onSurface,
                maxLines = 2
            )
            if (summary.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    summary,
                    fontSize = 12.sp,
                    color = OxColors.onSurfaceVariant,
                    maxLines = 6,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        trailing()
    }
}

/** 过滤胶囊（官方 FilterDropDown 的简化实现）：选中态 primaryContainer 底 + onPrimaryContainer 字。 */
@Composable
fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(16.dp))
            .background(if (selected) OxColors.primaryContainer else OxColors.surfaceContainer)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) OxColors.onPrimaryContainer else OxColors.onSurfaceVariant
        )
    }
}

/** 行间细分隔线（用一条 1dp 背景色空隙模拟官方 Card 内 divider）。 */
@Composable
fun OxDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(OxColors.background))
}
