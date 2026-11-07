package com.example.cargo.ui.fragment

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.cargo.MainActivity
import com.example.cargo.databinding.FragmentProfileBinding
import com.example.cargo.ui.activity.LoginActivity
import com.example.cargo.ui.data.AuthRepository


class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: AuthRepository

    override fun onCreateView(inflater: LayoutInflater,container: ViewGroup?,savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = AuthRepository(requireContext())

        val user = auth.getCurrentUser()

        binding.tvName.text = user?.username ?: "-"
        binding.tvEmail.text = user?.email ?: "-"
        binding.tvLevelValue.text = user?.level.toString() ?: "-"
        binding.tvXpProgress.text = (user?.progress.toString() + "/500xp") ?: "-"


        binding.xpProgressBar.progress = user?.progress ?: 0

        binding.btnLogout.setOnClickListener {
            auth.logout()
            Toast.makeText(requireContext(), "Logged out", Toast.LENGTH_SHORT).show()

            val intent = Intent(requireContext(), LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            requireActivity().finish()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // avoid memory leaks
    }

    companion object {
        fun newInstance() = ProfileFragment()
    }
}