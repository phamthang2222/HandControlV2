package com.phamthang.base.presentation.home.collection

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.phamthang.base.R
import com.phamthang.base.core.base.BaseFragment
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.shareAll
import com.phamthang.base.core.extension.tap
import com.phamthang.base.core.ui.dialog.DialogDelete
import com.phamthang.base.databinding.FragmentCollectionBinding
import com.phamthang.base.domain.collection.MediaKind
import com.phamthang.base.presentation.home.HomeVM
import com.phamthang.base.presentation.player.PlayerActivity
import com.phamthang.base.presentation.player.mimeType
import dagger.hilt.android.AndroidEntryPoint
import java.io.File

/** The photos and videos that were saved in the app. */
@AndroidEntryPoint
class CollectionFragment : BaseFragment<CollectionVM, FragmentCollectionBinding>() {

    private val adapter = MediaAdapter(::onFileClick)
    private val homeViewModel by lazy { activityViewModel<HomeVM>() }

    private val closeSelection = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = viewModel.onSelectionClosed()
    }

    override fun createViewModel(): Class<CollectionVM> = CollectionVM::class.java

    override fun inflateBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentCollectionBinding = FragmentCollectionBinding.inflate(inflater, container, false)

    override fun initView() {
        with(binding) {
            rvMedia.adapter = adapter
            rvMedia.itemAnimator = null
            tvPhotoTab.tap { viewModel.onKindClick(MediaKind.PHOTO) }
            tvVideoTab.tap { viewModel.onKindClick(MediaKind.VIDEO) }
            toolbar.icBack.tap { viewModel.onSelectionClosed() }
            toolbar.tvAction.tap { viewModel.onSelectClick() }
            btnExplore.tap { homeViewModel.setNavigation(R.id.homeFragment) }
            btnDelete.tap { DialogDelete().safeShow(childFragmentManager) }
            btnShare.tap { shareSelected() }
        }
        DialogDelete.onConfirmed(this) { viewModel.onDeleteConfirmed() }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, closeSelection)
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState, action = ::render)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onDestroyView() {
        homeViewModel.setNavigationVisible(true)
        super.onDestroyView()
    }

    private fun onFileClick(file: File) {
        if (viewModel.uiState.value.isSelecting) {
            viewModel.onFileToggled(file)
        } else {
            startActivity(PlayerActivity.newIntent(requireContext(), file))
        }
    }

    private fun shareSelected() {
        val state = viewModel.uiState.value
        val isShared = state.selected.toList().shareAll(requireActivity(), state.kind.mimeType)
        if (!isShared) toast(R.string.share_failed)
    }

    private fun render(state: CollectionUiState) = with(binding) {
        val files = state.files
        val isSelecting = state.isSelecting
        toolbar.icBack.isVisible = isSelecting
        toolbar.tvTitle.setText(
            if (isSelecting && !state.isAllSelected) R.string.select else R.string.collection
        )
        toolbar.tvAction.isVisible = !files.isNullOrEmpty()
        toolbar.tvAction.setText(
            when {
                !isSelecting -> R.string.select
                state.isAllSelected -> R.string.unselect_all
                else -> R.string.select_all
            }
        )
        llTabs.isVisible = !isSelecting
        rvMedia.updatePadding(
            top = if (isSelecting) 0 else resources.getDimensionPixelSize(R.dimen.collection_top)
        )
        tvPhotoTab.isSelected = state.kind == MediaKind.PHOTO
        tvVideoTab.isSelected = state.kind == MediaKind.VIDEO
        llEmpty.isVisible = files != null && files.isEmpty()
        llSelection.isVisible = isSelecting
        btnDelete.isEnabled = state.selected.isNotEmpty()
        btnShare.isEnabled = state.selected.isNotEmpty()
        llSelection.alpha = if (state.selected.isEmpty()) DISABLED_ALPHA else 1f

        adapter.submitList(
            files.orEmpty().map { MediaItem(it, if (isSelecting) it in state.selected else null) }
        )
        closeSelection.isEnabled = isSelecting
        homeViewModel.setNavigationVisible(!isSelecting)
        if (state.hasDeleteFailed) {
            toast(R.string.delete_failed)
            viewModel.onDeleteFailureShown()
        }
    }

    private fun toast(message: Int) = Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()

    private companion object {
        const val DISABLED_ALPHA = 0.5f
    }
}
