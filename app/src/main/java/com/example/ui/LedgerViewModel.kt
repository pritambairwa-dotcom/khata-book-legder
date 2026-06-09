package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class CustomerWithBalance(
    val customer: Customer,
    val totalUdhaar: Double,
    val totalReceived: Double,
    val balance: Double // Positive means customer owes us (Outstanding Udhaar); Negative means they paid extra
)

data class DashboardStats(
    val totalCustomers: Int = 0,
    val totalOutstanding: Double = 0.0,
    val totalReceived: Double = 0.0
)

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: LedgerRepository
    private val sharedPrefs = application.getSharedPreferences("ledger_prefs", Context.MODE_PRIVATE)

    // UI state states
    val searchQuery = MutableStateFlow("")
    val selectedCustomer = MutableStateFlow<Customer?>(null)
    val currentTheme = MutableStateFlow(AppTheme.LAL_KHATA)

    init {
        val database = AppDatabase.getDatabase(application)
        repository = LedgerRepository(database.ledgerDao())
        
        // Load persisted theme preference
        val savedThemeName = sharedPrefs.getString("app_theme", AppTheme.LAL_KHATA.name) ?: AppTheme.LAL_KHATA.name
        try {
            currentTheme.value = AppTheme.valueOf(savedThemeName)
        } catch (e: Exception) {
            currentTheme.value = AppTheme.LAL_KHATA
        }
    }

    // Theme selector
    fun selectTheme(theme: AppTheme) {
        currentTheme.value = theme
        sharedPrefs.edit().putString("app_theme", theme.name).apply()
        viewModelScope.launch {
            _toastEvent.emit("Theme changed to ${theme.displayName}")
        }
    }


    // Alert messages / Toasts
    private val _toastEvent = MutableSharedFlow<String>()
    val toastEvent = _toastEvent.asSharedFlow()

    // Base reactive flows
    val allCustomers: StateFlow<List<Customer>> = repository.allCustomers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransactions: StateFlow<List<TransactionEntry>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Combined calculations: Customer with their current balances
    val customersWithBalances: StateFlow<List<CustomerWithBalance>> = combine(
        allCustomers,
        allTransactions
    ) { customers, transactions ->
        val transactionsByCustomer = transactions.groupBy { it.customerId }
        customers.map { customer ->
            val txns = transactionsByCustomer[customer.id] ?: emptyList()
            val totalUdhaar = txns.filter { it.type == "UDHAAR" }.sumOf { it.amount }
            val totalReceived = txns.filter { it.type == "PAISE_MILE" }.sumOf { it.amount }
            CustomerWithBalance(
                customer = customer,
                totalUdhaar = totalUdhaar,
                totalReceived = totalReceived,
                balance = totalUdhaar - totalReceived
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered search results
    val searchResults: StateFlow<List<CustomerWithBalance>> = combine(
        customersWithBalances,
        searchQuery
    ) { list, query ->
        if (query.isBlank()) {
            list
        } else {
            list.filter {
                it.customer.name.contains(query, ignoreCase = true) ||
                it.customer.mobileNumber.contains(query)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Dashboard aggregated stats
    val dashboardStats: StateFlow<DashboardStats> = customersWithBalances.map { list ->
        val totalOutstanding = list.filter { it.balance > 0 }.sumOf { it.balance }
        val totalReceived = list.sumOf { it.totalReceived }
        DashboardStats(
            totalCustomers = list.size,
            totalOutstanding = totalOutstanding,
            totalReceived = totalReceived
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    // Transactions list of the active customer
    val selectedCustomerTransactions: StateFlow<List<TransactionEntry>> = selectedCustomer
        .flatMapLatest { customer ->
            if (customer == null) {
                flowOf(emptyList())
            } else {
                repository.getTransactionsForCustomer(customer.id)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Stats specifically for the active selected customer
    val selectedCustomerStats: StateFlow<CustomerWithBalance?> = combine(
        selectedCustomer,
        customersWithBalances
    ) { current, list ->
        if (current == null) null
        else list.find { it.customer.id == current.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Actions
    fun addCustomer(name: String, mobileNumber: String) {
        viewModelScope.launch {
            if (name.isBlank() || mobileNumber.isBlank()) {
                _toastEvent.emit("Please enter Customer Name and Mobile Number")
                return@launch
            }
            try {
                // Check duplicate mobile in local list first
                val existing = allCustomers.value.find { it.mobileNumber == mobileNumber }
                if (existing != null) {
                    _toastEvent.emit("Mobile Number already exists!")
                    return@launch
                }
                repository.addCustomer(Customer(name = name.trim(), mobileNumber = mobileNumber.trim()))
                _toastEvent.emit("Customer added successfully")
            } catch (e: Exception) {
                _toastEvent.emit("Error adding customer")
            }
        }
    }

    fun updateCustomer(id: Int, name: String, mobileNumber: String) {
        viewModelScope.launch {
            if (name.isBlank() || mobileNumber.isBlank()) {
                _toastEvent.emit("Fields cannot be empty")
                return@launch
            }
            try {
                val existing = allCustomers.value.find { it.mobileNumber == mobileNumber && it.id != id }
                if (existing != null) {
                    _toastEvent.emit("Mobile number is already used by another customer!")
                    return@launch
                }
                repository.updateCustomer(Customer(id = id, name = name.trim(), mobileNumber = mobileNumber.trim()))
                // Refresh active selected customer state if modified
                if (selectedCustomer.value?.id == id) {
                    selectedCustomer.value = Customer(id = id, name = name.trim(), mobileNumber = mobileNumber.trim())
                }
                _toastEvent.emit("Customer updated successfully")
            } catch (e: Exception) {
                _toastEvent.emit("Update failed")
            }
        }
    }

    fun deleteCustomer(id: Int) {
        viewModelScope.launch {
            try {
                repository.deleteCustomer(id)
                if (selectedCustomer.value?.id == id) {
                    selectedCustomer.value = null
                }
                _toastEvent.emit("Customer deleted successfully")
            } catch (e: Exception) {
                _toastEvent.emit("Error deleting customer")
            }
        }
    }

    fun addTransaction(customerId: Int, amount: Double, type: String, notes: String) {
        viewModelScope.launch {
            if (amount <= 0) {
                _toastEvent.emit("Amount must be greater than 0")
                return@launch
            }
            try {
                repository.addTransaction(
                    TransactionEntry(
                        customerId = customerId,
                        amount = amount,
                        type = type,
                        notes = notes.trim()
                    )
                )
                _toastEvent.emit(
                    if (type == "UDHAAR") "Transaction Added (Gave)" 
                    else "Payment Received (Got)"
                )
            } catch (e: Exception) {
                _toastEvent.emit("Error recording transaction")
            }
        }
    }

    fun deleteTransaction(transactionId: Int) {
        viewModelScope.launch {
            try {
                repository.deleteTransaction(transactionId)
                _toastEvent.emit("Transaction corrected and deleted!")
            } catch (e: Exception) {
                _toastEvent.emit("Error deleting transaction")
            }
        }
    }
}
