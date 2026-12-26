package com.phamthang.base.core.ui.dialog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.setFragmentResult
import com.phamthang.base.core.base.BaseDialogFragment
import com.phamthang.base.core.extension.tap
import com.phamthang.base.databinding.DialogDeleteBinding

/** Asks before something is deleted. */
class DialogDelete : BaseDialogFragment<DialogDeleteBinding>() {

    override val isDialogCancelable: Boolean = true

    override fun getViewBinding(inflater: LayoutInflater, container: ViewGroup?): DialogDeleteBinding =
        DialogDeleteBinding.inflate(inflater, container, false)

    override fun initView() = Unit

    override fun bindView() {
        binding.btnCancel.tap { dismissDialog() }
        binding.btnDelete.tap {
            setFragmentResult(REQUEST_KEY, Bundle.EMPTY)
            dismissDialog()
        }
    }

    companion object {
        private const val REQUEST_KEY = "DialogDelete"

        fun onConfirmed(activity: FragmentActivity, action: () -> Unit) =
            activity.supportFragmentManager
                .setFragmentResultListener(REQUEST_KEY, activity) { _, _ -> action() }

        /** For a dialog that is shown with the fragment's childFragmentManager. */
        fun onConfirmed(fragment: Fragment, action: () -> Unit) =
            fragment.childFragmentManager
                .setFragmentResultListener(REQUEST_KEY, fragment.viewLifecycleOwner) { _, _ -> action() }
    }
}
