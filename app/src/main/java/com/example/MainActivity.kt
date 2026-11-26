package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AccountingRepository
import com.example.data.db.AppDatabase
import com.example.ui.VyaparKhataApp
import com.example.ui.theme.VyaparKhataTheme
import com.example.viewmodel.AccountingViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getInstance(applicationContext)
        val repository = AccountingRepository(database.accountingDao())

        setContent {
            VyaparKhataTheme {
                val accountingViewModel: AccountingViewModel = viewModel(
                    factory = AccountingViewModel.Factory(repository)
                )
                VyaparKhataApp(viewModel = accountingViewModel)
            }
        }
    }
}
