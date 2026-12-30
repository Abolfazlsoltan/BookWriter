package com.abolfazl.bookwriter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BookWriterTheme { BookWriterApp(this) } }
    }
}

@Composable
fun BookWriterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF0F766E),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFCCFBF1),
            onPrimaryContainer = Color(0xFF134E4A),
            secondary = Color(0xFF5B6B73),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE8EEF0),
            onSecondaryContainer = Color(0xFF2A3438),
            tertiary = Color(0xFF9A6B3F),
            onTertiary = Color.White,
            background = Color(0xFFF7F6F3),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEEF4F2),
            onBackground = Color(0xFF1A1C1B),
            onSurface = Color(0xFF1A1C1B),
            onSurfaceVariant = Color(0xFF7A817E),
            outline = Color(0xFFE6E8E5),
            error = Color(0xFFB3444B)
        ),
        content = content
    )
}
