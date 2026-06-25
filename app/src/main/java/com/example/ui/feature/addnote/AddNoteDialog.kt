package com.example.ui.feature.addnote

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.data.remote.Note
import com.example.data.remote.NoteCreateRequest
import com.example.data.remote.NoteUpdateRequest
import com.example.data.remote.Pot
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.LightText
import com.example.ui.theme.MutedText
import kotlin.math.abs

@Composable
fun AddNoteDialog(
    noteToEdit: Note? = null,
    availablePots: List<Pot> = emptyList(),
    onDismiss: () -> Unit,
    onSubmitAdd: ((NoteCreateRequest) -> Unit)? = null,
    onSubmitEdit: ((String, NoteUpdateRequest) -> Unit)? = null
) {
    BackHandler(onBack = onDismiss)

    var title by remember { mutableStateOf(noteToEdit?.title ?: "") }
    var content by remember { mutableStateOf(noteToEdit?.content ?: "") }
    var titleError by remember { mutableStateOf(false) }
    
    var pot by remember { mutableStateOf(availablePots.find { it.id == noteToEdit?.pot_id }?.name ?: "No Pot") }
    var selectedPotId by remember { mutableStateOf(noteToEdit?.pot_id) }
    var showPotDropdown by remember { mutableStateOf(false) }
    
    var tagInput by remember { mutableStateOf("") }
    
    // Parse JSON string into list if editing
    val initialTags = remember {
        noteToEdit?.getTagsList(kotlinx.serialization.json.Json { ignoreUnknownKeys = true }) ?: emptyList()
    }
    val addedTags = remember { mutableStateListOf<String>().apply { addAll(initialTags) } }
    var showManageTags by remember { mutableStateOf(false) }

    var isStar by remember { mutableStateOf(noteToEdit?.isStarred ?: false) }
    var isPin by remember { mutableStateOf(noteToEdit?.isPinned ?: false) }

    if (showManageTags) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showManageTags = false }
        ) {
            ManageTagsDialog(
                tags = addedTags,
                onRemove = { addedTags.remove(it) },
                onDismiss = { showManageTags = false }
            )
        }
    }

    val scale = remember { androidx.compose.animation.core.Animatable(0.9f) }
    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.tween(250)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .windowInsetsPadding(WindowInsets.systemBars)
            .windowInsetsPadding(WindowInsets.ime),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .scale(scale.value)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = {} // block clicks from falling through
                )
                .padding(16.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(1.dp, AmberAccent)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (noteToEdit != null) "EDIT PEARL 🐚" else "ADD PEARL 🐚",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = if (noteToEdit != null) "MODIFY YOUR SAVED PEARL" else "CREATE A NEW PEARL",
                            color = MutedText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MutedText)
                    }
                }

                HorizontalDivider(color = AmberAccent.copy(alpha = 0.5f), thickness = 1.dp)

                // Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CustomTextField(
                        label = "TITLE",
                        value = title,
                        onValueChange = { 
                            title = it 
                            if (titleError) titleError = false
                        },
                        placeholder = "Pearl title",
                        isError = titleError
                    )

                    CustomTextField(
                        label = "CONTENT",
                        value = content,
                        onValueChange = { content = it },
                        placeholder = "Add your pearl content here...",
                        singleLine = false,
                        minLines = 4
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("POT", color = MutedText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                            Box {
                                OutlinedTextField(
                                    value = pot,
                                    onValueChange = {}, // Read only
                                    readOnly = true,
                                    modifier = Modifier.fillMaxWidth().clickable { showPotDropdown = true },
                                    colors = customTextFieldColors(),
                                    shape = RoundedCornerShape(8.dp),
                                    singleLine = true,
                                    enabled = false // Disable to let Box intercept clicks
                                )
                                Box(modifier = Modifier.matchParentSize().clickable { showPotDropdown = true })
                                
                                DropdownMenu(
                                    expanded = showPotDropdown,
                                    onDismissRequest = { showPotDropdown = false },
                                    modifier = Modifier.background(DarkSurface)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("No Pot", color = LightText) },
                                        onClick = { 
                                            pot = "No Pot"
                                            selectedPotId = null
                                            showPotDropdown = false 
                                        }
                                    )
                                    availablePots.forEach { p ->
                                        DropdownMenuItem(
                                            text = { Text(p.name, color = LightText) },
                                            onClick = { 
                                                pot = p.name
                                                selectedPotId = p.id
                                                showPotDropdown = false 
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text("TAGS", color = MutedText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = tagInput,
                                    onValueChange = { tagInput = it },
                                    placeholder = { Text("Add tags...", color = MutedText) },
                                    modifier = Modifier.weight(1f),
                                    colors = customTextFieldColors(),
                                    shape = RoundedCornerShape(8.dp),
                                    singleLine = true
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF0F172A))
                                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
                                        .clickable { 
                                            if (tagInput.isNotBlank() && !addedTags.contains(tagInput.trim())) {
                                                addedTags.add(tagInput.trim())
                                                tagInput = ""
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+", color = Color.White, fontSize = 24.sp)
                                }
                            }
                            
                            // Render Tags below
                            if (addedTags.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                if (addedTags.size <= 2) {
                                    @OptIn(ExperimentalLayoutApi::class)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        addedTags.forEach { tag ->
                                            TagPill(tag, onRemove = { addedTags.remove(tag) })
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { showManageTags = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurface),
                                        border = BorderStroke(1.dp, Color(0xFF334155)),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Icon(
                                            painter = androidx.compose.ui.res.painterResource(id = android.R.drawable.ic_menu_manage),
                                            contentDescription = null,
                                            tint = LightText,
                                            modifier = Modifier.size(14.dp).padding(end = 4.dp)
                                        )
                                        Text("TAGS (${addedTags.size})", color = LightText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Checkboxes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CustomCheckbox(label = "☆ STAR", checked = isStar, onCheckedChange = { isStar = it })
                        CustomCheckbox(label = "📌 PIN", checked = isPin, onCheckedChange = { isPin = it })
                    }
                }

                HorizontalDivider(color = Color(0xFF334155), thickness = 1.dp)

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0F172A),
                            contentColor = Color.White
                        ),
                        border = BorderStroke(1.dp, Color(0xFF334155))
                    ) {
                        Text("CANCEL", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            if (title.isBlank()) {
                                titleError = true
                                return@Button
                            }
                            
                            if (noteToEdit == null) {
                                val request = NoteCreateRequest(
                                    title = title.trim(),
                                    content = content.trim(),
                                    tags = addedTags.toList(),
                                    potId = selectedPotId,
                                    starred = if (isStar) 1 else 0,
                                    pinned = if (isPin) 1 else 0
                                )
                                onSubmitAdd?.invoke(request)
                            } else {
                                val request = NoteUpdateRequest(
                                    title = title.trim(),
                                    content = content.trim(),
                                    tags = addedTags.toList(),
                                    potId = selectedPotId,
                                    starred = if (isStar) 1 else 0,
                                    pinned = if (isPin) 1 else 0
                                )
                                onSubmitEdit?.invoke(noteToEdit.id, request)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = if (noteToEdit != null) "UPDATE 🐚" else "SHELL IT! 🐚",
                            fontWeight = FontWeight.Bold,
                            color = DarkBackground
                        )
                    }
                }
            }
        }
    }
}

val TagColors = listOf(
    Color(0xFF06B6D4), // Cyan
    Color(0xFFF59E0B), // Amber
    Color(0xFFEF4444)  // Lobster Red
)

fun getTagColor(tag: String): Color {
    val hash = abs(tag.hashCode())
    return TagColors[hash % TagColors.size]
}

@Composable
fun TagPill(tag: String, onRemove: () -> Unit) {
    val color = getTagColor(tag)
    Row(
        modifier = Modifier
            .background(DarkSurface, RoundedCornerShape(8.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(tag.uppercase(), color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            Icons.Default.Close, 
            contentDescription = "Remove tag",
            tint = color,
            modifier = Modifier
                .size(12.dp)
                .clickable { onRemove() }
        )
    }
}

@Composable
fun ManageTagsDialog(
    tags: List<String>,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(0.9f),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0F172A),
        border = BorderStroke(1.dp, AmberAccent)
    ) {
        Column(
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = "MANAGE TAGS",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                
                HorizontalDivider(color = Color(0xFF334155), thickness = 1.dp, modifier = Modifier.padding(bottom = 16.dp))
                
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.heightIn(max = 300.dp)
                ) {
                    items(tags) { tag ->
                        val color = getTagColor(tag)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DarkSurface, RoundedCornerShape(8.dp))
                                .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tag.uppercase(), color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            IconButton(
                                onClick = { onRemove(tag) },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove tag", tint = color)
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberAccent,
                        contentColor = DarkBackground
                    )
                ) {
                    Text("DONE", fontWeight = FontWeight.Bold)
                }
            }
        }
}

@Composable
fun CustomTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true,
    minLines: Int = 1,
    isError: Boolean = false
) {
    Column {
        Text(text = label, color = if (isError) MaterialTheme.colorScheme.error else MutedText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = MutedText) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = singleLine,
            minLines = minLines,
            isError = isError,
            colors = customTextFieldColors(),
            shape = RoundedCornerShape(8.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun customTextFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = DarkSurface,
    unfocusedContainerColor = DarkSurface,
    disabledContainerColor = DarkSurface,
    focusedIndicatorColor = AmberAccent.copy(alpha = 0.5f),
    unfocusedIndicatorColor = Color(0xFF334155),
    focusedTextColor = LightText,
    unfocusedTextColor = LightText
)

@Composable
fun CustomCheckbox(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, labelColor: Color = MutedText) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clickable { onCheckedChange(!checked) }
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(if (checked) AmberAccent else Color.Transparent, RoundedCornerShape(2.dp))
                .border(if (checked) 0.dp else 1.dp, if (checked) AmberAccent else Color.White, RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(Icons.Default.Check, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(12.dp))
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}