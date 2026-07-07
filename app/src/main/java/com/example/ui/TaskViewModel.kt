package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.Task
import com.example.data.TaskRepository
import com.example.receiver.ReminderManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TaskViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: TaskRepository
    private val reminderManager: ReminderManager

    init {
        val database = AppDatabase.getDatabase(application)
        repository = TaskRepository(database.taskDao())
        reminderManager = ReminderManager(application)
    }

    // Filter states
    val selectedCategoryFilter = MutableStateFlow<String>("All")
    val selectedPriorityFilter = MutableStateFlow<String>("All")
    val searchQuery = MutableStateFlow<String>("")

    // Raw tasks flow from repository
    private val _allTasks = repository.allTasks

    // Filtered tasks flow for the UI
    val tasksState: StateFlow<List<Task>> = combine(
        _allTasks,
        selectedCategoryFilter,
        selectedPriorityFilter,
        searchQuery
    ) { tasks, category, priority, query ->
        tasks.filter { task ->
            val matchesCategory = category == "All" || task.category.equals(category, ignoreCase = true)
            val matchesPriority = priority == "All" || task.priority.equals(priority, ignoreCase = true)
            val matchesQuery = query.isEmpty() || 
                    task.title.contains(query, ignoreCase = true) || 
                    task.description.contains(query, ignoreCase = true)
            
            matchesCategory && matchesPriority && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun addTask(
        title: String,
        description: String,
        priority: String,
        category: String,
        reminderTime: Long?
    ) {
        viewModelScope.launch {
            val task = Task(
                title = title,
                description = description,
                priority = priority,
                category = category,
                reminderTime = reminderTime,
                isReminderSet = reminderTime != null
            )
            val id = repository.insert(task)
            val insertedTask = task.copy(id = id.toInt())
            if (insertedTask.isReminderSet) {
                reminderManager.scheduleReminder(insertedTask)
            }
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            repository.update(task)
            if (task.isReminderSet && !task.isCompleted) {
                reminderManager.scheduleReminder(task)
            } else {
                reminderManager.cancelReminder(task)
            }
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            reminderManager.cancelReminder(task)
            repository.delete(task)
        }
    }

    fun toggleTaskCompletion(task: Task) {
        viewModelScope.launch {
            val updatedTask = task.copy(isCompleted = !task.isCompleted)
            repository.update(updatedTask)
            if (updatedTask.isCompleted) {
                reminderManager.cancelReminder(updatedTask)
            } else if (updatedTask.isReminderSet) {
                reminderManager.scheduleReminder(updatedTask)
            }
        }
    }
}
