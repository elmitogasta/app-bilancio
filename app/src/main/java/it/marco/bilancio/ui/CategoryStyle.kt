package it.marco.bilancio.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** Icona e colore di una categoria. */
data class CategoryStyle(val key: String, val icon: ImageVector, val color: Color)

object CategoryStyles {
    val ALL: List<CategoryStyle> = listOf(
        CategoryStyle("cart", Icons.Filled.ShoppingCart, Color(0xFF39FF14)),
        CategoryStyle("fuel", Icons.Filled.LocalGasStation, Color(0xFF00E5FF)),
        CategoryStyle("bulb", Icons.Filled.Lightbulb, Color(0xFFFFD166)),
        CategoryStyle("car", Icons.Filled.DirectionsCar, Color(0xFFB388FF)),
        CategoryStyle("person", Icons.Filled.Person, Color(0xFFFF4FA3)),
        CategoryStyle("child", Icons.Filled.ChildCare, Color(0xFFFF9F1C)),
        CategoryStyle("pharmacy", Icons.Filled.LocalPharmacy, Color(0xFF69F0AE)),
        CategoryStyle("pets", Icons.Filled.Pets, Color(0xFFFFAB91)),
        CategoryStyle("clothes", Icons.Filled.Checkroom, Color(0xFFEA80FC)),
        CategoryStyle("subscriptions", Icons.Filled.Subscriptions, Color(0xFF82B1FF)),
        CategoryStyle("shield", Icons.Filled.Security, Color(0xFF80DEEA)),
        CategoryStyle("tools", Icons.Filled.Handyman, Color(0xFFFFE57F)),
        CategoryStyle("bus", Icons.Filled.DirectionsBus, Color(0xFF64FFDA)),
        CategoryStyle("gift", Icons.Filled.CardGiftcard, Color(0xFFFF8A80)),
        CategoryStyle("more", Icons.Filled.MoreHoriz, Color(0xFF90A4AE)),
        CategoryStyle("restaurant", Icons.Filled.Restaurant, Color(0xFFFFB74D)),
        CategoryStyle("cafe", Icons.Filled.LocalCafe, Color(0xFFBCAAA4)),
        CategoryStyle("school", Icons.Filled.School, Color(0xFF4FC3F7)),
        CategoryStyle("sport", Icons.Filled.SportsSoccer, Color(0xFFAED581)),
        CategoryStyle("fitness", Icons.Filled.FitnessCenter, Color(0xFFF06292)),
        CategoryStyle("travel", Icons.Filled.Flight, Color(0xFF4DD0E1)),
        CategoryStyle("movie", Icons.Filled.Movie, Color(0xFFCE93D8)),
        CategoryStyle("tech", Icons.Filled.Computer, Color(0xFF90CAF9)),
        CategoryStyle("phone", Icons.Filled.Phone, Color(0xFFA5D6A7)),
        CategoryStyle("beauty", Icons.Filled.Spa, Color(0xFFF8BBD0)),
        CategoryStyle("party", Icons.Filled.Celebration, Color(0xFFFFCC80)),
        CategoryStyle("savings", Icons.Filled.Savings, Color(0xFFC5E1A5)),
        CategoryStyle("receipt", Icons.Filled.Receipt, Color(0xFFB0BEC5)),
        CategoryStyle("repair", Icons.Filled.Build, Color(0xFFFFCA28)),
        CategoryStyle("generic", Icons.Filled.Category, Color(0xFF80CBC4))
    )

    private val BY_KEY = ALL.associateBy { it.key }

    fun of(key: String): CategoryStyle = BY_KEY[key] ?: BY_KEY.getValue("generic")
}
