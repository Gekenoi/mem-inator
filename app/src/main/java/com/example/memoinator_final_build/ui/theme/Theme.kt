package com.example.memoinator_final_build.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LabColors = darkColorScheme(primary = Color(0xFFB992FF), onPrimary = Color.White,
    primaryContainer = Color(0xFF7736DC), secondary = Color(0xFF64E7F5),
    background = Color(0xFF140C24), surface = Color(0xFF231338), surfaceVariant = Color(0xFF332049),
    outline = Color(0xFF684783), onBackground = Color(0xFFFFF9FF), onSurface = Color(0xFFFFF9FF))
@Composable
fun LabTheme(dark: Boolean = true, content: @Composable () -> Unit) = MaterialTheme(colorScheme = if (dark) LabColors else lightColorScheme(primaryContainer = Color(0xFF7944C7), secondary = Color(0xFF006673)),
    typography = Typography, shapes = Shapes(medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp)), content = content)


