package ru.pkozlov.brackets.app.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction as jdbcTransaction

suspend fun <T> suspendTransaction(block: suspend JdbcTransaction.() -> T): T =
    withContext(Dispatchers.IO) { jdbcTransaction(statement = block) }