package com.example.karirpro

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.view.animation.OvershootInterpolator
import androidx.recyclerview.widget.RecyclerView
import com.example.karirpro.databinding.ItemJobBinding

class JobAdapter(
    private var jobs: List<JobModel>,
    private val onJobClick: (JobModel) -> Unit,
    private val onBookmarkClick: (JobModel) -> Unit
) : RecyclerView.Adapter<JobAdapter.JobViewHolder>() {

    inner class JobViewHolder(val binding: ItemJobBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): JobViewHolder {
        val binding = ItemJobBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return JobViewHolder(binding)
    }

    override fun onBindViewHolder(holder: JobViewHolder, position: Int) {
        val job = jobs[position]
        with(holder.binding) {
            val initials = job.company.split(" ")
                .filter { it.isNotEmpty() }
                .take(2)
                .joinToString("") { it.first().uppercase() }

            tvCompanyLogo.text = initials
            tvCompanyLogo.backgroundTintList = ColorStateList.valueOf(Color.parseColor(job.logoColorHex))
            tvJobTitle.text = job.title
            tvCompanyLocation.text = "${job.company} • ${job.location}"
            tvWorkTypeBadge.text = job.workType
            tvMatchBadge.text = "${job.matchScore}% Match"
            tvSkillsSummary.text = job.skills.joinToString(" • ")
            tvSalaryRange.text = job.salaryRange
            tvPostedTime.text = job.postedTime

            if (job.isUserCreated) {
                tvOwnerBadge.visibility = View.VISIBLE
                if (job.isModerationApproved) {
                    val waitingCount = job.applicants.count { it.status == "Menunggu Review HRD" }
                    tvOwnerBadge.text = if (waitingCount > 0) {
                        "👥 HRD: $waitingCount Pelamar Baru"
                    } else {
                        "★ Lowongan Tayang (${job.applicants.size} Pelamar)"
                    }
                    tvOwnerBadge.setBackgroundResource(R.drawable.bg_badge_purple)
                    tvOwnerBadge.setTextColor(Color.parseColor("#4F46E5"))
                } else {
                    tvOwnerBadge.text = "⏳ Ditinjau Moderasi"
                    tvOwnerBadge.setBackgroundResource(R.drawable.bg_badge_amber)
                    tvOwnerBadge.setTextColor(Color.parseColor("#D97706"))
                }
            } else {
                tvOwnerBadge.visibility = View.GONE
            }

            when (job.applicationStatus) {
                null -> {
                    tvStatusBadge.visibility = View.GONE
                }
                "Lamaran Diterima" -> {
                    tvStatusBadge.visibility = View.VISIBLE
                    tvStatusBadge.text = "📩 Lamaran Diterima"
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_blue)
                    tvStatusBadge.setTextColor(Color.parseColor("#2563EB"))
                }
                "Menunggu Keputusan HRD" -> {
                    tvStatusBadge.visibility = View.VISIBLE
                    tvStatusBadge.text = "⏳ Menunggu Keputusan HRD"
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_amber)
                    tvStatusBadge.setTextColor(Color.parseColor("#D97706"))
                }
                "Panggilan Interview" -> {
                    tvStatusBadge.visibility = View.VISIBLE
                    tvStatusBadge.text = if (job.isInterviewConfirmed) {
                        "✓ Interview Dikonfirmasi"
                    } else {
                        "📅 Panggilan Interview"
                    }
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_emerald)
                    tvStatusBadge.setTextColor(Color.parseColor("#10B981"))
                }
                "Ditolak HRD" -> {
                    tvStatusBadge.visibility = View.VISIBLE
                    tvStatusBadge.text = "✕ Tidak Lolos Seleksi"
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_amber)
                    tvStatusBadge.setTextColor(Color.parseColor("#DC2626"))
                }
                else -> {
                    tvStatusBadge.visibility = View.VISIBLE
                    tvStatusBadge.text = "⏳ ${job.applicationStatus}"
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_amber)
                    tvStatusBadge.setTextColor(Color.parseColor("#D97706"))
                }
            }

            val starRes = if (job.isBookmarked) {
                android.R.drawable.btn_star_big_on
            } else {
                android.R.drawable.btn_star_big_off
            }
            btnBookmark.setImageResource(starRes)

            btnBookmark.setOnClickListener {
                btnBookmark.animate()
                    .scaleX(1.25f)
                    .scaleY(1.25f)
                    .setDuration(120)
                    .withEndAction {
                        btnBookmark.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    }
                    .start()
                onBookmarkClick(job)
            }

            root.setOnClickListener {
                onJobClick(job)
            }
        }

        val anim = AnimationUtils.loadAnimation(holder.itemView.context, R.anim.item_slide_up)
        anim.interpolator = OvershootInterpolator(0.8f)
        holder.itemView.startAnimation(anim)
    }

    override fun getItemCount(): Int = jobs.size

    fun updateData(newJobs: List<JobModel>) {
        jobs = newJobs
        notifyDataSetChanged()
    }
}