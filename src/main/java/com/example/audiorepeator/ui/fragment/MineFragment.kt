package com.example.audiorepeator.ui.fragment

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.example.audiorepeator.databinding.FragmentMineBinding
import com.example.audiorepeator.ui.ExamPaperListActivity
import com.example.audiorepeator.ui.MyNotesActivity
import com.example.audiorepeator.ui.MyRecordingsActivity
import com.example.audiorepeator.ui.WrongQuestionsActivity
import com.example.audiorepeator.util.PreferencesManager

class MineFragment : Fragment() {

    private var _binding: FragmentMineBinding? = null
    private val binding get() = _binding!!

    private lateinit var prefsManager: PreferencesManager

    private val folderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let {
            // 获取持久化权限
            requireContext().contentResolver.takePersistableUriPermission(
                it,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            prefsManager.addFolder(it.toString())
            updateFolderCount()
            Toast.makeText(requireContext(), "文件夹已添加", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMineBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefsManager = PreferencesManager(requireContext())
        setupUI()
    }

    override fun onResume() {
        super.onResume()
        updateCounts()
    }

    private fun setupUI() {
        // 试卷列表
        binding.itemExamPapers?.setOnClickListener {
            startActivity(Intent(requireContext(), ExamPaperListActivity::class.java))
        }

        // 错题本
        binding.itemWrongQuestions?.setOnClickListener {
            startActivity(Intent(requireContext(), WrongQuestionsActivity::class.java))
        }

        // 我的录音
        binding.itemMyRecordings.setOnClickListener {
            startActivity(Intent(requireContext(), MyRecordingsActivity::class.java))
        }

        // 我的笔记
        binding.itemMyNotes.setOnClickListener {
            startActivity(Intent(requireContext(), MyNotesActivity::class.java))
        }

        // 管理文件夹
        binding.itemManageFolders.setOnClickListener {
            showFolderManageDialog()
        }

        // 关于
        binding.itemAbout.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("关于")
                .setMessage("音乐复读机 V1.5\n\n一款简洁的本地音乐播放器，支持复读、跟读录音、笔记功能，适合学习英语。")
                .setPositiveButton("确定", null)
                .show()
        }

        updateCounts()
    }

    private fun updateCounts() {
        updateFolderCount()
        updateRecordingCount()
        updateNoteCount()
    }

    private fun updateRecordingCount() {
        val count = prefsManager.getRecordings().size
        binding.tvRecordingCount.text = "${count}个"
    }

    private fun updateNoteCount() {
        val count = prefsManager.getNotes().size
        binding.tvNoteCount.text = "${count}条"
    }

    private fun showFolderManageDialog() {
        val folders = prefsManager.getFolders().toList()
        
        val options = mutableListOf("添加文件夹")
        options.addAll(folders.map { uri ->
            // 简化显示URI
            try {
                Uri.parse(uri).lastPathSegment ?: uri
            } catch (e: Exception) {
                uri
            }
        })

        AlertDialog.Builder(requireContext())
            .setTitle("管理文件夹")
            .setItems(options.toTypedArray()) { _, which ->
                if (which == 0) {
                    // 添加文件夹
                    folderPickerLauncher.launch(null)
                } else {
                    // 长按删除提示
                    val folderUri = folders[which - 1]
                    showDeleteFolderDialog(folderUri)
                }
            }
            .setNegativeButton("关闭", null)
            .show()
    }

    private fun showDeleteFolderDialog(folderUri: String) {
        val displayName = try {
            Uri.parse(folderUri).lastPathSegment ?: folderUri
        } catch (e: Exception) {
            folderUri
        }

        AlertDialog.Builder(requireContext())
            .setTitle("删除文件夹")
            .setMessage("确定要移除此文件夹吗？\n$displayName")
            .setPositiveButton("删除") { _, _ ->
                prefsManager.removeFolder(folderUri)
                updateFolderCount()
                Toast.makeText(requireContext(), "已移除", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun updateFolderCount() {
        val count = prefsManager.getFolders().size
        binding.tvFolderCount.text = "${count}个文件夹"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
