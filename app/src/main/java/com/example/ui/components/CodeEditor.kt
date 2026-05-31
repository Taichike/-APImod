package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CodeEditorView(
    fileName: String,
    initialContent: String,
    onSave: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var contentText by remember(initialContent) { mutableStateOf(initialContent) }
    
    Card(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFFDFCF5), // Ivory Backdrop
            contentColor = Color(0xFF1B1C17) // Slate Dark
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFE2E3D8)) // Warm gray/olive border tint header shelf
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(Color(0xFF386A20), RoundedCornerShape(5.dp)) // Moss Green active dot
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = fileName,
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF1B1C17)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row {
                    IconButton(
                        onClick = { onSave(contentText) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Done,
                            contentDescription = "Save file",
                            tint = Color(0xFF386A20)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close editor",
                            tint = Color(0xFFB91C1C)
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFC0C1B5))

            // Text Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                // Number column mock
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(28.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        val linesCount = contentText.lines().size.coerceAtLeast(1)
                        for (i in 1..linesCount) {
                            Text(
                                text = "$i",
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = Color(0xFF919283) // Warm gray line numbers
                                ),
                                modifier = Modifier.height(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(Color(0xFFC0C1B5))
                    )
                    Spacer(modifier = Modifier.width(12.dp))

                    // Main Editor TextField
                    BasicTextField(
                        value = contentText,
                        onValueChange = { contentText = it },
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            color = Color(0xFF1B1C17), // Code high contrast black/dark-slate
                            lineHeight = 18.sp
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Default
                        )
                    )
                }
            }
            
            // Footer Info
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFE2E3D8))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "编码格式: UTF-8  |  大小: ${contentText.length} 字符",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF44483D)
                )
                Text(
                    text = "行数: ${contentText.lines().size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF44483D)
                )
            }
        }
    }
}
