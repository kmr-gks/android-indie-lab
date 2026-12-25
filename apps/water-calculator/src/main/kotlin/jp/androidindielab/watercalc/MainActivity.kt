package jp.androidindielab.watercalc

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import jp.androidindielab.gameui.fitGameScreen
import jp.androidindielab.gameui.gameHeading

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = gameHeading(Color.BLACK).apply { setText(R.string.app_name) }
        fitGameScreen(title, Color.WHITE)
    }
}
