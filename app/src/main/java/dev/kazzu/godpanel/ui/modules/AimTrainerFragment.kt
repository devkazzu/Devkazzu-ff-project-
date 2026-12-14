package dev.kazzu.godpanel.ui.modules

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.DevkazzuApp
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.AimSessionResult
import dev.kazzu.godpanel.databinding.FragmentAimTrainerBinding
import dev.kazzu.godpanel.ui.Destination
import java.util.Locale

/**
 * Aim Training mini tool: a standalone reflex trainer with configurable
 * session length and target size, live HUD and persistent best score.
 */
class AimTrainerFragment : Fragment(), Destination {

    private var _binding: FragmentAimTrainerBinding? = null
    private val binding get() = _binding!!

    private var sessionDurationMs: Long = 30_000
    private var targetRadius = 0.07

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAimTrainerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = binding
        val settings = DevkazzuApp.container().settings

        b.durationGroup.check(R.id.dur30)
        b.sizeGroup.check(R.id.sizeMedium)
        updateBestScore()

        b.durationGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                sessionDurationMs = when (checkedId) {
                    R.id.dur15 -> 15_000
                    R.id.dur60 -> 60_000
                    else -> 30_000
                }
                b.hudTime.text = getString(R.string.aim_seconds, sessionDurationMs / 1000)
            }
        }
        b.sizeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                targetRadius = when (checkedId) {
                    R.id.sizeSmall -> 0.05
                    R.id.sizeLarge -> 0.10
                    else -> 0.07
                }
            }
        }

        b.trainerView.onFrame = { renderHud() }
        b.trainerView.onSessionEnded = { finishSession() }

        b.startButton.setOnClickListener {
            if (b.trainerView.engine.isRunning) {
                finishSession()
            } else {
                b.trainerView.prepareSession(targetRadius)
                b.trainerView.startSession(sessionDurationMs)
                b.startButton.setText(R.string.aim_stop)
                b.hudTime.text = getString(R.string.aim_seconds, sessionDurationMs / 1000)
            }
        }

        b.hudTime.text = getString(R.string.aim_seconds, sessionDurationMs / 1000)
        b.trainerView.setIdleMessage(getString(R.string.aim_start))
    }

    override fun onStop() {
        super.onStop()
        // Abandon a running session when leaving the screen.
        if (_binding?.trainerView?.engine?.isRunning == true) finishSession()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_aim)

    private fun renderHud() {
        val b = _binding ?: return
        val engine = b.trainerView.engine
        b.hudScore.text = engine.score.toString()
        val total = engine.hits + engine.misses
        b.hudAccuracy.text = if (total == 0) "—"
        else String.format(Locale.US, "%d%%", engine.hits * 100 / total)
        b.hudReaction.text = if (engine.hits == 0) "—" else {
            val avg = engine.reactionAverageMs()
            String.format(Locale.US, "%dms", avg.toInt())
        }
        b.hudTime.text = getString(
            R.string.aim_seconds, (b.trainerView.engine.remainingMs(
                android.os.SystemClock.uptimeMillis()
            ) / 1000).toInt()
        )
    }

    private fun finishSession() {
        val b = _binding ?: return
        val result = b.trainerView.finishSession() ?: return
        b.startButton.setText(R.string.aim_start)

        val settings = DevkazzuApp.container().settings
        val isBest = result.score > settings.aimBestScore
        if (isBest) settings.aimBestScore = result.score
        updateBestScore()

        b.trainerView.setIdleMessage(getString(R.string.aim_start))
        renderResult(result, isBest)
    }

    private fun renderResult(result: AimSessionResult, isBest: Boolean) {
        if (!isAdded) return
        val message = buildString {
            append(getString(R.string.aim_result_line, result.score, result.hits, result.accuracy))
            append('\n')
            append(
                getString(
                    R.string.aim_result_reaction,
                    result.averageReactionMs, result.bestReactionMs
                )
            )
            append('\n')
            append("Streak: ${result.bestStreak} · Shots: ${result.totalShots}")
            if (isBest) append('\n').append("★ New personal best!")
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.aim_result_title)
            .setMessage(message)
            .setPositiveButton(R.string.aim_play_again, null)
            .setNegativeButton(R.string.common_close, null)
            .show()
    }

    private fun updateBestScore() {
        val best = DevkazzuApp.container().settings.aimBestScore
        binding.bestScoreText.text = getString(R.string.aim_best, best)
    }
}
