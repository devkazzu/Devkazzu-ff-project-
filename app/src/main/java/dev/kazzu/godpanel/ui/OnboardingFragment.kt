package dev.kazzu.godpanel.ui

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.DevkazzuApp
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.databinding.FragmentOnboardingBinding

/**
 * Three-page first-run onboarding: brand intro → module overview →
 * overlay permission education. Skippable; completion is persisted.
 */
class OnboardingFragment : Fragment(), Destination {

    private var _binding: FragmentOnboardingBinding? = null
    private val binding get() = _binding!!

    private data class Page(val titleRes: Int, val bodyRes: Int)

    private val pages = listOf(
        Page(R.string.onboarding_page1_title, R.string.onboarding_page1_body),
        Page(R.string.onboarding_page2_title, R.string.onboarding_page2_body),
        Page(R.string.onboarding_page3_title, R.string.onboarding_page3_body)
    )

    private var index = 0

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOnboardingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        buildDots()
        showPage(0)
        binding.nextButton.setOnClickListener {
            if (index < pages.lastIndex) {
                showPage(index + 1)
            } else {
                finishOnboarding()
            }
        }
        binding.skipButton.setOnClickListener { finishOnboarding() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.brand_name)

    private fun showPage(position: Int) {
        index = position
        binding.pageTitle.setText(pages[position].titleRes)
        binding.pageBody.setText(pages[position].bodyRes)
        binding.nextButton.setText(
            if (position == pages.lastIndex) R.string.onboarding_start else R.string.onboarding_next
        )
        updateDots()
    }

    private fun buildDots() {
        binding.dots.removeAllViews()
        repeat(pages.size) {
            val dot = View(requireContext())
            val size = resources.getDimensionPixelSize(R.dimen.dot_size)
            val params = FrameLayout.LayoutParams(size, size).apply {
                marginStart = if (it == 0) 0 else size / 2
                marginEnd = size / 2
                gravity = Gravity.CENTER_VERTICAL
            }
            dot.layoutParams = params
            binding.dots.addView(dot)
        }
    }

    private fun updateDots() {
        for (i in 0 until binding.dots.childCount) {
            val dot = binding.dots.getChildAt(i)
            dot.setBackgroundColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (i == index) R.color.dk_red_primary else R.color.dk_stroke
                )
            )
        }
    }

    private fun finishOnboarding() {
        DevkazzuApp.container().settings.onboardingDone = true
        (activity as? MainActivity)?.showDashboard()
    }
}
