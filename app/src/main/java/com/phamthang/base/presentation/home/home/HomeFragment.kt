package com.phamthang.base.presentation.home.home

import android.view.LayoutInflater
import android.view.ViewGroup
import com.phamthang.base.core.base.BaseBindingFragment
import com.phamthang.base.core.extension.tap
import com.phamthang.base.databinding.FragmentHomeBinding
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.presentation.character.CharacterListActivity
import com.phamthang.base.presentation.effect.EffectListActivity
import com.phamthang.base.presentation.template.TemplateListActivity

class HomeFragment : BaseBindingFragment<FragmentHomeBinding>() {
    override fun inflateBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentHomeBinding = FragmentHomeBinding.inflate(inflater, container, false)

    override fun initView() {
        binding.cardHandTracking.tap {
            startActivity(TemplateListActivity.newIntent(requireContext(), TemplateKind.HAND_TRACKING))
        }
        binding.cardEffectControl.tap {
            showActivity(EffectListActivity::class.java, null)
        }
        binding.cardReverseEffects.tap {
            startActivity(TemplateListActivity.newIntent(requireContext(), TemplateKind.REVERSE_EFFECTS))
        }
        binding.cardFingerCharacter.tap {
            showActivity(CharacterListActivity::class.java, null)
        }
    }
}
