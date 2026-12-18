package com.example.karirpro

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.karirpro.databinding.ActivityMainBinding
import com.example.karirpro.databinding.BottomSheetCreateJobBinding
import com.example.karirpro.databinding.BottomSheetHrdApplicantsBinding
import com.example.karirpro.databinding.BottomSheetJobDetailBinding
import com.example.karirpro.databinding.BottomSheetTrackingAnimationBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var jobAdapter: JobAdapter
    private val allJobs = JobRepository.getInitialJobs()
    private var selectedCvName: String? = null
    private var activeSheetBinding: BottomSheetJobDetailBinding? = null
    private var currentSortMode = 0
    private var currentUserName = "Kandidat"

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTrackingJobId: String? = null
    private var activeTrackingIsJobUpload: Boolean = false
    private var onTrackingDecisionReady: (() -> Unit)? = null

    companion object {
        private const val HRD_REVIEW_DELAY_MS = 15_000L
        private const val MODERATION_REVIEW_DELAY_MS = 12_000L
    }

    private val pickCvLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedCvName = uri.lastPathSegment ?: "CV_Kandidat.pdf"
            activeSheetBinding?.btnPickCv?.text = "✓ Terlampir: $selectedCvName"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        currentUserName = intent.getStringExtra("USER_NAME") ?: "Kandidat"
        binding.tvWelcomeUser.text = "Halo, $currentUserName!"

        JobRepository.restoreState(this, allJobs)
        resumePendingReviews()
        updateStatsHeader()

        setupRecyclerView()
        setupSearchAndFilter()
        simulateShimmerLoading()

        binding.fabCreateJob.setOnClickListener {
            showCreateJobBottomSheet()
        }

        binding.btnResetFilter.setOnClickListener {
            binding.etSearchJob.setText("")
            binding.chipAll.isChecked = true
            filterJobs()
        }

        binding.btnLogout.setOnClickListener {
            getSharedPreferences("KarirProAuth", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("is_logged_in", false)
                .apply()

            val intent = Intent(this, AuthActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun resumePendingReviews() {
        val now = System.currentTimeMillis()
        for (job in allJobs) {
            if (!job.isUserCreated && job.applicationStatus == "Menunggu Keputusan HRD" && job.reviewCompleteAtMillis > 0L) {
                val remaining = job.reviewCompleteAtMillis - now
                if (remaining <= 0L) {
                    finalizeHrdDecision(job, showPopup = false)
                } else {
                    scheduleHrdDecision(job, remaining)
                }
            }
            if (job.isUserCreated && !job.isModerationApproved && job.reviewCompleteAtMillis > 0L) {
                val remaining = job.reviewCompleteAtMillis - now
                if (remaining <= 0L) {
                    finalizeModerationDecision(job, showPopup = false)
                } else {
                    scheduleModerationDecision(job, remaining)
                }
            }
        }
    }

    private fun updateStatsHeader() {
        val savedCount = allJobs.count { it.isBookmarked }
        val interviewCount = allJobs.count { it.applicationStatus == "Panggilan Interview" }

        binding.tvStatTotal.text = allJobs.size.toString()
        binding.tvStatSaved.text = savedCount.toString()
        binding.tvStatAccepted.text = interviewCount.toString()
    }

    private fun setupRecyclerView() {
        jobAdapter = JobAdapter(
            jobs = allJobs,
            onJobClick = { job -> showJobDetailBottomSheet(job) },
            onBookmarkClick = { job ->
                job.isBookmarked = !job.isBookmarked
                JobRepository.saveState(this, allJobs)
                updateStatsHeader()
                filterJobs()
                val msg = if (job.isBookmarked) "Lowongan disimpan" else "Dihapus dari tersimpan"
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        )
        binding.rvJobs.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = jobAdapter
        }
    }

    private fun simulateShimmerLoading() {
        binding.shimmerLayout.visibility = View.VISIBLE
        binding.shimmerLayout.startShimmer()
        binding.rvJobs.visibility = View.GONE
        binding.layoutEmptyState.visibility = View.GONE

        mainHandler.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            binding.shimmerLayout.stopShimmer()
            binding.shimmerLayout.visibility = View.GONE
            filterJobs()
        }, 450)
    }

    private fun setupSearchAndFilter() {
        binding.etSearchJob.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterJobs()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, _ ->
            simulateShimmerLoading()
        }

        binding.btnSortJobs.setOnClickListener {
            val options = arrayOf("Rekomendasi Utama", "Gaji Tertinggi", "Kecocokan Tertinggi (Match %)")
            MaterialAlertDialogBuilder(this)
                .setTitle("Urutkan Lowongan")
                .setSingleChoiceItems(options, currentSortMode) { dialog, which ->
                    currentSortMode = which
                    binding.btnSortJobs.text = when (which) {
                        1 -> "Gaji ↑"
                        2 -> "Match ↑"
                        else -> "Urutkan"
                    }
                    filterJobs()
                    dialog.dismiss()
                }
                .show()
        }
    }

    private fun filterJobs() {
        val query = binding.etSearchJob.text.toString().trim().lowercase()
        val checkedChipId = binding.chipGroupFilter.checkedChipId

        var filtered = allJobs.filter { job ->
            val matchesQuery = query.isEmpty() ||
                    job.title.lowercase().contains(query) ||
                    job.company.lowercase().contains(query) ||
                    job.location.lowercase().contains(query) ||
                    job.skills.any { it.lowercase().contains(query) }

            val matchesChip = when (checkedChipId) {
                R.id.chipMyPosts -> job.isUserCreated
                R.id.chipRemote -> job.workType.equals("Remote", true)
                R.id.chipHybrid -> job.workType.equals("Hybrid", true)
                R.id.chipOnsite -> job.workType.equals("On-site", true)
                R.id.chipSaved -> job.isBookmarked
                R.id.chipApplied -> job.applicationStatus != null
                else -> true
            }
            matchesQuery && matchesChip
        }

        filtered = when (currentSortMode) {
            1 -> filtered.sortedByDescending { it.salaryMinMillions }
            2 -> filtered.sortedByDescending { it.matchScore }
            else -> filtered
        }

        if (filtered.isEmpty()) {
            binding.rvJobs.visibility = View.GONE
            binding.layoutEmptyState.visibility = View.VISIBLE
        } else {
            binding.rvJobs.visibility = View.VISIBLE
            binding.layoutEmptyState.visibility = View.GONE
            jobAdapter.updateData(filtered)
        }
    }

    private fun showCreateJobBottomSheet() {
        val dialog = BottomSheetDialog(this)
        val createBinding = BottomSheetCreateJobBinding.inflate(layoutInflater)

        with(createBinding) {
            btnPublishJob.setOnClickListener {
                val title = etCreateTitle.text.toString().trim()
                val company = etCreateCompany.text.toString().trim()
                val location = etCreateLocation.text.toString().trim()
                val minSalary = etCreateSalaryMin.text.toString().toIntOrNull() ?: 8
                val maxSalary = etCreateSalaryMax.text.toString().toIntOrNull() ?: (minSalary + 4)
                val skillsRaw = etCreateSkills.text.toString().trim()
                val desc = etCreateDescription.text.toString().trim()
                val reqs = etCreateRequirements.text.toString().trim()

                if (title.length < 3) {
                    etCreateTitle.error = "Isi judul posisi minimal 3 karakter"
                    return@setOnClickListener
                }
                if (company.length < 2) {
                    etCreateCompany.error = "Isi nama perusahaan"
                    return@setOnClickListener
                }
                if (location.isEmpty()) {
                    etCreateLocation.error = "Isi lokasi penempatan"
                    return@setOnClickListener
                }

                val workType = when (chipGroupCreateWorkType.checkedChipId) {
                    R.id.chipCreateRemote -> "Remote"
                    R.id.chipCreateOnsite -> "On-site"
                    else -> "Hybrid"
                }

                val colorHex = when (chipGroupLogoColor.checkedChipId) {
                    R.id.chipColorEmerald -> "#10B981"
                    R.id.chipColorIndigo -> "#4F46E5"
                    R.id.chipColorAmber -> "#D97706"
                    else -> "#2563EB"
                }

                val nf = NumberFormat.getInstance(Locale("id", "ID"))
                val formattedSalary = "Rp ${nf.format(minSalary * 1_000_000L)} - ${nf.format(maxSalary * 1_000_000L)}"

                val skillsList = skillsRaw.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .ifEmpty { listOf("Profesional", "Komunikasi", "Teamwork") }

                val newJob = JobModel(
                    id = "USR-${System.currentTimeMillis()}",
                    title = title,
                    company = company,
                    location = location,
                    workType = workType,
                    salaryRange = formattedSalary,
                    salaryMinMillions = minSalary,
                    matchScore = 98,
                    postedTime = "Baru saja",
                    logoColorHex = colorHex,
                    skills = skillsList,
                    description = desc.ifEmpty {
                        "Bergabung bersama tim $company untuk mengembangkan solusi inovatif pada posisi $title ($workType)."
                    },
                    requirements = reqs.ifEmpty {
                        "• Memiliki pengalaman relevan di bidang $title\n• Mampu bekerja kolaboratif dalam tim\n• Berkomitmen tinggi terhadap kualitas hasil kerja"
                    },
                    isUserCreated = true,
                    isModerationApproved = false,
                    reviewCompleteAtMillis = System.currentTimeMillis() + MODERATION_REVIEW_DELAY_MS,
                    applicants = JobRepository.createDefaultApplicants(title)
                )

                allJobs.add(0, newJob)
                JobRepository.saveState(this@MainActivity, allJobs)
                updateStatsHeader()
                binding.chipMyPosts.isChecked = true
                filterJobs()
                binding.rvJobs.scrollToPosition(0)

                dialog.dismiss()

                scheduleModerationDecision(newJob, MODERATION_REVIEW_DELAY_MS)
                showTikTokTrackingAnimation(
                    isJobUpload = true,
                    targetJob = newJob,
                    resumeAtWaitingStage = false
                )
            }
        }

        dialog.setContentView(createBinding.root)
        dialog.show()
    }

    private fun scheduleModerationDecision(job: JobModel, delayMs: Long) {
        mainHandler.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            if (!job.isModerationApproved) {
                finalizeModerationDecision(job, showPopup = true)
            }
        }, delayMs)
    }

    private fun finalizeModerationDecision(job: JobModel, showPopup: Boolean) {
        job.isModerationApproved = true
        job.reviewCompleteAtMillis = 0L
        JobRepository.saveState(this, allJobs)
        updateStatsHeader()
        filterJobs()

        if (activeTrackingJobId == job.id && activeTrackingIsJobUpload && onTrackingDecisionReady != null) {
            onTrackingDecisionReady?.invoke()
            return
        }

        if (showPopup) {
            MaterialAlertDialogBuilder(this)
                .setTitle("🎉 Lowongan Tayang & Pelamar Masuk!")
                .setMessage(
                    "Lowongan ${job.title} (${job.company}) sudah tayang.\n\n" +
                            "Sudah ada ${job.applicants.size} kandidat melamar. Buka Panel HRD untuk menerima (Accept) pelamar secara manual."
                )
                .setPositiveButton("Kelola Pelamar (HRD)") { _, _ ->
                    binding.chipMyPosts.isChecked = true
                    showHrdApplicantManagerSheet(job)
                }
                .setNegativeButton("Tutup", null)
                .show()
        }
    }

    private fun showJobDetailBottomSheet(job: JobModel) {
        if (job.isUserCreated && !job.isModerationApproved) {
            showTikTokTrackingAnimation(
                isJobUpload = true,
                targetJob = job,
                resumeAtWaitingStage = true
            )
            return
        }

        val dialog = BottomSheetDialog(this)
        val sheetBinding = BottomSheetJobDetailBinding.inflate(layoutInflater)
        activeSheetBinding = sheetBinding
        selectedCvName = job.appliedCvName

        with(sheetBinding) {
            tvDetailTitle.text = job.title
            tvDetailCompany.text = "${job.company} • ${job.location}"
            tvDetailWorkType.text = job.workType
            tvDetailMatch.text = "${job.matchScore}% Match"
            tvDetailSalary.text = "${job.salaryRange} / bulan"
            tvDetailSkills.text = "Skill: ${job.skills.joinToString(", ")}"
            tvDetailDescription.text = job.description
            tvDetailRequirements.text = job.requirements

            if (job.isUserCreated) {
                btnManageApplicants.visibility = View.VISIBLE
                val waiting = job.applicants.count { it.status == "Menunggu Review HRD" }
                btnManageApplicants.text = "👥 Kelola Pelamar (${job.applicants.size} Total • $waiting Menunggu)"
                btnManageApplicants.setOnClickListener {
                    dialog.dismiss()
                    showHrdApplicantManagerSheet(job)
                }
            } else {
                btnManageApplicants.visibility = View.GONE
            }

            if (job.coverNote != null) etCoverNote.setText(job.coverNote)
            if (job.appliedCvName != null) btnPickCv.text = "✓ Terlampir: ${job.appliedCvName}"

            updateApplyButtonState(sheetBinding, job)

            btnPickCv.setOnClickListener {
                pickCvLauncher.launch("application/pdf")
            }

            btnSubmitApply.setOnClickListener {
                if (selectedCvName == null) {
                    Toast.makeText(this@MainActivity, "Silakan unggah CV (PDF) terlebih dahulu", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val note = etCoverNote.text.toString().trim().ifEmpty { null }
                job.appliedCvName = selectedCvName
                job.coverNote = note

                if (job.isUserCreated) {
                    job.applicationStatus = "Menunggu Keputusan HRD"
                    job.applicants.add(
                        0,
                        ApplicantModel(
                            id = "APL-USER-${System.currentTimeMillis()}",
                            name = "$currentUserName (Anda)",
                            roleExperience = "Kandidat Terverifikasi • ${job.title}",
                            cvFileName = selectedCvName ?: "CV_Kandidat.pdf",
                            coverNote = note ?: "Melamar posisi ${job.title} di ${job.company}.",
                            appliedTime = "Baru saja",
                            matchScore = job.matchScore,
                            status = "Menunggu Review HRD",
                            isCurrentUserAccount = true
                        )
                    )
                    JobRepository.saveState(this@MainActivity, allJobs)
                    filterJobs()
                    dialog.dismiss()

                    MaterialAlertDialogBuilder(this@MainActivity)
                        .setTitle("📩 Lamaran Terkirim ke HRD")
                        .setMessage("Berkasmu masuk ke antrean HRD ${job.company}. Karena ini lowongan yang kamu buat, kamu bisa langsung membuka Panel HRD untuk menyetujuinya secara manual.")
                        .setPositiveButton("Buka Panel HRD") { _, _ ->
                            showHrdApplicantManagerSheet(job)
                        }
                        .setNegativeButton("Tutup", null)
                        .show()
                } else {
                    job.applicationStatus = "Lamaran Diterima"
                    job.reviewCompleteAtMillis = System.currentTimeMillis() + HRD_REVIEW_DELAY_MS
                    JobRepository.saveState(this@MainActivity, allJobs)
                    filterJobs()
                    dialog.dismiss()

                    scheduleHrdDecision(job, HRD_REVIEW_DELAY_MS)
                    showTikTokTrackingAnimation(
                        isJobUpload = false,
                        targetJob = job,
                        resumeAtWaitingStage = false
                    )
                }
            }

            btnViewOffering.setOnClickListener {
                if (job.applicationStatus == "Menunggu Keputusan HRD") {
                    dialog.dismiss()
                    if (job.isUserCreated) {
                        showHrdApplicantManagerSheet(job)
                    } else {
                        showTikTokTrackingAnimation(
                            isJobUpload = false,
                            targetJob = job,
                            resumeAtWaitingStage = true
                        )
                    }
                } else {
                    showInterviewInvitationDialog(job, sheetBinding)
                }
            }
        }

        dialog.setOnDismissListener { activeSheetBinding = null }
        dialog.setContentView(sheetBinding.root)
        dialog.show()
    }

    private fun showHrdApplicantManagerSheet(job: JobModel) {
        val dialog = BottomSheetDialog(this)
        val hrdBinding = BottomSheetHrdApplicantsBinding.inflate(layoutInflater)

        hrdBinding.tvHrdSheetTitle.text = "Panel HRD • ${job.company}"
        hrdBinding.tvHrdSheetSubtitle.text = "Posisi: ${job.title} (${job.workType})"

        val sampleNames = listOf(
            "Dimas Anggara" to "4 Tahun • Android & Kotlin",
            "Siti Rahmawati" to "2 Tahun • UI/UX & Product",
            "Bagas Saputra" to "3 Tahun • Backend & Cloud",
            "Aulia Zahra" to "1 Tahun • Fresh Graduate IT"
        )

        fun renderApplicants() {
            val total = job.applicants.size
            val waiting = job.applicants.count { it.status == "Menunggu Review HRD" }
            val accepted = job.applicants.count { it.status == "Diterima Interview" }
            val rejected = job.applicants.count { it.status == "Ditolak" }

            hrdBinding.tvHrdSummaryStats.text =
                "Total: $total Pelamar  •  Menunggu: $waiting  •  Diterima: $accepted  •  Ditolak: $rejected"

            hrdBinding.llApplicantsContainer.removeAllViews()
            val dp = resources.displayMetrics.density

            for (applicant in job.applicants) {
                val card = MaterialCardView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = (12 * dp).toInt() }
                    radius = 16 * dp
                    cardElevation = 1 * dp
                    setCardBackgroundColor(Color.WHITE)
                    strokeColor = Color.parseColor("#E2E8F0")
                    strokeWidth = (1 * dp).toInt()
                }

                val content = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding((16 * dp).toInt(), (14 * dp).toInt(), (16 * dp).toInt(), (14 * dp).toInt())
                }

                val topRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }

                val avatar = TextView(this).apply {
                    val size = (42 * dp).toInt()
                    layoutParams = LinearLayout.LayoutParams(size, size)
                    gravity = android.view.Gravity.CENTER
                    text = applicant.name.split(" ").filter { it.isNotEmpty() }.take(2)
                        .joinToString("") { it.first().uppercase() }
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#2563EB"))
                    }
                }

                val infoCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = (12 * dp).toInt()
                    }
                }

                val tvName = TextView(this).apply {
                    text = "${applicant.name} • ${applicant.matchScore}% Match"
                    setTextColor(Color.parseColor("#0F172A"))
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                }

                val tvRole = TextView(this).apply {
                    text = "${applicant.roleExperience} (${applicant.appliedTime})"
                    setTextColor(Color.parseColor("#64748B"))
                    textSize = 12f
                }

                infoCol.addView(tvName)
                infoCol.addView(tvRole)
                topRow.addView(avatar)
                topRow.addView(infoCol)
                content.addView(topRow)

                val tvCv = TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = (10 * dp).toInt() }
                    text = "📄 Berkas: ${applicant.cvFileName}\n💬 \"${applicant.coverNote}\""
                    setTextColor(Color.parseColor("#334155"))
                    textSize = 12.5f
                }
                content.addView(tvCv)

                val tvStatus = TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = (10 * dp).toInt() }
                    setPadding((10 * dp).toInt(), (4 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt())
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)

                    when (applicant.status) {
                        "Diterima Interview" -> {
                            text = "✅ DITERIMA INTERVIEW • ${applicant.interviewSchedule ?: "Jadwal Terkirim"}"
                            setTextColor(Color.parseColor("#10B981"))
                            setBackgroundResource(R.drawable.bg_badge_emerald)
                        }
                        "Ditolak" -> {
                            text = "❌ DITOLAK HRD"
                            setTextColor(Color.parseColor("#DC2626"))
                            setBackgroundResource(R.drawable.bg_badge_amber)
                        }
                        else -> {
                            text = "⏳ MENUNGGU KEPUTUSAN HRD"
                            setTextColor(Color.parseColor("#D97706"))
                            setBackgroundResource(R.drawable.bg_badge_amber)
                        }
                    }
                }
                content.addView(tvStatus)

                if (applicant.status == "Menunggu Review HRD") {
                    val btnRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = (12 * dp).toInt() }
                    }

                    val btnReject = MaterialButton(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, (44 * dp).toInt(), 1f).apply {
                            marginEnd = (6 * dp).toInt()
                        }
                        text = "✕ Tolak"
                        setTextColor(Color.parseColor("#DC2626"))
                        backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                        strokeColor = ColorStateList.valueOf(Color.parseColor("#FCA5A5"))
                        strokeWidth = (1 * dp).toInt()
                        cornerRadius = (10 * dp).toInt()
                        setOnClickListener {
                            applicant.status = "Ditolak"
                            if (applicant.isCurrentUserAccount) {
                                job.applicationStatus = "Ditolak HRD"
                            }
                            JobRepository.saveState(this@MainActivity, allJobs)
                            updateStatsHeader()
                            filterJobs()
                            renderApplicants()
                            Toast.makeText(this@MainActivity, "Lamaran ${applicant.name} ditolak.", Toast.LENGTH_SHORT).show()
                        }
                    }

                    val btnAccept = MaterialButton(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, (44 * dp).toInt(), 1.35f).apply {
                            marginStart = (6 * dp).toInt()
                        }
                        text = "✓ Accept Interview"
                        setTextColor(Color.WHITE)
                        backgroundTintList = ColorStateList.valueOf(Color.parseColor("#10B981"))
                        cornerRadius = (10 * dp).toInt()
                        setOnClickListener {
                            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 3) }
                            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(cal.time)
                            applicant.status = "Diterima Interview"
                            applicant.interviewSchedule = "$dateStr, 10:00 WIB"

                            if (applicant.isCurrentUserAccount) {
                                job.applicationStatus = "Panggilan Interview"
                            }

                            JobRepository.saveState(this@MainActivity, allJobs)
                            updateStatsHeader()
                            filterJobs()
                            renderApplicants()

                            MaterialAlertDialogBuilder(this@MainActivity)
                                .setTitle("✅ Pelamar Diterima!")
                                .setMessage(
                                    "Kandidat ${applicant.name} resmi dinyatakan LOLOS oleh HRD ${job.company}.\n\n" +
                                            "Undangan interview telah dijadwalkan pada:\n📅 $dateStr pukul 10:00 WIB."
                                )
                                .setPositiveButton("Oke", null)
                                .show()
                        }
                    }

                    btnRow.addView(btnReject)
                    btnRow.addView(btnAccept)
                    content.addView(btnRow)
                }

                card.addView(content)
                hrdBinding.llApplicantsContainer.addView(card)
            }
        }

        hrdBinding.btnSimulateNewApplicant.setOnClickListener {
            val pick = sampleNames[job.applicants.size % sampleNames.size]
            job.applicants.add(
                0,
                ApplicantModel(
                    id = "APL-SIM-${System.currentTimeMillis()}",
                    name = pick.first,
                    roleExperience = pick.second,
                    cvFileName = "CV_${pick.first.replace(" ", "_")}.pdf",
                    coverNote = "Siap mengikuti tahapan seleksi wawancara di ${job.company}.",
                    appliedTime = "Baru saja",
                    matchScore = (87..97).random()
                )
            )
            JobRepository.saveState(this, allJobs)
            filterJobs()
            renderApplicants()
            Toast.makeText(this, "Pelamar baru (${pick.first}) masuk!", Toast.LENGTH_SHORT).show()
        }

        hrdBinding.btnCloseHrdSheet.setOnClickListener {
            dialog.dismiss()
        }

        renderApplicants()
        dialog.setContentView(hrdBinding.root)
        dialog.show()
    }

    private fun scheduleHrdDecision(job: JobModel, delayMs: Long) {
        mainHandler.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            if (job.applicationStatus == "Menunggu Keputusan HRD" || job.applicationStatus == "Lamaran Diterima") {
                finalizeHrdDecision(job, showPopup = true)
            }
        }, delayMs)
    }

    private fun finalizeHrdDecision(job: JobModel, showPopup: Boolean) {
        job.applicationStatus = "Panggilan Interview"
        job.reviewCompleteAtMillis = 0L
        JobRepository.saveState(this, allJobs)
        updateStatsHeader()
        filterJobs()

        if (activeTrackingJobId == job.id && !activeTrackingIsJobUpload && onTrackingDecisionReady != null) {
            onTrackingDecisionReady?.invoke()
            return
        }

        if (showPopup) {
            MaterialAlertDialogBuilder(this)
                .setTitle("📩 Keputusan HRD ${job.company} Masuk!")
                .setMessage(
                    "HRD ${job.company} telah selesai meninjau berkas lamaranmu untuk posisi ${job.title}.\n\n" +
                            "Hasil Keputusan: LOLOS & MENDAPAT PANGGILAN INTERVIEW 🎉"
                )
                .setPositiveButton("Lihat Keputusan & Jadwal") { _, _ ->
                    binding.chipApplied.isChecked = true
                    showTikTokTrackingAnimation(
                        isJobUpload = false,
                        targetJob = job,
                        resumeAtWaitingStage = true,
                        instantFinish = true
                    )
                }
                .setNegativeButton("Nanti", null)
                .show()
        }
    }

    private fun showTikTokTrackingAnimation(
        isJobUpload: Boolean,
        targetJob: JobModel,
        resumeAtWaitingStage: Boolean,
        instantFinish: Boolean = false
    ) {
        val dialog = BottomSheetDialog(this)
        val trackBinding = BottomSheetTrackingAnimationBinding.inflate(layoutInflater)
        val targetTitle = "${targetJob.title} • ${targetJob.company}"

        activeTrackingJobId = targetJob.id
        activeTrackingIsJobUpload = isJobUpload

        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        fun nowTime(): String = timeFormat.format(Date())

        if (isJobUpload) {
            trackBinding.tvTrackingHeaderTitle.text = "Mengunggah Lowongan..."
            trackBinding.tvTrackingHeaderSubtitle.text = targetTitle
            trackBinding.tvStep1Title.text = "1. Paket Lowongan Terkirim"
            trackBinding.tvStep1Desc.text = "Data lowongan berhasil masuk ke antrean server KarirPro"
            trackBinding.tvStep2Title.text = "2. Pemeriksaan Kelengkapan Format"
            trackBinding.tvStep2Desc.text = "Memvalidasi posisi, rentang gaji & deskripsi pekerjaan"
            trackBinding.tvStep3Title.text = "3. Sedang Ditinjau Tim Moderasi"
            trackBinding.tvStep3Desc.text = "Menunggu persetujuan tim moderasi sebelum ditayangkan..."
            trackBinding.tvStep4Title.text = "4. Lowongan Lolos & Resmi Tayang!"
            trackBinding.tvStep4Desc.text = "Sudah aktif di beranda KarirPro dan siap menerima pelamar"
        } else {
            trackBinding.tvTrackingHeaderTitle.text = "Mengirim Berkas Lamaran..."
            trackBinding.tvTrackingHeaderSubtitle.text = targetTitle
            trackBinding.tvStep1Title.text = "1. Lamaran Diterima"
            trackBinding.tvStep1Desc.text = "Berkas CV (${targetJob.appliedCvName ?: "CV.pdf"}) telah masuk ke portal HRD"
            trackBinding.tvStep2Title.text = "2. Verifikasi & Screening CV"
            trackBinding.tvStep2Desc.text = "Sistem memindai kecocokan skill & pengalaman di CV kamu"
            trackBinding.tvStep3Title.text = "3. Menunggu Keputusan HRD"
            trackBinding.tvStep3Desc.text = "HRD ${targetJob.company} sedang meninjau kandidat terpilih..."
            trackBinding.tvStep4Title.text = "4. Panggilan Interview!"
            trackBinding.tvStep4Desc.text = "Selamat! Kamu lolos seleksi berkas & dijadwalkan wawancara"
        }

        val pulseSet1 = startRadarPulse(trackBinding.viewPulseRing1, 0L)
        val pulseSet2 = startRadarPulse(trackBinding.viewPulseRing2, 650L)
        var countdownTimer: CountDownTimer? = null

        fun animateProgress(from: Int, to: Int, durationMs: Long) {
            ValueAnimator.ofInt(from, to).apply {
                duration = durationMs
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { anim ->
                    val v = anim.animatedValue as Int
                    trackBinding.progressTracking.progress = v
                    trackBinding.tvTrackingPercent.text = "$v%"
                }
                start()
            }
        }

        fun animateConnectorLine(lineView: View, instant: Boolean = false) {
            lineView.pivotY = 0f
            if (instant) {
                lineView.scaleY = 1f
            } else {
                ObjectAnimator.ofFloat(lineView, View.SCALE_Y, 0f, 1f).apply {
                    duration = 450L
                    interpolator = AccelerateDecelerateInterpolator()
                    start()
                }
            }
        }

        fun markStepDone(dot: FrameLayout, icon: TextView, title: TextView, timeView: TextView, animate: Boolean = true) {
            dot.setBackgroundResource(R.drawable.bg_step_done)
            icon.text = "✓"
            icon.setTextColor(Color.WHITE)
            title.setTextColor(Color.parseColor("#0F172A"))
            timeView.text = nowTime()
            timeView.setTextColor(Color.parseColor("#10B981"))

            if (animate) {
                dot.scaleX = 0.4f
                dot.scaleY = 0.4f
                dot.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(350L)
                    .setInterpolator(OvershootInterpolator(2.2f))
                    .start()
            }
        }

        fun markStepWaiting(dot: FrameLayout, icon: TextView, title: TextView, timeView: TextView) {
            dot.setBackgroundResource(R.drawable.bg_step_active)
            icon.setTextColor(Color.parseColor("#D97706"))
            title.setTextColor(Color.parseColor("#D97706"))
            timeView.text = "Ditinjau..."
            timeView.setTextColor(Color.parseColor("#D97706"))
        }

        fun completeFinalDecisionStage() {
            countdownTimer?.cancel()
            markStepDone(trackBinding.viewStep3Dot, trackBinding.tvStep3Icon, trackBinding.tvStep3Title, trackBinding.tvStep3Time)
            animateConnectorLine(trackBinding.viewLine3Fill)
            markStepDone(trackBinding.viewStep4Dot, trackBinding.tvStep4Icon, trackBinding.tvStep4Title, trackBinding.tvStep4Time)
            animateProgress(trackBinding.progressTracking.progress, 100, 450L)

            pulseSet1.cancel()
            pulseSet2.cancel()
            trackBinding.viewPulseRing1.visibility = View.GONE
            trackBinding.viewPulseRing2.visibility = View.GONE

            trackBinding.tvTrackingMainIcon.text = if (isJobUpload) "🎉" else "📅"
            trackBinding.tvTrackingMainIcon.backgroundTintList =
                ColorStateList.valueOf(Color.parseColor("#10B981"))
            trackBinding.tvTrackingMainIcon.animate()
                .scaleX(1.18f)
                .scaleY(1.18f)
                .setDuration(300L)
                .withEndAction {
                    trackBinding.tvTrackingMainIcon.animate().scaleX(1f).scaleY(1f).setDuration(200L).start()
                }
                .start()

            trackBinding.progressTracking.progressTintList =
                ColorStateList.valueOf(Color.parseColor("#10B981"))
            trackBinding.tvTrackingPercent.setTextColor(Color.parseColor("#10B981"))

            if (isJobUpload) {
                trackBinding.tvTrackingHeaderTitle.text = "Lowongan Berhasil Tayang!"
                trackBinding.tvTrackingHeaderSubtitle.text = targetTitle
                trackBinding.btnTrackingDone.text = "Kelola Pelamar (Panel HRD)"
            } else {
                trackBinding.tvTrackingHeaderTitle.text = "Selamat! Panggilan Interview"
                trackBinding.tvTrackingHeaderSubtitle.text = "Keputusan HRD ${targetJob.company}: LOLOS SELEKSI"
                trackBinding.btnTrackingDone.text = "Lihat Jadwal Interview"
            }

            trackBinding.btnTrackingDone.isEnabled = true
            trackBinding.btnTrackingDone.backgroundTintList =
                ColorStateList.valueOf(Color.parseColor("#10B981"))
            trackBinding.btnTrackingDone.setTextColor(Color.WHITE)

            trackBinding.confettiView.burst()

            trackBinding.btnTrackingDone.setOnClickListener {
                dialog.dismiss()
                if (isJobUpload) {
                    showHrdApplicantManagerSheet(targetJob)
                } else {
                    showInterviewInvitationDialog(targetJob, null)
                }
            }
        }

        onTrackingDecisionReady = {
            completeFinalDecisionStage()
        }

        fun enterWaitingPauseStage() {
            if (!isJobUpload) {
                targetJob.applicationStatus = "Menunggu Keputusan HRD"
                JobRepository.saveState(this, allJobs)
                filterJobs()
            }

            markStepWaiting(trackBinding.viewStep3Dot, trackBinding.tvStep3Icon, trackBinding.tvStep3Title, trackBinding.tvStep3Time)
            trackBinding.tvTrackingMainIcon.text = "⏳"
            trackBinding.tvTrackingMainIcon.backgroundTintList =
                ColorStateList.valueOf(Color.parseColor("#D97706"))
            trackBinding.progressTracking.progressTintList =
                ColorStateList.valueOf(Color.parseColor("#D97706"))
            trackBinding.tvTrackingPercent.setTextColor(Color.parseColor("#D97706"))

            trackBinding.tvTrackingHeaderTitle.text = if (isJobUpload) {
                "Sedang Ditinjau Tim Moderasi"
            } else {
                "Menunggu Keputusan HRD"
            }

            trackBinding.btnTrackingDone.isEnabled = true
            trackBinding.btnTrackingDone.text = "Tutup & Pantau Status"
            trackBinding.btnTrackingDone.backgroundTintList =
                ColorStateList.valueOf(Color.parseColor("#2563EB"))
            trackBinding.btnTrackingDone.setTextColor(Color.WHITE)
            trackBinding.btnTrackingDone.setOnClickListener {
                dialog.dismiss()
            }

            val remainingMs = (targetJob.reviewCompleteAtMillis - System.currentTimeMillis()).coerceAtLeast(1000L)
            countdownTimer = object : CountDownTimer(remainingMs, 1000L) {
                override fun onTick(millisUntilFinished: Long) {
                    val sec = (millisUntilFinished / 1000L) + 1
                    trackBinding.tvTrackingHeaderSubtitle.text = if (isJobUpload) {
                        "Tim moderasi sedang meninjau iklanmu (estimasi ${sec} dtk lagi)..."
                    } else {
                        "HRD ${targetJob.company} sedang meninjau berkasmu (estimasi ${sec} dtk lagi)..."
                    }
                }

                override fun onFinish() {
                    trackBinding.tvTrackingHeaderSubtitle.text = "Menyelesaikan keputusan akhir..."
                }
            }.start()
        }

        if (resumeAtWaitingStage) {
            markStepDone(trackBinding.viewStep1Dot, trackBinding.tvStep1Icon, trackBinding.tvStep1Title, trackBinding.tvStep1Time, animate = false)
            animateConnectorLine(trackBinding.viewLine1Fill, instant = true)
            markStepDone(trackBinding.viewStep2Dot, trackBinding.tvStep2Icon, trackBinding.tvStep2Title, trackBinding.tvStep2Time, animate = false)
            animateConnectorLine(trackBinding.viewLine2Fill, instant = true)
            trackBinding.progressTracking.progress = 72
            trackBinding.tvTrackingPercent.text = "72%"

            if (instantFinish) {
                mainHandler.postDelayed({ completeFinalDecisionStage() }, 350L)
            } else {
                enterWaitingPauseStage()
            }
        } else {
            trackBinding.tvStep1Time.text = nowTime()
            trackBinding.tvTrackingMainIcon.text = if (isJobUpload) "🚀" else "📩"
            animateProgress(5, 36, 750L)

            mainHandler.postDelayed({
                if (!dialog.isShowing) return@postDelayed
                markStepDone(trackBinding.viewStep1Dot, trackBinding.tvStep1Icon, trackBinding.tvStep1Title, trackBinding.tvStep1Time)
                animateConnectorLine(trackBinding.viewLine1Fill)
                trackBinding.viewStep2Dot.setBackgroundResource(R.drawable.bg_step_active)
                trackBinding.tvStep2Icon.setTextColor(Color.parseColor("#2563EB"))
                trackBinding.tvStep2Title.setTextColor(Color.parseColor("#2563EB"))
                trackBinding.tvStep2Time.text = "Verifikasi..."
                trackBinding.tvTrackingMainIcon.text = "📄"
                animateProgress(36, 72, 800L)
            }, 800L)

            mainHandler.postDelayed({
                if (!dialog.isShowing) return@postDelayed
                markStepDone(trackBinding.viewStep2Dot, trackBinding.tvStep2Icon, trackBinding.tvStep2Title, trackBinding.tvStep2Time)
                animateConnectorLine(trackBinding.viewLine2Fill)
                enterWaitingPauseStage()
            }, 1700L)
        }

        dialog.setOnDismissListener {
            countdownTimer?.cancel()
            pulseSet1.cancel()
            pulseSet2.cancel()
            activeTrackingJobId = null
            onTrackingDecisionReady = null
        }

        dialog.setContentView(trackBinding.root)
        dialog.show()
    }

    private fun startRadarPulse(ring: View, delayMs: Long): AnimatorSet {
        val scaleX = ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.75f, 1.45f).apply {
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
        }
        val scaleY = ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.75f, 1.45f).apply {
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
        }
        val alpha = ObjectAnimator.ofFloat(ring, View.ALPHA, 0.75f, 0f).apply {
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
        }
        return AnimatorSet().apply {
            playTogether(scaleX, scaleY, alpha)
            duration = 1300L
            startDelay = delayMs
            start()
        }
    }

    private fun showInterviewInvitationDialog(
        job: JobModel,
        sheetBinding: BottomSheetJobDetailBinding?
    ) {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 3) }
        val dateStr = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("id", "ID")).format(cal.time)

        val interviewVenue = if (job.workType.equals("On-site", true)) {
            "Kantor ${job.company} — ${job.location}"
        } else {
            "Online Video Call (Google Meet: meet.google.com/krp-hrd-2026)"
        }

        val statusKonfirmasi = if (job.isInterviewConfirmed) {
            "TERKONFIRMASI HADIR ✓"
        } else {
            "Menunggu Konfirmasi Kehadiran"
        }

        val noteText = if (!job.coverNote.isNullOrBlank()) "\n• Catatanmu: \"${job.coverNote}\"" else ""

        val builder = MaterialAlertDialogBuilder(this)
            .setTitle("📅 Panggilan Interview — ${job.company}")
            .setMessage(
                "Halo $currentUserName,\n\n" +
                        "Berdasarkan keputusan HRD ${job.company}, lamaran Anda untuk posisi ${job.title} telah LOLOS seleksi administrasi dan diundang ke tahap wawancara:\n\n" +
                        "• Hari/Tanggal: $dateStr\n" +
                        "• Pukul: 10:00 WIB - Selesai\n" +
                        "• Lokasi/Media: $interviewVenue\n" +
                        "• Pewawancara: Tim HRD & Tech Lead ${job.company}\n" +
                        "• Berkas CV: ${job.appliedCvName ?: "CV_Kandidat.pdf"}" +
                        "$noteText\n\n" +
                        "Status Jadwal: $statusKonfirmasi"
            )
            .setNegativeButton("Tutup", null)

        if (!job.isInterviewConfirmed) {
            builder.setPositiveButton("Konfirmasi Hadir") { _, _ ->
                job.isInterviewConfirmed = true
                JobRepository.saveState(this, allJobs)
                filterJobs()
                if (sheetBinding != null) {
                    updateApplyButtonState(sheetBinding, job)
                }
                Toast.makeText(
                    this,
                    "Kehadiran interview di ${job.company} berhasil dikonfirmasi!",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        builder.show()
    }

    private fun updateApplyButtonState(sheetBinding: BottomSheetJobDetailBinding, job: JobModel) {
        val status = job.applicationStatus
        when (status) {
            null -> {
                sheetBinding.btnSubmitApply.text = "Kirim Lamaran Sekarang"
                sheetBinding.btnSubmitApply.isEnabled = true
                sheetBinding.btnPickCv.isEnabled = true
                sheetBinding.etCoverNote.isEnabled = true
                sheetBinding.btnViewOffering.visibility = View.GONE
            }
            "Panggilan Interview" -> {
                sheetBinding.btnSubmitApply.text = if (job.isInterviewConfirmed) {
                    "✓ Jadwal Interview Dikonfirmasi"
                } else {
                    "📅 Lolos ke Tahap Interview"
                }
                sheetBinding.btnSubmitApply.isEnabled = false
                sheetBinding.btnPickCv.isEnabled = false
                sheetBinding.etCoverNote.isEnabled = false
                sheetBinding.btnSubmitApply.backgroundTintList =
                    ColorStateList.valueOf(Color.parseColor("#10B981"))
                sheetBinding.btnSubmitApply.setTextColor(Color.WHITE)

                sheetBinding.btnViewOffering.visibility = View.VISIBLE
                sheetBinding.btnViewOffering.text = "📅 Lihat Panggilan Interview"
                sheetBinding.btnViewOffering.backgroundTintList =
                    ColorStateList.valueOf(Color.parseColor("#ECFDF5"))
                sheetBinding.btnViewOffering.setTextColor(Color.parseColor("#10B981"))
            }
            "Ditolak HRD" -> {
                sheetBinding.btnSubmitApply.text = "✕ Lamaran Ditolak HRD"
                sheetBinding.btnSubmitApply.isEnabled = false
                sheetBinding.btnPickCv.isEnabled = false
                sheetBinding.etCoverNote.isEnabled = false
                sheetBinding.btnViewOffering.visibility = View.GONE
            }
            else -> {
                sheetBinding.btnSubmitApply.text = "⏳ $status"
                sheetBinding.btnSubmitApply.isEnabled = false
                sheetBinding.btnPickCv.isEnabled = false
                sheetBinding.etCoverNote.isEnabled = false

                sheetBinding.btnViewOffering.visibility = View.VISIBLE
                sheetBinding.btnViewOffering.text = if (job.isUserCreated) {
                    "👥 Tinjau di Panel HRD"
                } else {
                    "📡 Pantau Live Status HRD"
                }
                sheetBinding.btnViewOffering.backgroundTintList =
                    ColorStateList.valueOf(Color.parseColor("#FFFBEB"))
                sheetBinding.btnViewOffering.setTextColor(Color.parseColor("#D97706"))
            }
        }
    }
}