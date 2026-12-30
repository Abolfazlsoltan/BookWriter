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
            primary = Color(0xFF147D70),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD8F0EA),
            onPrimaryContainer = Color(0xFF123D39),
            secondary = Color(0xFF526C86),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE3EBF3),
            onSecondaryContainer = Color(0xFF263B50),
            tertiary = Color(0xFFB77A35),
            onTertiary = Color.White,
            background = Color(0xFFF3F6F5),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE9EFED),
            onBackground = Color(0xFF1E2B2A),
            onSurface = Color(0xFF1E2B2A),
            onSurfaceVariant = Color(0xFF64716F),
            outline = Color(0xFFD3DEDA),
            error = Color(0xFFB3444B)
        ),
        content = content
    )
}
