package dev.kazzu.godpanel.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.databinding.FragmentAboutBinding

/** About screen: version, module list, fair-play statement and repo link. */
class AboutFragment : Fragment(), Destination {

    private var _binding: FragmentAboutBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAboutBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val info = requireContext().packageManager.getPackageInfo(requireContext().packageName, 0)
        val versionCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)
        binding.versionText.text = getString(
            R.string.about_version, info.versionName ?: "1.0.0"
        ) + "  ·  " + getString(R.string.about_build, versionCode.toInt())

        binding.repoButton.setOnClickListener {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://github.com/devkazzu/Devkazzu-ff-project-")
            )
            runCatching { startActivity(intent) }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_about)
}
