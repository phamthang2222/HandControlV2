package com.phamthang.base.presentation.camera

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.ViewModelProvider
import com.phamthang.base.core.base.BaseAdapter
import com.phamthang.base.core.base.BaseBottomSheetFragment
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.databinding.DialogGesturesBinding
import com.phamthang.base.databinding.ItemGestureBinding
import com.phamthang.base.domain.hand.HandGesture
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The gestures that carry an effect. The ones that the camera sees right now are lit up. */
class GestureSheet : BaseBottomSheetFragment<DialogGesturesBinding>() {

    override fun setViewBinding(inflater: LayoutInflater, container: ViewGroup?): DialogGesturesBinding =
        DialogGesturesBinding.inflate(inflater, container, false)

    override fun initView() {
        val adapter = GestureAdapter()
        binding.rvGestures.adapter = adapter
        binding.rvGestures.itemAnimator = null
        val hands = ViewModelProvider(requireActivity())[CameraVM::class.java].hands
        collectLifecycleFlow(
            hands.map { poses -> poses.mapNotNull { it?.gesture }.toSet() }.distinctUntilChanged()
        ) { seen ->
            adapter.submitList(ORDER.map { GestureItem(it, isSeen = it in seen) })
        }
    }

    private companion object {
        val ORDER = listOf(
            HandGesture.OPEN_PALM,
            HandGesture.ONE_FINGER,
            HandGesture.TWO_FINGERS,
            HandGesture.FIST
        )
    }
}

private data class GestureItem(val gesture: HandGesture, val isSeen: Boolean)

private class GestureAdapter :
    BaseAdapter<ItemGestureBinding, GestureItem>(ItemGestureBinding::inflate) {

    override fun onBindData(binding: ItemGestureBinding, item: GestureItem, position: Int) {
        binding.imgGesture.setImageDrawable(item.gesture.picture(context))
        binding.imgGesture.isSelected = item.isSeen
        binding.tvGesture.setText(item.gesture.title)
    }

    override fun areItemsTheSame(oldItem: GestureItem, newItem: GestureItem) =
        oldItem.gesture == newItem.gesture

    override fun areContentsTheSame(oldItem: GestureItem, newItem: GestureItem) = oldItem == newItem
}
