package dev.kazzu.godpanel.ui

import android.os.Bundle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.appcompat.app.AppCompatActivity
import dev.kazzu.godpanel.databinding.ActivityMainBinding

/**
 * Launcher activity. The full dashboard UI is installed in a later step;
 * this shell validates the theme, view binding and splash screen pipeline.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.brandTitle.text = getString(dev.kazzu.godpanel.R.string.app_name)
    }
}
