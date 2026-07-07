package com.example

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Task
import com.example.data.TaskPriority
import com.example.ui.TaskViewModel
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private val viewModel: TaskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    TodoMainScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoMainScreen(
    viewModel: TaskViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tasks by viewModel.tasksState.collectAsStateWithLifecycle()
    val activeCategory by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val activePriority by viewModel.selectedPriorityFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    var showAddEditDialog by remember { mutableStateOf(false) }
    var taskToEdit by remember { mutableStateOf<Task?>(null) }

    // Check and request notification permissions
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
        if (isGranted) {
            Toast.makeText(context, "Notification reminders enabled!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Reminder notifications are disabled.", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BentoBg)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Bento Grid Header
            HeaderSection(
                tasks = tasks,
                hasNotificationPermission = hasNotificationPermission,
                onRequestPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )

            // Bento Filter and Search
            FilterAndSearchSection(
                searchQuery = searchQuery,
                onSearchChange = { viewModel.searchQuery.value = it },
                activeCategory = activeCategory,
                onCategorySelect = { viewModel.selectedCategoryFilter.value = it },
                activePriority = activePriority,
                onPrioritySelect = { viewModel.selectedPriorityFilter.value = it }
            )

            // Focus List Title
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FOCUS LIST",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = BentoTextMuted,
                    letterSpacing = 1.sp
                )
                val activeCount = tasks.count { !it.isCompleted }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(BentoAccentPurpleBg)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$activeCount active",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = BentoProgressText
                    )
                }
            }

            // Task List
            if (tasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    BeautifulEmptyState()
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(bottom = 96.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(tasks, key = { it.id }) { task ->
                        TaskItemCard(
                            task = task,
                            onToggleComplete = { viewModel.toggleTaskCompletion(task) },
                            onEditClick = {
                                taskToEdit = task
                                showAddEditDialog = true
                            },
                            onDeleteClick = {
                                viewModel.deleteTask(task)
                                Toast.makeText(context, "Task deleted", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }

        // Bento styled Floating Action Button
        LargeFloatingActionButton(
            onClick = {
                taskToEdit = null
                showAddEditDialog = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .testTag("add_task_fab"),
            containerColor = Color(0xFFD0BCFF),
            contentColor = Color(0xFF21005D),
            shape = RoundedCornerShape(20.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add Task",
                modifier = Modifier.size(30.dp)
            )
        }
    }

    // Add / Edit Dialog
    if (showAddEditDialog) {
        AddEditTaskDialog(
            task = taskToEdit,
            onDismiss = { showAddEditDialog = false },
            onSave = { title, description, priority, category, reminderTime ->
                if (taskToEdit == null) {
                    viewModel.addTask(title, description, priority, category, reminderTime)
                    Toast.makeText(context, "Task created", Toast.LENGTH_SHORT).show()
                } else {
                    val updated = taskToEdit!!.copy(
                        title = title,
                        description = description,
                        priority = priority,
                        category = category,
                        reminderTime = reminderTime,
                        isReminderSet = reminderTime != null
                    )
                    viewModel.updateTask(updated)
                    Toast.makeText(context, "Task updated", Toast.LENGTH_SHORT).show()
                }
                showAddEditDialog = false
            }
        )
    }
}

@Composable
fun HeaderSection(
    tasks: List<Task>,
    hasNotificationPermission: Boolean,
    onRequestPermission: () -> Unit
) {
    val totalCount = tasks.size
    val completedCount = tasks.count { it.isCompleted }
    val pendingCount = totalCount - completedCount

    // Closest future reminder calculation
    val nowMs = System.currentTimeMillis()
    val nextReminderTask = tasks.filter { !it.isCompleted && it.isReminderSet && it.reminderTime != null && it.reminderTime!! > nowMs }
        .minByOrNull { it.reminderTime!! }

    val nextReminderStr = if (nextReminderTask != null) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(nextReminderTask.reminderTime!!))
    } else {
        "--:--"
    }

    val highPriorityCount = tasks.count { !it.isCompleted && it.priority == "HIGH" }
    val highPriorityStr = String.format("%02d", highPriorityCount)

    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f
    val progressPercentage = (progress * 100).toInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp)
    ) {
        // 1. Profile/Intro Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Hi, Atul",
                    fontSize = 24.sp,
                    color = BentoTextDark,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                val taskText = if (pendingCount == 1) "1 task" else "$pendingCount tasks"
                Text(
                    text = "You have $taskText for today",
                    fontSize = 14.sp,
                    color = BentoTextMuted,
                    fontWeight = FontWeight.Medium
                )
            }
            // Stylized Avatar Frame matching spec bg [#eaddff] border [#d0bcff] text [#21005d]
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(BentoAccentPurpleBg)
                    .border(1.dp, Color(0xFFD0BCFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "A",
                    color = BentoProgressText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }

        // 2. Bento Grid Items
        // Row 1: Two cards side by side
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card 1: Next Reminder
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(116.dp),
                colors = CardDefaults.cardColors(containerColor = BentoReminderBg),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Alarm,
                        contentDescription = "Next Reminder",
                        tint = BentoReminderText,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = nextReminderStr,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoReminderText
                        )
                        Text(
                            text = "NEXT REMINDER",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoReminderText.copy(alpha = 0.7f),
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            // Card 2: High Priority count
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(116.dp),
                colors = CardDefaults.cardColors(containerColor = BentoHighPriorityBg),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "High Priority Count",
                        tint = BentoHighPriorityText,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = highPriorityStr,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoHighPriorityText
                        )
                        Text(
                            text = "HIGH PRIORITY",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoHighPriorityText.copy(alpha = 0.7f),
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
        }

        // Card 3: Overall Progress Span 2
        Card(
            modifier = Modifier
                .fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = BentoProgressBg),
            shape = RoundedCornerShape(24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFD0BCFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = "Categories",
                            tint = BentoProgressText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Focus Progress",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = BentoProgressText
                        )
                        Text(
                            text = "$progressPercentage% Completed",
                            fontSize = 12.sp,
                            color = BentoTextMuted
                        )
                    }
                }

                // Progress Bar layout
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.4f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .clip(CircleShape)
                            .background(BentoProgressFill)
                    )
                }
            }
        }

        // 3. Notification Warning ribbon (Only if permission disabled)
        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(BentoPillHighBg)
                    .clickable { onRequestPermission() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = "Enable notifications",
                    tint = BentoPillHighText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tap to enable reminder notifications",
                    fontSize = 12.sp,
                    color = BentoPillHighText,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterAndSearchSection(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    activeCategory: String,
    onCategorySelect: (String) -> Unit,
    activePriority: String,
    onPrioritySelect: (String) -> Unit
) {
    val categories = listOf("All", "Personal", "Work", "Shopping", "Health", "Finance")
    val priorities = listOf("All", "HIGH", "MEDIUM", "LOW")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("search_bar"),
            placeholder = { Text("Search task title or description...", color = BentoTextMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = BentoTextMuted) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = BentoTextMuted)
                    }
                }
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedBorderColor = BentoPrimaryPurple,
                unfocusedBorderColor = Color(0xFFE2E8F0),
            ),
            shape = RoundedCornerShape(16.dp)
        )

        // Categories Selector
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Categories",
                fontSize = 11.sp,
                color = BentoTextMuted,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp),
                letterSpacing = 0.5.sp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { category ->
                    val isSelected = activeCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = { onCategorySelect(category) },
                        label = { Text(category, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BentoPrimaryPurple,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = BentoTextMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = Color(0xFFE2E8F0),
                            selectedBorderColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            }
        }

        // Priorities Selector
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Priorities",
                fontSize = 11.sp,
                color = BentoTextMuted,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp),
                letterSpacing = 0.5.sp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                priorities.forEach { priority ->
                    val displayLabel = if (priority == "All") "All" else priority.lowercase()
                        .replaceFirstChar { it.titlecase() }
                    val isSelected = activePriority == priority

                    FilterChip(
                        selected = isSelected,
                        onClick = { onPrioritySelect(priority) },
                        label = { Text(displayLabel, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = when (priority) {
                                "HIGH" -> BentoPillHighBg
                                "MEDIUM" -> BentoPillMediumBg
                                "LOW" -> BentoPillLowBg
                                else -> BentoPrimaryPurple
                            },
                            selectedLabelColor = when (priority) {
                                "HIGH" -> BentoPillHighText
                                "MEDIUM" -> BentoPillMediumText
                                "LOW" -> BentoPillLowText
                                else -> Color.White
                            },
                            containerColor = Color.White,
                            labelColor = BentoTextMuted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = Color(0xFFE2E8F0),
                            selectedBorderColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TaskItemCard(
    task: Task,
    onToggleComplete: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_item_${task.id}")
            .clip(RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(
            containerColor = BentoTaskItemBg
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Bento styled custom checkbox matching spec rounded-md with custom border/fill
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (task.isCompleted) BentoPrimaryPurple else Color.White)
                    .border(2.dp, BentoPrimaryPurple, RoundedCornerShape(8.dp))
                    .clickable { onToggleComplete() },
                contentAlignment = Alignment.Center
            ) {
                if (task.isCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Completed",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Core content
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Task Title
                Text(
                    text = task.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (task.isCompleted) BentoTextMuted else BentoTextDark,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Task Description (if any)
                if (task.description.isNotEmpty()) {
                    Text(
                        text = task.description,
                        fontSize = 13.sp,
                        color = BentoTextMuted,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Tags and Info Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Category Tag
                    CategoryTag(category = task.category)

                    // Priority Tag
                    PriorityBadge(priority = task.priority)
                }

                // Reminder Badge
                if (task.isReminderSet && task.reminderTime != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Reminder Set",
                            tint = BentoPrimaryPurple,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = formatReminderTime(task.reminderTime),
                            fontSize = 11.sp,
                            color = BentoPrimaryPurple,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Action Menu (Edit / Delete)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Task",
                        tint = BentoTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Task",
                        tint = Color(0xFFE05B70),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryTag(category: String) {
    val (icon, color) = when (category.lowercase()) {
        "work" -> Pair(Icons.Default.Work, Color(0xFF3B82F6))
        "shopping" -> Pair(Icons.Default.ShoppingCart, Color(0xFFEC4899))
        "health" -> Pair(Icons.Default.Favorite, Color(0xFF10B981))
        "personal" -> Pair(Icons.Default.Person, Color(0xFF6366F1))
        else -> Pair(Icons.AutoMirrored.Filled.List, Color(0xFF64748B))
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(color.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(11.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = category,
            fontSize = 11.sp,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun PriorityBadge(priority: String) {
    val (bgColor, textColor, label) = when (priority) {
        "HIGH" -> Triple(BentoPillHighBg, BentoPillHighText, "High")
        "MEDIUM" -> Triple(BentoPillMediumBg, BentoPillMediumText, "Medium")
        "LOW" -> Triple(BentoPillLowBg, BentoPillLowText, "Low")
        else -> Triple(BentoPillLowBg, BentoPillLowText, "Low")
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = textColor,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun BeautifulEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // High quality custom graphical canvas representing a zen tray of tasks completed
        Canvas(
            modifier = Modifier
                .size(160.dp)
                .padding(16.dp)
        ) {
            val centerOffset = Offset(size.width / 2, size.height / 2)
            
            // Soft neon-indigo ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFEEF2F6), Color.Transparent),
                    center = centerOffset,
                    radius = size.width / 2
                ),
                radius = size.width / 2
            )

            // Dynamic background circle
            drawCircle(
                color = Color(0xFFE2E8F0),
                radius = 48.dp.toPx(),
                center = centerOffset,
                style = Stroke(width = 2.dp.toPx())
            )

            // Accent check dots inside circle
            drawCircle(
                color = Color(0xFF10B981),
                radius = 6.dp.toPx(),
                center = Offset(centerOffset.x - 30.dp.toPx(), centerOffset.y - 10.dp.toPx())
            )
            drawCircle(
                color = Color(0xFF3B82F6),
                radius = 4.dp.toPx(),
                center = Offset(centerOffset.x + 35.dp.toPx(), centerOffset.y + 15.dp.toPx())
            )

            // Zen check lines
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(centerOffset.x - 16.dp.toPx(), centerOffset.y - 2.dp.toPx())
                lineTo(centerOffset.x - 4.dp.toPx(), centerOffset.y + 10.dp.toPx())
                lineTo(centerOffset.x + 20.dp.toPx(), centerOffset.y - 14.dp.toPx())
            }
            drawPath(
                path = path,
                color = Color(0xFF4F46E5),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Your slate is clean",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Enjoy the peace, or tap the button below to schedule a priority task.",
            fontSize = 14.sp,
            color = Color(0xFF64748B),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = 20.sp
        )
    }
}

@Composable
fun AddEditTaskDialog(
    task: Task?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long?) -> Unit
) {
    val context = LocalContext.current

    var title by remember { mutableStateOf(task?.title ?: "") }
    var description by remember { mutableStateOf(task?.description ?: "") }
    var priority by remember { mutableStateOf(task?.priority ?: "MEDIUM") }
    var category by remember { mutableStateOf(task?.category ?: "Personal") }

    var isReminderEnabled by remember { mutableStateOf(task?.isReminderSet ?: false) }
    var reminderTime by remember { mutableStateOf(task?.reminderTime) }

    val categories = listOf("Personal", "Work", "Shopping", "Health", "Finance")

    // Calendar to pick date/time
    val calendar = remember {
        Calendar.getInstance().apply {
            if (task?.reminderTime != null) {
                timeInMillis = task.reminderTime
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("add_edit_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Dialog Title
                Text(
                    text = if (task == null) "New Task" else "Edit Task",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )

                HorizontalDivider(color = Color(0xFFF1F5F9))

                // Title Input
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Title", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = { Text("What needs to be done?", color = Color(0xFF94A3B8)) },
                        modifier = Modifier.fillMaxWidth().testTag("dialog_title_input"),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF4F46E5),
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                // Description Input
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Description (Optional)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        placeholder = { Text("Add details about this task...", color = Color(0xFF94A3B8)) },
                        modifier = Modifier.fillMaxWidth().testTag("dialog_desc_input"),
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF4F46E5),
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                // Category Grid Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Category", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val isSelected = category == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) Color(0xFF4F46E5) else Color(0xFFF1F5F9))
                                    .clickable { category = cat }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = cat,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else Color(0xFF475569)
                                )
                            }
                        }
                    }
                }

                // Priority Selection
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Priority Level", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("LOW", "MEDIUM", "HIGH").forEach { level ->
                            val isSelected = priority == level
                            val baseColor = when (level) {
                                "HIGH" -> Color(0xFFEF4444)
                                "MEDIUM" -> Color(0xFFF59E0B)
                                else -> Color(0xFF10B981)
                            }
                            
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelected) baseColor else Color(0xFFF8FAFC)
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) Color.Transparent else Color(0xFFE2E8F0),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { priority = level }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = level.lowercase().replaceFirstChar { it.titlecase() },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else Color(0xFF475569)
                                )
                            }
                        }
                    }
                }

                // Reminder Trigger Toggle
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = null,
                                tint = Color(0xFF4F46E5),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                "Schedule Reminder Alert",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0F172A)
                            )
                        }
                        Switch(
                            checked = isReminderEnabled,
                            onCheckedChange = {
                                isReminderEnabled = it
                                if (it && reminderTime == null) {
                                    // Default reminder in 30 minutes
                                    val futureCalendar = Calendar.getInstance()
                                    futureCalendar.add(Calendar.MINUTE, 30)
                                    calendar.time = futureCalendar.time
                                    reminderTime = futureCalendar.timeInMillis
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF4F46E5)
                            )
                        )
                    }

                    // DateTime Selectors (Only if reminder is active)
                    AnimatedVisibility(
                        visible = isReminderEnabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Date Picker Trigger
                            Button(
                                onClick = {
                                    val datePickerDialog = DatePickerDialog(
                                        context,
                                        { _, year, month, dayOfMonth ->
                                            calendar.set(Calendar.YEAR, year)
                                            calendar.set(Calendar.MONTH, month)
                                            calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                            reminderTime = calendar.timeInMillis
                                        },
                                        calendar.get(Calendar.YEAR),
                                        calendar.get(Calendar.MONTH),
                                        calendar.get(Calendar.DAY_OF_MONTH)
                                    )
                                    datePickerDialog.show()
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEEF2F6)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.DateRange, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(16.dp))
                                    Text(
                                        text = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(calendar.time),
                                        fontSize = 12.sp,
                                        color = Color(0xFF4F46E5),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Time Picker Trigger
                            Button(
                                onClick = {
                                    val timePickerDialog = TimePickerDialog(
                                        context,
                                        { _, hourOfDay, minute ->
                                            calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                                            calendar.set(Calendar.MINUTE, minute)
                                            calendar.set(Calendar.SECOND, 0)
                                            reminderTime = calendar.timeInMillis
                                        },
                                        calendar.get(Calendar.HOUR_OF_DAY),
                                        calendar.get(Calendar.MINUTE),
                                        false
                                    )
                                    timePickerDialog.show()
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEEF2F6)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(16.dp))
                                    Text(
                                        text = SimpleDateFormat("h:mm a", Locale.getDefault()).format(calendar.time),
                                        fontSize = 12.sp,
                                        color = Color(0xFF4F46E5),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Actions Dialog Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF475569)),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            if (title.isBlank()) {
                                Toast.makeText(context, "Task title is required!", Toast.LENGTH_SHORT).show()
                            } else {
                                onSave(
                                    title.trim(),
                                    description.trim(),
                                    priority,
                                    category,
                                    if (isReminderEnabled) reminderTime else null
                                )
                            }
                        },
                        modifier = Modifier.weight(1.5f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Task", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

// Global Formatter Helper
fun formatReminderTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault())
    val now = Calendar.getInstance()
    val reminder = Calendar.getInstance().apply { timeInMillis = timestamp }

    return when {
        now.get(Calendar.YEAR) == reminder.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == reminder.get(Calendar.DAY_OF_YEAR) -> {
            val timeSdf = SimpleDateFormat("h:mm a", Locale.getDefault())
            "Today at ${timeSdf.format(reminder.time)}"
        }
        now.get(Calendar.YEAR) == reminder.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) + 1 == reminder.get(Calendar.DAY_OF_YEAR) -> {
            val timeSdf = SimpleDateFormat("h:mm a", Locale.getDefault())
            "Tomorrow at ${timeSdf.format(reminder.time)}"
        }
        else -> {
            sdf.format(reminder.time)
        }
    }
}
