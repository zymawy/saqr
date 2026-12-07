package app.saqr.probe

import android.app.Activity
import android.car.Car
import android.car.VehiclePropertyIds
import android.car.hardware.property.CarPropertyManager
import android.os.Bundle
import android.util.Log

// ponytail: throwaway probe, dumps every car property and whether this app can read it. Delete after use.
class ProbeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val car = Car.createCar(this)
        val cpm = car.getCarManager(Car.PROPERTY_SERVICE) as CarPropertyManager
        val configs = cpm.propertyList
        Log.i(TAG, "BEGIN readable configs=${configs.size}")
        for (c in configs) {
            val name = VehiclePropertyIds.toString(c.propertyId)
            val areas: IntArray = if (c.areaIds.isEmpty()) intArrayOf(0) else c.areaIds
            for (area in areas) {
                val v = try { cpm.getProperty<Any>(c.propertyId, area)?.value?.let(::fmt) ?: "null" } catch (e: Exception) { "ERR ${e.javaClass.simpleName}" }
                Log.i(TAG, "PROP $name id=0x${Integer.toHexString(c.propertyId)} area=0x${Integer.toHexString(area)} access=${c.access} value=$v")
            }
        }
        Log.i(TAG, "END")
        car.disconnect()
        finish()
    }

    private fun fmt(v: Any): String = when (v) {
        is Array<*> -> v.joinToString(",", "[", "]")
        is FloatArray -> v.joinToString(",", "[", "]")
        is IntArray -> v.joinToString(",", "[", "]")
        is LongArray -> v.joinToString(",", "[", "]")
        is ByteArray -> "bytes(${v.size})"
        else -> v.toString()
    }

    companion object { const val TAG = "SAQRPROBE" }
}
