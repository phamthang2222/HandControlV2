package com.phamthang.base.presentation.camera

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.setFragmentResult
import androidx.lifecycle.ViewModelProvider
import com.phamthang.base.R
import com.phamthang.base.core.base.BaseAdapter
import com.phamthang.base.core.base.BaseBottomSheetFragment
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.visibleOrGone
import com.phamthang.base.databinding.DialogSoundsBinding
import com.phamthang.base.databinding.ItemSoundBinding
import com.phamthang.base.domain.sound.Sound
import com.phamthang.base.presentation.feature.ListUiState
import dagger.hilt.android.AndroidEntryPoint

/**
 * The list of music to record with. Choosing the current one again turns the music off.
 *
 * isCancel has to be given: the class that Hilt puts in between has no default arguments.
 */
@AndroidEntryPoint
class SoundSheet : BaseBottomSheetFragment<DialogSoundsBinding>(isCancel = true) {

    private val viewModel by lazy { ViewModelProvider(this)[SoundVM::class.java] }

    override fun setViewBinding(inflater: LayoutInflater, container: ViewGroup?): DialogSoundsBinding =
        DialogSoundsBinding.inflate(inflater, container, false)

    override fun initView() {
        val chosenId = arguments?.getString(KEY_ID)
        val adapter = SoundAdapter { sound ->
            val isOff = sound.id == chosenId
            setFragmentResult(
                REQUEST_KEY,
                if (isOff) bundleOf() else bundleOf(KEY_ID to sound.id, KEY_NAME to sound.name, KEY_URI to sound.uri)
            )
            safeDismiss()
        }
        binding.rvSounds.adapter = adapter
        collectLifecycleFlow(viewModel.uiState) { state ->
            when (state) {
                ListUiState.Loading -> Unit
                is ListUiState.Ready -> adapter.submitList(
                    state.items.map { SoundItem(it, isChosen = it.id == chosenId) }
                )

                ListUiState.Failed ->
                    Toast.makeText(requireContext(), R.string.load_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    companion object {
        private const val REQUEST_KEY = "SoundSheet"
        private const val KEY_ID = "id"
        private const val KEY_NAME = "name"
        private const val KEY_URI = "uri"

        fun newInstance(chosenId: String?): SoundSheet =
            SoundSheet().apply { arguments = bundleOf(KEY_ID to chosenId) }

        /** Calls [action] with the chosen sound, or with null when the music is turned off. */
        fun onChosen(activity: FragmentActivity, action: (Sound?) -> Unit) {
            activity.supportFragmentManager.setFragmentResultListener(REQUEST_KEY, activity) { _, result ->
                val id = result.getString(KEY_ID)
                val name = result.getString(KEY_NAME)
                val uri = result.getString(KEY_URI)
                action(if (id != null && name != null && uri != null) Sound(id, name, uri) else null)
            }
        }
    }
}

private data class SoundItem(val sound: Sound, val isChosen: Boolean)

private class SoundAdapter(
    private val onClick: (Sound) -> Unit
) : BaseAdapter<ItemSoundBinding, SoundItem>(ItemSoundBinding::inflate) {

    override fun onBindData(binding: ItemSoundBinding, item: SoundItem, position: Int) {
        binding.tvSound.text = item.sound.name
        binding.imgChosen.visibleOrGone(item.isChosen)
    }

    override fun onItemClickListener(item: SoundItem) = onClick(item.sound)

    override fun areItemsTheSame(oldItem: SoundItem, newItem: SoundItem) =
        oldItem.sound.id == newItem.sound.id

    override fun areContentsTheSame(oldItem: SoundItem, newItem: SoundItem) = oldItem == newItem
}
