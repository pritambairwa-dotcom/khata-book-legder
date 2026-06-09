package com.example

import android.widget.Toast
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.Customer
import com.example.data.TransactionEntry
import com.example.ui.CustomerWithBalance
import com.example.ui.DashboardStats
import com.example.ui.LedgerViewModel
import com.example.ui.theme.*
import com.example.util.PdfExporter
import kotlinx.coroutines.flow.collectLatest
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: LedgerViewModel = viewModel()
            val currentTheme by viewModel.currentTheme.collectAsState()

            MyApplicationTheme(themeStyle = currentTheme) {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("main_scaffold"),
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        LedgerBookApp(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
fun LedgerBookApp(viewModel: LedgerViewModel = viewModel()) {
    val context = LocalContext.current

    // Observe StateFlows from ViewModel
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCustomer by viewModel.selectedCustomer.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val dashboardStats by viewModel.dashboardStats.collectAsState()
    val selectedCustomerTransactions by viewModel.selectedCustomerTransactions.collectAsState()
    val selectedCustomerStats by viewModel.selectedCustomerStats.collectAsState()
    val currentTheme by viewModel.currentTheme.collectAsState()

    // Dialog Trigger States
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAddEditCustomerDialog by remember { mutableStateOf(false) }
    var customerToEdit by remember { mutableStateOf<Customer?>(null) }

    var showAddTransactionDialog by remember { mutableStateOf(false) }
    var transactionTypeToAdd by remember { mutableStateOf("UDHAAR") } // "UDHAAR" or "PAISE_MILE"

    var infoToDeleteCustomer by remember { mutableStateOf<Customer?>(null) }
    var infoToDeleteTransaction by remember { mutableStateOf<TransactionEntry?>(null) }

    // Listen to ViewModel toast events
    LaunchedEffect(Unit) {
        viewModel.toastEvent.collectLatest { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }


    // Adapt layout width in Dp to detect if this is a large screen (Tablets, foldables, ChromeOS)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        if (isWideScreen) {
            // Tablet Side-by-Side List-Detail Layout
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Panel: Dashboard, Search, and Customers List
                Box(modifier = Modifier.weight(1f)) {
                    CustomerListPanel(
                        query = searchQuery,
                        onQueryChange = { viewModel.searchQuery.value = it },
                        stats = dashboardStats,
                        customerIdSelected = selectedCustomer?.id ?: -1,
                        customersList = searchResults,
                        onCustomerSelect = { viewModel.selectedCustomer.value = it },
                        currentTheme = currentTheme,
                        onThemeClick = { showThemeDialog = true },
                        onAddCustomerClick = {
                            customerToEdit = null
                            showAddEditCustomerDialog = true
                        },
                        onEditCustomerClick = { cust ->
                            customerToEdit = cust
                            showAddEditCustomerDialog = true
                        },
                        onDeleteCustomerClick = { cust ->
                            infoToDeleteCustomer = cust
                        }
                    )
                }

                // Divider line between panes
                VerticalDivider(color = MaterialTheme.colorScheme.surfaceVariant, thickness = 1.dp)

                // Right Panel: Customer ledger details (if selected) or empty state prompt
                Box(modifier = Modifier.weight(1.2f)) {
                    if (selectedCustomer != null && selectedCustomerStats != null) {
                        LedgerDetailPanel(
                            customer = selectedCustomer!!,
                            stats = selectedCustomerStats!!,
                            transactions = selectedCustomerTransactions,
                            onBackClick = { viewModel.selectedCustomer.value = null },
                            isWideScreen = true,
                            onAddTransactionClick = { type ->
                                transactionTypeToAdd = type
                                showAddTransactionDialog = true
                            },
                            onDeleteTransactionClick = { txn ->
                                infoToDeleteTransaction = txn
                            }
                        )
                    } else {
                        // Wide empty details pane
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Book,
                                contentDescription = "Ledger Book logo",
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                modifier = Modifier.size(96.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "No Customer Selected",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                            )
                            Text(
                                text = "Choose a customer to view their transaction history.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        } else {
            // Mobile standard single pane (Conditional Navigation)
            AnimatedContent(
                targetState = selectedCustomer,
                label = "CustomerNavigationAnimation"
            ) { activeCustomer ->
                if (activeCustomer != null && selectedCustomerStats != null) {
                    // Mobile Customer Ledger Pane
                    LedgerDetailPanel(
                        customer = activeCustomer,
                        stats = selectedCustomerStats!!,
                        transactions = selectedCustomerTransactions,
                        onBackClick = { viewModel.selectedCustomer.value = null },
                        isWideScreen = false,
                        onAddTransactionClick = { type ->
                            transactionTypeToAdd = type
                            showAddTransactionDialog = true
                        },
                        onDeleteTransactionClick = { txn ->
                            infoToDeleteTransaction = txn
                        }
                    )
                } else {
                    // Mobile Dashboard & Customers List Pane
                    CustomerListPanel(
                        query = searchQuery,
                        onQueryChange = { viewModel.searchQuery.value = it },
                        stats = dashboardStats,
                        customerIdSelected = -1,
                        customersList = searchResults,
                        onCustomerSelect = { viewModel.selectedCustomer.value = it },
                        currentTheme = currentTheme,
                        onThemeClick = { showThemeDialog = true },
                        onAddCustomerClick = {
                            customerToEdit = null
                            showAddEditCustomerDialog = true
                        },
                        onEditCustomerClick = { cust ->
                            customerToEdit = cust
                            showAddEditCustomerDialog = true
                        },
                        onDeleteCustomerClick = { cust ->
                            infoToDeleteCustomer = cust
                        }
                    )
                }
            }
        }
    }

    // Theme Selector Dialog
    if (showThemeDialog) {
        ThemeSelectorDialog(
            currentTheme = currentTheme,
            onThemeSelect = { theme ->
                viewModel.selectTheme(theme)
                showThemeDialog = false
            },
            onDismissRequest = { showThemeDialog = false }
        )
    }

    // Add / Edit Customer Dialog
    if (showAddEditCustomerDialog) {
        AddEditCustomerDialog(
            isEdit = customerToEdit != null,
            initialName = customerToEdit?.name ?: "",
            initialMobile = customerToEdit?.mobileNumber ?: "",
            onDismiss = { showAddEditCustomerDialog = false },
            onSave = { name, mobile ->
                if (customerToEdit == null) {
                    viewModel.addCustomer(name, mobile)
                } else {
                    viewModel.updateCustomer(customerToEdit!!.id, name, mobile)
                }
                showAddEditCustomerDialog = false
            }
        )
    }

    // Add Ledger Transaction (Udhaar / Credit or Received / Payment) Dialog
    if (showAddTransactionDialog && selectedCustomer != null) {
        val custName = selectedCustomer!!.name
        AddTransactionDialog(
            customerName = custName,
            transactionType = transactionTypeToAdd,
            onDismiss = { showAddTransactionDialog = false },
            onSave = { amount, notes ->
                viewModel.addTransaction(
                    customerId = selectedCustomer!!.id,
                    amount = amount,
                    type = transactionTypeToAdd,
                    notes = notes
                )
                showAddTransactionDialog = false
            }
        )
    }

    // Delete Customer Confirmation Dialog
    if (infoToDeleteCustomer != null) {
        AlertDialog(
            onDismissRequest = { infoToDeleteCustomer = null },
            title = {
                Text(
                    text = "Delete Account?",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to permanently delete the ledger account of ${infoToDeleteCustomer!!.name}? This will delete all their transaction records."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCustomer(infoToDeleteCustomer!!.id)
                        infoToDeleteCustomer = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_customer")
                ) {
                    Text("Yes, Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { infoToDeleteCustomer = null }) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("delete_customer_alert")
        )
    }

    // Delete Transaction Confirmation Dialog
    if (infoToDeleteTransaction != null) {
        AlertDialog(
            onDismissRequest = { infoToDeleteTransaction = null },
            title = {
                Text(
                    text = "Cancel Transaction?",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            },
            text = {
                val amountText = String.format("₹%.2f", infoToDeleteTransaction!!.amount)
                val statusText = if (infoToDeleteTransaction!!.type == "UDHAAR") "Gave" else "Got"
                Text(
                    text = "Are you sure you want to delete this $statusText record of $amountText?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTransaction(infoToDeleteTransaction!!.id)
                        infoToDeleteTransaction = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_transaction")
                ) {
                    Text("Delete Record")
                }
            },
            dismissButton = {
                TextButton(onClick = { infoToDeleteTransaction = null }) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("delete_txn_alert")
        )
    }
}

// Left Pane / Compact Screen: Core Customer List and Search Dashboard
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerListPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    stats: DashboardStats,
    customerIdSelected: Int,
    customersList: List<CustomerWithBalance>,
    onCustomerSelect: (Customer) -> Unit,
    currentTheme: AppTheme,
    onThemeClick: () -> Unit,
    onAddCustomerClick: () -> Unit,
    onEditCustomerClick: (Customer) -> Unit,
    onDeleteCustomerClick: (Customer) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Red Lal Khata Top branding banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.15f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MenuBook,
                                    contentDescription = "Khata",
                                    tint = GoldAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Khata Book Ledger",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onThemeClick,
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.12f),
                                    shape = CircleShape
                                )
                                .testTag("select_theme_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = "Change Theme Style",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.secondary,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("business_badge")
                        ) {
                            Text(
                                text = "BUSINESS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Digital Ledger App for Businesses",
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Stats Dashboard Row
        Surface(
            tonalElevation = 6.dp,
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "ACCOUNT SUMMARY",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MutedSlate,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Total Customers Metric
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                        Text(
                            text = "Clients",
                            fontSize = 11.sp,
                            color = MutedSlate
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${stats.totalCustomers} Total",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    VerticalDivider(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .height(36.dp)
                            .padding(horizontal = 8.dp)
                    )

                    // Total Lent Credit Pending Recovery (Red alert card style)
                    Column(modifier = Modifier.weight(1.3f), horizontalAlignment = Alignment.Start) {
                        Text(
                            text = "Outstanding",
                            fontSize = 11.sp,
                            color = LedgerGivenRed
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "₹${String.format("%.2f", stats.totalOutstanding)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = LedgerGivenRed
                        )
                    }

                    VerticalDivider(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .height(36.dp)
                            .padding(horizontal = 8.dp)
                    )

                    // Total Payments collected (Green credit style)
                    Column(modifier = Modifier.weight(1.3f), horizontalAlignment = Alignment.Start) {
                        Text(
                            text = "Received",
                            fontSize = 11.sp,
                            color = LedgerReceivedGreen
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "₹${String.format("%.2f", stats.totalReceived)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = LedgerReceivedGreen
                        )
                    }
                }
            }
        }

        // Search Bar & Add Customer Button Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search name or mobile...") },
                leadingIcon = { Icon(Icons.Default.Search, "Search") },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Clear, "Clear")
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("search_field"),
                shape = RoundedCornerShape(28.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onAddCustomerClick,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("add_customer_button"),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = "Add Client",
                    tint = MaterialTheme.colorScheme.onSecondary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "ADD CLIENT",
                    color = MaterialTheme.colorScheme.onSecondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Customers List
        if (customersList.isEmpty()) {
            // Emptystate Design
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Group,
                        contentDescription = "No Clients",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Customers Found",
                        color = MutedSlate,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Tap the ADD CLIENT button to start",
                        color = MutedSlate.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .testTag("customers_lazy_column"),
                contentPadding = PaddingValues(bottom = 72.dp)
            ) {
                items(
                    items = customersList,
                    key = { it.customer.id }
                ) { item ->
                    val isSelected = item.customer.id == customerIdSelected
                    CustomerItemCard(
                        item = item,
                        isSelected = isSelected,
                        onClick = { onCustomerSelect(item.customer) },
                        onEdit = { onEditCustomerClick(item.customer) },
                        onDelete = { onDeleteCustomerClick(item.customer) }
                    )
                }
            }
        }
    }
}

// Customer Item inside list Card Component
@Composable
fun CustomerItemCard(
    item: CustomerWithBalance,
    isSelected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable(onClick = onClick)
            .testTag("customer_card_${item.customer.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circle visual avatar representing initial
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primary, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val initial = if (item.customer.name.isNotBlank()) item.customer.name.take(1).uppercase() else "C"
                Text(
                    text = initial,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Customer Name & Mobile number
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.customer.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Phone,
                        contentDescription = "Mobile",
                        tint = MutedSlate,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = item.customer.mobileNumber,
                        fontSize = 12.sp,
                        color = MutedSlate
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(end = 4.dp)
            ) {
                if (item.balance > 0) {
                    Text(
                        text = "₹${String.format("%.2f", item.balance)}",
                        color = LedgerGivenRed,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "They Owe you",
                        color = LedgerGivenRed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else if (item.balance < 0) {
                    val absBalance = kotlin.math.abs(item.balance)
                    Text(
                        text = "₹${String.format("%.2f", absBalance)}",
                        color = LedgerReceivedGreen,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Advance Got",
                        color = LedgerReceivedGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    Text(
                        text = "₹0.00",
                        color = MutedSlate,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Settled",
                        color = MutedSlate,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            // Quick actions buttons (Edit / Delete)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("edit_cust_${item.customer.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit customer details",
                        tint = MutedSlate.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("delete_cust_${item.customer.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remove Customer",
                        tint = LedgerGivenRed.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

// Right Pane / Separate Mobile Screen: Detailed Customer Ledger transactions histories.
@Composable
fun LedgerDetailPanel(
    customer: Customer,
    stats: CustomerWithBalance,
    transactions: List<TransactionEntry>,
    onBackClick: () -> Unit,
    isWideScreen: Boolean,
    onAddTransactionClick: (type: String) -> Unit,
    onDeleteTransactionClick: (TransactionEntry) -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Red Top Header bar with back key standard on Mobile
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Show back arrow keys on mobile only to maintain context
                if (!isWideScreen) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("ledger_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }

                // Customer general identity
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = customer.name,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Verified customer",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "Mobile: ${customer.mobileNumber}",
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // PDF Ledger Exporter
                Button(
                    onClick = {
                        PdfExporter.exportLedgerPdf(
                            context = context,
                            customer = customer,
                            transactions = transactions,
                            stats = stats
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("export_pdf_button"),
                    shape = RoundedCornerShape(19.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share Statement",
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "PDF STATEMENT",
                        color = MaterialTheme.colorScheme.onSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
        }

        // Active Client Cumulative Stats Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Net Outstanding",
                        fontSize = 11.sp,
                        color = MutedSlate
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "₹${String.format("%.2f", stats.balance)}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (stats.balance > 0) LedgerGivenRed else if (stats.balance < 0) LedgerReceivedGreen else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (stats.balance > 0) "They owe you" else if (stats.balance < 0) "Unapplied Advance" else "Balance is Clear",
                        fontSize = 9.sp,
                        color = if (stats.balance > 0) LedgerGivenRed else if (stats.balance < 0) LedgerReceivedGreen else MutedSlate,
                        fontWeight = FontWeight.Medium
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Gave (Lent): ₹${String.format("%.2f", stats.totalUdhaar)}",
                        fontSize = 11.sp,
                        color = LedgerGivenRed,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Got (Received): ₹${String.format("%.2f", stats.totalReceived)}",
                        fontSize = 11.sp,
                        color = LedgerReceivedGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Divider(color = MaterialTheme.colorScheme.surfaceVariant, thickness = 1.dp)

        // Title row representing transactions count
        Text(
            text = "TRANSACTION HISTORY (${transactions.size})",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MutedSlate,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
        )

        // Transactions History List
        if (transactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = "No Transactions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Transactions Found",
                        color = MutedSlate,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Add transactions using the buttons below",
                        color = MutedSlate.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("transactions_lazy_column"),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(
                    items = transactions,
                    key = { it.id }
                ) { txn ->
                    TransactionItemRow(
                        txn = txn,
                        onDeleteClick = { onDeleteTransactionClick(txn) }
                    )
                }
            }
        }

        // Two Primary Action Big Buttons at bottom bar
        Surface(
            tonalElevation = 8.dp,
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // RED GAVE Button
                Button(
                    onClick = { onAddTransactionClick("UDHAAR") },
                    colors = ButtonDefaults.buttonColors(containerColor = LedgerGivenRed),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("btn_gave_udhaar"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.ArrowOutward, contentDescription = "You Gave", tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "YOU GAVE (-)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Outward entry",
                            fontSize = 8.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }

                // GREEN GOT Button
                Button(
                    onClick = { onAddTransactionClick("PAISE_MILE") },
                    colors = ButtonDefaults.buttonColors(containerColor = LedgerReceivedGreen),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("btn_got_received"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CallReceived, contentDescription = "You Got", tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "YOU GOT (+)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Inward entry",
                            fontSize = 8.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

// Transaction Row View Item
@Composable
fun TransactionItemRow(
    txn: TransactionEntry,
    onDeleteClick: () -> Unit
) {
    val isUdhaar = txn.type == "UDHAAR"
    val backgroundTint = if (isUdhaar) LedgerGivenRedBg else LedgerReceivedGreenBg
    val arrowIcon = if (isUdhaar) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward
    val arrowColor = if (isUdhaar) LedgerGivenRed else LedgerReceivedGreen

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            .testTag("transaction_entry_${txn.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Direction Graphic indicator Symbol
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(backgroundTint, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = arrowIcon,
                    contentDescription = if (isUdhaar) "Gave" else "Got",
                    tint = arrowColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Date / Time particulars & Notes/Remark
            Column(modifier = Modifier.weight(1f)) {
                // Formatting Date
                val formattedTime = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(txn.date))
                Text(
                    text = formattedTime,
                    fontSize = 12.sp,
                    color = MutedSlate
                )
                Spacer(modifier = Modifier.height(2.dp))
                // Transaction explanation notes
                Text(
                    text = txn.notes.ifBlank { if (isUdhaar) "Lent Credit" else "Money Received" },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Amount Value
            Text(
                text = "₹${String.format("%.2f", txn.amount)}",
                color = arrowColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("txn_amount_text")
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Correction Delete Record Button
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("btn_delete_txn_${txn.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Delete transaction",
                    tint = LedgerGivenRed.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// Add/Edit Customer Dialog Modal Composable
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCustomerDialog(
    isEdit: Boolean,
    initialName: String,
    initialMobile: String,
    onDismiss: () -> Unit,
    onSave: (name: String, mobileNumber: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var mobileNumber by remember { mutableStateOf(initialMobile) }
    var nameError by remember { mutableStateOf(false) }
    var mobileError by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("add_customer_dialog_box")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = if (isEdit) "Edit Customer Info" else "Add New Customer",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Name Input field
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = false
                    },
                    label = { Text("Customer Name") },
                    leadingIcon = { Icon(Icons.Default.Person, "Name") },
                    isError = nameError,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_cust_name"),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
                if (nameError) {
                    Text(
                        text = "Name is required!",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Phone Mobile Input field
                OutlinedTextField(
                    value = mobileNumber,
                    onValueChange = { input ->
                        // Allow digits only to keep mobile numbers clean
                        mobileNumber = input.filter { it.isDigit() }
                        mobileError = false
                    },
                    label = { Text("Mobile Number") },
                    leadingIcon = { Icon(Icons.Default.Phone, "Mobile") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = mobileError,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_cust_mobile"),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
                if (mobileError) {
                    Text(
                        text = "Enter a valid Mobile Number",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Actions buttons Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Cancel")
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = {
                            var hasError = false
                            if (name.isBlank()) {
                                nameError = true
                                hasError = true
                            }
                            if (mobileNumber.length < 8) {
                                mobileError = true
                                  hasError = true
                            }

                            if (!hasError) {
                                onSave(name, mobileNumber)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_save_customer"),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Save",
                            tint = MaterialTheme.colorScheme.onSecondary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isEdit) "Update" else "Add",
                            color = MaterialTheme.colorScheme.onSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// Add transaction dialog modal view
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionDialog(
    customerName: String,
    transactionType: String,
    onDismiss: () -> Unit,
    onSave: (amount: Double, notes: String) -> Unit
) {
    val isUdhaar = transactionType == "UDHAAR"
    val themeColor = if (isUdhaar) LedgerGivenRed else LedgerReceivedGreen

    var amount by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("add_txn_dialog_box")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth()
            ) {
                // Header indicating client name
                Text(
                    text = if (isUdhaar) "GAVE (-) to $customerName" else "GOT (+) from $customerName",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColor,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Big Numerical Amount Input field
                OutlinedTextField(
                    value = amount,
                    onValueChange = { input ->
                        // Clean input so decimal dots are robustly handled
                        if (input.isEmpty() || input.toDoubleOrNull() != null || (input.count { it == '.' } <= 1 && input.all { it.isDigit() || it == '.' })) {
                            amount = input
                        }
                        amountError = false
                    },
                    label = { Text("Amount (₹)") },
                    leadingIcon = { Icon(Icons.Default.CurrencyRupee, "Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = amountError,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_txn_amount"),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = themeColor,
                        unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
                if (amountError) {
                    Text(
                        text = "Enter a valid non-zero amount",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Remark details explanation field
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Remark, Notes (optional)") },
                    placeholder = { Text("e.g. clothes, groceries, cash") },
                    leadingIcon = { Icon(Icons.Default.EditNote, "Remark") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_txn_notes"),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = themeColor,
                        unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Action buttons Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Cancel")
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = {
                            val parsed = amount.toDoubleOrNull()
                            if (parsed == null || parsed <= 0) {
                                amountError = true
                            } else {
                                onSave(parsed, notes)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColor),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_save_txn"),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Icon(Icons.Default.Check, "Save", tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Save",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(text = "Hello $name!", modifier = modifier)
}

@Composable
fun ThemeSelectorDialog(
    currentTheme: AppTheme,
    onThemeSelect: (AppTheme) -> Unit,
    onDismissRequest: () -> Unit
) {
    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("theme_selector_dialog")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = "Theme",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Select Ledger Theme",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Choose a visual style that suits your business",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))

                AppTheme.values().forEach { theme ->
                    val isSelected = theme == currentTheme
                    val themePrimaryColor = when (theme) {
                        AppTheme.LAL_KHATA -> RedLedgerPrimary
                        AppTheme.LAL_KHATA_DARK -> Color(0xFFFF7E7E)
                        AppTheme.NAVY_VYAPAAR -> NavyPrimary
                        AppTheme.HARI_GADDI -> EmeraldPrimary
                        AppTheme.CYBER_KHATA -> CyberPrimary
                    }
                    val themeBgColor = when (theme) {
                        AppTheme.LAL_KHATA -> TraditionCreamBg
                        AppTheme.LAL_KHATA_DARK -> Color(0xFF140808)
                        AppTheme.NAVY_VYAPAAR -> NavyBackdrop
                        AppTheme.HARI_GADDI -> EmeraldBackdrop
                        AppTheme.CYBER_KHATA -> CyberBg
                    }

                    Surface(
                        onClick = { onThemeSelect(theme) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                        border = BorderStroke(
                            width = 2.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .testTag("theme_option_${theme.name}")
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                // Theme color preview circles
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(themePrimaryColor, shape = CircleShape)
                                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .background(themeBgColor, shape = CircleShape)
                                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = theme.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            RadioButton(
                                selected = isSelected,
                                onClick = { onThemeSelect(theme) }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}


