package com.abolfazl.bookwriter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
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
        colorScheme = darkColorScheme(
            primary = Color(0xFFB8A7FF),
            onPrimary = Color(0xFF21164B),
            secondary = Color(0xFF68DCCB),
            tertiary = Color(0xFFFFC77A),
            background = Color(0xFF0B1020),
            surface = Color(0xFF151C30),
            surfaceVariant = Color(0xFF202943),
            onBackground = Color(0xFFF3F2FA),
            onSurface = Color(0xFFF3F2FA),
            onSurfaceVariant = Color(0xFFB7BED2),
            error = Color(0xFFFF777F)
        ),
        content = content
    )
}
