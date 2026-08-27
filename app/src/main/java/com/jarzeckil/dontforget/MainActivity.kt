package com.jarzeckil.dontforget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.jarzeckil.dontforget.ui.theme.DontForgetTheme

const val ACTION_ADD_TASK = "com.jarzeckil.dontforget.action.ADD_TASK"

class MainActivity : ComponentActivity() {
    private val viewModel: TaskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openAddTask = intent?.action == ACTION_ADD_TASK
        setContent {
            DontForgetTheme {
                DontForgetApp(viewModel = viewModel, openAddTask = openAddTask)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
    }
}
