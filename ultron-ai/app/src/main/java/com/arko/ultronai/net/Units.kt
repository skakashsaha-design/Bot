package com.arko.ultronai.net

object Units {
    // factor = how many base units are in one of this unit
    val categories: Map<String, Map<String, Double>> = linkedMapOf(
        "Length" to linkedMapOf("km" to 1000.0, "m" to 1.0, "cm" to 0.01, "mm" to 0.001, "mi" to 1609.344, "yd" to 0.9144, "ft" to 0.3048, "in" to 0.0254),
        "Weight" to linkedMapOf("kg" to 1.0, "g" to 0.001, "lb" to 0.45359237, "oz" to 0.028349523125),
        "Volume" to linkedMapOf("L" to 1.0, "mL" to 0.001, "US gal" to 3.785411784),
        "Speed" to linkedMapOf("m/s" to 1.0, "km/h" to 1.0 / 3.6, "mph" to 0.44704, "kn" to 0.514444),
        "Pressure" to linkedMapOf("hPa" to 1.0, "mbar" to 1.0, "kPa" to 10.0, "mmHg" to 1.333223684, "inHg" to 33.8638866667),
        "Temperature" to linkedMapOf("C" to 1.0, "F" to 1.0, "K" to 1.0)
    )

    fun convert(category: String, from: String, to: String, v: Double): Double {
        if (category == "Temperature") {
            val c = when (from) {
                "F" -> (v - 32.0) * 5.0 / 9.0
                "K" -> v - 273.15
                else -> v
            }
            return when (to) {
                "F" -> c * 9.0 / 5.0 + 32.0
                "K" -> c + 273.15
                else -> c
            }
        }
        val m = categories[category] ?: return v
        val f = m[from] ?: return v
        val t = m[to] ?: return v
        return v * f / t
    }

    fun cToUser(c: Double, unit: String): Double = if (unit == "F") c * 9.0 / 5.0 + 32.0 else c
    fun kmhToUser(v: Double, unit: String): Double = convert("Speed", "km/h", unit, v)
    fun hpaToUser(v: Double, unit: String): Double = convert("Pressure", "hPa", unit, v)
}
