package com.duitflow.pro.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector

object IconRegistry {
    val allIcons: List<Pair<String, ImageVector>> = listOf(
        "restaurant" to Icons.Rounded.Restaurant,
        "directions_car" to Icons.Rounded.DirectionsCar,
        "receipt_long" to Icons.AutoMirrored.Rounded.ReceiptLong,
        "shopping_bag" to Icons.Rounded.ShoppingBag,
        "movie" to Icons.Rounded.Movie,
        "favorite" to Icons.Rounded.Favorite,
        "trending_up" to Icons.AutoMirrored.Rounded.TrendingUp,
        "payments" to Icons.Rounded.Payments,
        "work" to Icons.Rounded.Work,
        "savings" to Icons.Rounded.Savings,
        "home" to Icons.Rounded.Home,
        "flight" to Icons.Rounded.Flight,
        "school" to Icons.Rounded.School,
        "pets" to Icons.Rounded.Pets,
        "wallet" to Icons.Rounded.Wallet,
        "account_balance" to Icons.Rounded.AccountBalance,
        "credit_card" to Icons.Rounded.CreditCard,
        "receipt" to Icons.Rounded.Receipt,
        "category" to Icons.Rounded.Category
    )

    fun resolve(key: String): ImageVector {
        return allIcons.firstOrNull { it.first == key }?.second ?: Icons.Rounded.Category
    }
}
