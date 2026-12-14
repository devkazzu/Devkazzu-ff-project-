package dev.kazzu.godpanel.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.DevkazzuApp
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.databinding.ActivityMainBinding

/**
 * Single-activity host: splash → onboarding gate → dashboard, with detail
 * fragments pushed onto the back stack. Every toolbar title and back arrow
 * is driven by the current destination.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val settings get() = DevkazzuApp.container().settings

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        setTheme(DevkazzuApp.container().themeManager.currentTheme())
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (supportFragmentManager.backStackEntryCount > 0) {
                    supportFragmentManager.popBackStack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        if (savedInstanceState == null) {
            val first = if (settings.onboardingDone) {
                DashboardFragment()
            } else {
                OnboardingFragment()
            }
            supportFragmentManager.beginTransaction()
                .replace(R.id.container, first)
                .commit()
        }

        supportFragmentManager.addOnBackStackChangedListener {
            val current = supportFragmentManager.findFragmentById(R.id.container)
            val title = (current as? Destination)?.toolbarTitle()
                ?: getString(R.string.nav_dashboard)
            binding.toolbar.title = title
            binding.toolbar.navigationIcon =
                if (supportFragmentManager.backStackEntryCount > 0) {
                    androidx.appcompat.content.res.AppCompatResources.getDrawable(
                        this, R.drawable.ic_nav_back
                    )
                } else null
        }
    }

    /** Replaces the container with [fragment], pushing it onto the back stack. */
    fun openDestination(fragment: Fragment, addToBackStack: Boolean = true) {
        val transaction = supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                R.anim.fragment_fade_in, R.anim.fragment_fade_out,
                R.anim.fragment_fade_in, R.anim.fragment_fade_out
            )
            .replace(R.id.container, fragment)
        if (addToBackStack) transaction.addToBackStack(null)
        transaction.commit()
    }

    /** Shows the dashboard as the root screen (used after onboarding). */
    fun showDashboard() {
        supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        openDestination(DashboardFragment(), addToBackStack = false)
        binding.toolbar.title = getString(R.string.nav_dashboard)
        binding.toolbar.navigationIcon = null
    }

    /** Opens the overlay permission screen. */
    fun openPermissionScreen() {
        startActivity(Intent(this, PermissionActivity::class.java))
    }

    fun setToolbarTitle(title: CharSequence) {
        binding.toolbar.title = title
    }
}

/** Implemented by every screen that supplies its own toolbar title. */
interface Destination {
    fun toolbarTitle(): String
}
