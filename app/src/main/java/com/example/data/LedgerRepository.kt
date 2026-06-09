package com.example.data

import kotlinx.coroutines.flow.Flow

class LedgerRepository(private val ledgerDao: LedgerDao) {
    val allCustomers: Flow<List<Customer>> = ledgerDao.getAllCustomers()
    val allTransactions: Flow<List<TransactionEntry>> = ledgerDao.getAllTransactions()

    fun getTransactionsForCustomer(customerId: Int): Flow<List<TransactionEntry>> {
        return ledgerDao.getTransactionsByCustomerId(customerId)
    }

    suspend fun getCustomerById(customerId: Int): Customer? {
        return ledgerDao.getCustomerById(customerId)
    }

    suspend fun addCustomer(customer: Customer): Long {
        return ledgerDao.insertCustomer(customer)
    }

    suspend fun updateCustomer(customer: Customer) {
        ledgerDao.updateCustomer(customer)
    }

    suspend fun deleteCustomer(customerId: Int) {
        ledgerDao.deleteTransactionsByCustomerId(customerId)
        ledgerDao.deleteCustomerById(customerId)
    }

    suspend fun addTransaction(transaction: TransactionEntry): Long {
        return ledgerDao.insertTransaction(transaction)
    }

    suspend fun deleteTransaction(transactionId: Int) {
        ledgerDao.deleteTransactionById(transactionId)
    }
}
