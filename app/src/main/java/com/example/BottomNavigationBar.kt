package com.example

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BottomNavigationBar(
    selectedTab: ScreenTab,
    onTabSelected: (ScreenTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val navItems = listOf(
        ScreenTab.HOME,
        ScreenTab.NEW_ENTRY,
        ScreenTab.DAILY,
        ScreenTab.MONTHLY,
        ScreenTab.AMOUNT_RECEIVED
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp)
            .height(84.dp)
            .testTag("bottom_nav_bar")
    ) {
        val paddedWidth = maxWidth
        val tabWidth = paddedWidth / 5

        val selectedIndex = navItems.indexOf(selectedTab).coerceAtLeast(0)
        val targetCenterX = tabWidth * selectedIndex + (tabWidth / 2)

        val animatedCenterX by animateDpAsState(
            targetValue = targetCenterX,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "nav_center_x"
        )

        val density = LocalDensity.current
        val navbarTop = 26.dp
        val navbarHeight = 58.dp
        val corner = 32.dp
        val dipWidth = 56.dp
        val dipDepth = 24.dp
        val activeCircleSize = 52.dp
        val activeCircleY = 24.dp

        val navbarTopPx = with(density) { navbarTop.toPx() }
        val navbarHeightPx = with(density) { navbarHeight.toPx() }
        val cornerPx = with(density) { corner.toPx() }
        val dipWidthPx = with(density) { dipWidth.toPx() }
        val dipDepthPx = with(density) { dipDepth.toPx() }
        val bottomPx = navbarTopPx + navbarHeightPx

        // Native Shadow paint
        val shadowPaint = remember(density) {
            android.graphics.Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.argb((0.90f * 255).toInt(), 11, 16, 32) // #0B1020 with 90% alpha
                setShadowLayer(
                    with(density) { 16.dp.toPx() },
                    0f,
                    with(density) { 8.dp.toPx() },
                    android.graphics.Color.argb(160, 0, 0, 0) // Rich dark drop shadow
                )
            }
        }

        // 1. Draw the custom Figma-style background path with curved dip of the active tab
        Canvas(modifier = Modifier.fillMaxSize()) {
            val animatedCenterXPx = with(density) { animatedCenterX.toPx() }
            val cx = animatedCenterXPx
            val w = dipWidthPx
            val d = dipDepthPx

            val path = Path().apply {
                moveTo(cornerPx, navbarTopPx)
                
                // Cradle curved dip
                lineTo(cx - w, navbarTopPx)
                cubicTo(
                    x1 = cx - w * 0.5f, y1 = navbarTopPx,
                    x2 = cx - w * 0.5f, y2 = navbarTopPx + d,
                    x3 = cx, y3 = navbarTopPx + d
                )
                cubicTo(
                    x1 = cx + w * 0.5f, y1 = navbarTopPx + d,
                    x2 = cx + w * 0.5f, y2 = navbarTopPx,
                    x3 = cx + w, y3 = navbarTopPx
                )
                
                lineTo(size.width - cornerPx, navbarTopPx)
                quadraticBezierTo(size.width, navbarTopPx, size.width, navbarTopPx + cornerPx)
                
                lineTo(size.width, bottomPx - cornerPx)
                quadraticBezierTo(size.width, bottomPx, size.width - cornerPx, bottomPx)
                
                lineTo(cornerPx, bottomPx)
                quadraticBezierTo(0f, bottomPx, 0f, bottomPx - cornerPx)
                
                lineTo(0f, navbarTopPx + cornerPx)
                quadraticBezierTo(0f, navbarTopPx, cornerPx, navbarTopPx)
                
                close()
            }

            // Solid Capsule & Native Depth Shadow
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawPath(path.asAndroidPath(), shadowPaint)
            }

            // Neon stroke outline along the shape
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF8B5CF6).copy(alpha = 0.5f), // Purple neon highlight
                        Color(0xFF6366F1).copy(alpha = 0.15f), // indigo
                        Color(0xFF8B5CF6).copy(alpha = 0.4f)
                    )
                ),
                style = Stroke(width = 1.25.dp.toPx())
            )
        }

        // 2. Neon glow and sliding active tab background
        Box(
            modifier = Modifier
                .offset(
                    x = animatedCenterX - (activeCircleSize / 2),
                    y = activeCircleY - (activeCircleSize / 2)
                )
                .size(activeCircleSize)
        ) {
            // Purple Neon Glow Aura
            Box(
                modifier = Modifier
                    .offset(x = (-8).dp, y = (-8).dp)
                    .size(activeCircleSize + 16.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFC084FC).copy(alpha = 0.45f), // bright purple neon glow
                                Color.Transparent
                            )
                        )
                    )
            )

            // Indigo-Purple Gradient Raised circle
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF8B5CF6),
                                Color(0xFF4F46E5)
                            )
                        )
                    )
            )
        }

        // 3. Static row of buttons covering the navigation bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = navbarTop)
                .height(navbarHeight),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            navItems.forEach { tab ->
                val isSelected = selectedTab == tab

                val animatedIconOffset by animateDpAsState(
                    targetValue = if (isSelected) (-31).dp else 0.dp,
                    animationSpec = spring(
                        dampingRatio = 0.8f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "icon_y_offset"
                )

                val animatedIconColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else Color.White.copy(alpha = 0.5f),
                    animationSpec = tween(300)
                )

                val animatedTextColor by animateColorAsState(
                    targetValue = if (isSelected) Color(0xFFC084FC) else Color.White.copy(alpha = 0.45f),
                    animationSpec = tween(350)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            onTabSelected(tab)
                        }
                        .testTag(tab.testTag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .offset(y = animatedIconOffset),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.title,
                            tint = animatedIconColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = tab.title,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = animatedTextColor
                    )
                }
            }
        }
    }
}
