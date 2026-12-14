package dev.kazzu.godpanel.ui.modules

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import dev.kazzu.godpanel.DevkazzuApp
import dev.kazzu.godpanel.R
import dev.kazzu.godpanel.core.DpiCalculator
import dev.kazzu.godpanel.data.SensitivityProfile
import dev.kazzu.godpanel.data.SensitivityRepository
import dev.kazzu.godpanel.databinding.DialogProfileEditBinding
import dev.kazzu.godpanel.databinding.FragmentSensitivityBinding
import dev.kazzu.godpanel.databinding.ItemProfileBinding
import dev.kazzu.godpanel.ui.Destination
import java.util.Locale
import java.util.UUID

/**
 * Sensitivity profile library: create, edit, duplicate-to-clipboard and
 * delete presets. Derived metrics (eDPI, cm/360) update live in the editor.
 */
class SensitivityFragment : Fragment(), Destination {

    private var _binding: FragmentSensitivityBinding? = null
    private val binding get() = _binding!!

    private val repository: SensitivityRepository
        get() = DevkazzuApp.container().sensitivity

    private lateinit var adapter: ProfileAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSensitivityBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = ProfileAdapter(
            onClick = { profile -> showEditor(profile) },
            onDelete = { profile -> confirmDelete(profile) },
            onCopy = { profile -> copyToClipboard(profile) }
        )
        binding.profileList.layoutManager = LinearLayoutManager(requireContext())
        binding.profileList.adapter = adapter
        binding.addButton.setOnClickListener { showEditor(null) }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun toolbarTitle(): String = getString(R.string.module_sensitivity)

    private fun refresh() {
        val items = repository.getAll()
        adapter.submit(items)
        binding.emptyState.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        binding.profileList.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun showEditor(existing: SensitivityProfile?) {
        val dialogBinding = DialogProfileEditBinding.inflate(layoutInflater)
        val isEdit = existing != null

        dialogBinding.inputName.setText(existing?.name ?: "")
        dialogBinding.inputGame.setText(existing?.game ?: "")
        dialogBinding.inputDpi.setText(existing?.dpi?.toString() ?: "800")
        dialogBinding.inputSens.setText(
            existing?.sensitivity?.let { format(it) } ?: "1.000"
        )
        dialogBinding.inputYaw.setText(existing?.yaw?.let { format(it) } ?: "0.022")
        dialogBinding.inputAds.setText(existing?.adsSensitivity?.let { format(it) } ?: "1.000")
        dialogBinding.inputNotes.setText(existing?.notes ?: "")

        val updateDerived = {
            val dpi = dialogBinding.inputDpi.text?.toString()?.toIntOrNull()
            val sens = dialogBinding.inputSens.text?.toString()?.toDoubleOrNull()
            val yaw = dialogBinding.inputYaw.text?.toString()?.toDoubleOrNull()
                ?: DpiCalculator.DEFAULT_YAW
            dialogBinding.derivedText.text = if (dpi != null && sens != null && sens > 0 && dpi > 0) {
                getString(
                    R.string.sens_derived,
                    DpiCalculator.eDpi(dpi, sens),
                    DpiCalculator.cmPer360(dpi, sens, yaw)
                )
            } else {
                getString(R.string.dpi_invalid)
            }
        }
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = updateDerived()
        }
        listOf(
            dialogBinding.inputDpi, dialogBinding.inputSens, dialogBinding.inputYaw
        ).forEach { it.addTextChangedListener(watcher) }
        updateDerived()

        AlertDialog.Builder(requireContext())
            .setTitle(if (isEdit) R.string.sens_edit else R.string.sens_add)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.sens_save) { _, _ -> save(existing, dialogBinding) }
            .setNegativeButton(R.string.sens_cancel, null)
            .show()
    }

    private fun save(existing: SensitivityProfile?, dialogBinding: DialogProfileEditBinding) {
        val name = dialogBinding.inputName.text?.toString()?.trim().orEmpty()
        if (name.isEmpty()) {
            dialogBinding.inputName.error = getString(R.string.sens_name_required)
            return
        }
        val dpi = dialogBinding.inputDpi.text?.toString()?.toIntOrNull() ?: 800
        val sens = dialogBinding.inputSens.text?.toString()?.toDoubleOrNull() ?: 1.0
        val yaw = dialogBinding.inputYaw.text?.toString()?.toDoubleOrNull()
            ?: DpiCalculator.DEFAULT_YAW
        val ads = dialogBinding.inputAds.text?.toString()?.toDoubleOrNull() ?: 1.0

        repository.save(
            SensitivityProfile(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = name,
                game = dialogBinding.inputGame.text?.toString()?.trim().orEmpty(),
                dpi = dpi.coerceIn(100, 25_600),
                sensitivity = sens.coerceIn(0.001, 100.0),
                yaw = yaw.coerceIn(0.001, 1.0),
                adsSensitivity = ads.coerceIn(0.01, 10.0),
                notes = dialogBinding.inputNotes.text?.toString()?.trim().orEmpty()
            )
        )
        refresh()
    }

    private fun confirmDelete(profile: SensitivityProfile) {
        AlertDialog.Builder(requireContext())
            .setMessage(getString(R.string.sens_delete_confirm, profile.name))
            .setPositiveButton(R.string.sens_delete) { _, _ ->
                repository.delete(profile.id)
                refresh()
            }
            .setNegativeButton(R.string.sens_cancel, null)
            .show()
    }

    private fun copyToClipboard(profile: SensitivityProfile) {
        val clipboard = requireContext()
            .getSystemService(android.content.ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(profile.name, profile.toJson().toString()))
        android.widget.Toast.makeText(
            requireContext(), R.string.sens_copied, android.widget.Toast.LENGTH_SHORT
        ).show()
    }

    private fun format(value: Double): String =
        String.format(Locale.US, "%s", if (value == value.toLong().toDouble()) {
            String.format(Locale.US, "%.0f", value)
        } else {
            String.format(Locale.US, "%.3f", value)
        })

    private class ProfileAdapter(
        val onClick: (SensitivityProfile) -> Unit,
        val onDelete: (SensitivityProfile) -> Unit,
        val onCopy: (SensitivityProfile) -> Unit
    ) : RecyclerView.Adapter<ProfileAdapter.Holder>() {

        private val items = mutableListOf<SensitivityProfile>()

        fun submit(newItems: List<SensitivityProfile>) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        class Holder(val vb: ItemProfileBinding) : RecyclerView.ViewHolder(vb.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
            Holder(ItemProfileBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = items[position]
            val vb = holder.vb
            vb.profileName.text = item.name
            vb.profileMeta.text = listOf(item.game, "${item.dpi} DPI", formatSens(item.sensitivity))
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            vb.profileDerived.text = String.format(
                Locale.US, "eDPI %.1f · cm/360 %.2f cm", item.eDpi(), item.cmPer360()
            )
            vb.root.setOnClickListener { onClick(item) }
            vb.deleteButton.setOnClickListener { onDelete(item) }
            vb.copyButton.setOnClickListener { onCopy(item) }
        }

        private fun formatSens(value: Double): String =
            String.format(Locale.US, "%.3f", value)
    }
}
