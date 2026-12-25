package jp.androidindielab.watercalc

import android.content.Context
import jp.androidindielab.watercalc.calc.InputField
import jp.androidindielab.watercalc.calc.MeasureUnit

internal class UnitPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("watercalc.units", Context.MODE_PRIVATE)

    fun load(calculatorId: String, field: InputField): MeasureUnit {
        val saved = preferences.getString("$calculatorId.${field.key}", null)
        return field.units.firstOrNull { it.name == saved } ?: field.units.first()
    }

    fun save(calculatorId: String, field: InputField, unit: MeasureUnit) {
        preferences.edit().putString("$calculatorId.${field.key}", unit.name).apply()
    }
}
