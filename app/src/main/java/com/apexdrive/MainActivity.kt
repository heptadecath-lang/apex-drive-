package com.apexdrive

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = TextView(this).apply {
            text = "Apex Drive"
            textSize = 24f
            gravity = android.view.Gravity.CENTER
        }
        setContentView(label)
    }
}
