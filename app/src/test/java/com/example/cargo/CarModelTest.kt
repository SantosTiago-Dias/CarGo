package com.example.cargo

import com.example.cargo.ui.Model.Car
import com.example.cargo.ui.Model.Tier
import com.example.cargo.ui.Model.groupByCar
import com.example.cargo.ui.Model.groupKey
import com.example.cargo.ui.Model.isRareOrBetter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarModelTest {

    private fun car(id: Int, brand: String, model: String) =
        Car(id = id, brand = brand, model = model, rarity = Tier.COMMON)

    @Test
    fun groupKey_ignoresCaseAndSpaces() {
        assertEquals(car(1, "Toyota", "Corolla").groupKey, car(2, " toyota ", "COROLLA ").groupKey)
    }

    @Test
    fun groupByCar_keepsNewestFirstOrder() {
        val cars = listOf(
            car(5, "Toyota", "Corolla"),
            car(4, "BMW", "M3"),
            car(3, "toyota", "corolla"),
        )
        val groups = cars.groupByCar()
        assertEquals(2, groups.size)
        assertEquals(5, groups[0].latest.id)
        assertEquals(2, groups[0].count)
        assertEquals(4, groups[1].latest.id)
    }

    @Test
    fun rareOrBetter() {
        assertFalse(Tier.UNCOMMON.isRareOrBetter())
        assertTrue(Tier.RARE.isRareOrBetter())
        assertTrue(Tier.LEGENDARY.isRareOrBetter())
    }

    @Test
    fun car_hasNoArgConstructor_forFirestore() {
        // Firestore's toObjects(Car::class.java) needs it; without it cloud restore silently fails
        Car::class.java.getDeclaredConstructor()
    }
}
