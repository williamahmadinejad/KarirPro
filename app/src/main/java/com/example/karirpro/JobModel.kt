package com.example.karirpro

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ApplicantModel(
    val id: String,
    val name: String,
    val roleExperience: String,
    val cvFileName: String,
    val coverNote: String,
    val appliedTime: String,
    val matchScore: Int,
    var status: String = "Menunggu Review HRD",
    var interviewSchedule: String? = null,
    val isCurrentUserAccount: Boolean = false
)

data class JobModel(
    val id: String,
    val title: String,
    val company: String,
    val location: String,
    val workType: String,
    val salaryRange: String,
    val salaryMinMillions: Int,
    val matchScore: Int,
    val postedTime: String,
    val logoColorHex: String,
    val skills: List<String>,
    val description: String,
    val requirements: String,
    var isBookmarked: Boolean = false,
    var applicationStatus: String? = null,
    var appliedCvName: String? = null,
    var coverNote: String? = null,
    var isUserCreated: Boolean = false,
    var isModerationApproved: Boolean = true,
    var isInterviewConfirmed: Boolean = false,
    var reviewCompleteAtMillis: Long = 0L,
    val applicants: MutableList<ApplicantModel> = mutableListOf()
)

object JobRepository {

    fun createDefaultApplicants(jobTitle: String): MutableList<ApplicantModel> = mutableListOf(
        ApplicantModel(
            id = "APL-${System.currentTimeMillis()}-1",
            name = "Rizky Pratama",
            roleExperience = "3 Tahun Pengalaman • $jobTitle",
            cvFileName = "CV_Rizky_Pratama_2026.pdf",
            coverNote = "Saya berpengalaman membangun aplikasi skala produksi dan siap bergabung segera.",
            appliedTime = "Baru saja",
            matchScore = 95
        ),
        ApplicantModel(
            id = "APL-${System.currentTimeMillis()}-2",
            name = "Nadia Putri S.Kom",
            roleExperience = "2 Tahun Pengalaman • Mobile & API",
            cvFileName = "Resume_Nadia_Putri.pdf",
            coverNote = "Tertarik berkontribusi mengembangkan produk digital di tim Anda.",
            appliedTime = "5 menit lalu",
            matchScore = 91
        )
    )

    fun getInitialJobs(): MutableList<JobModel> = mutableListOf(
        JobModel(
            id = "JOB-01",
            title = "Android Kotlin Developer",
            company = "GoTo Financial",
            location = "Jakarta Selatan",
            workType = "Hybrid",
            salaryRange = "Rp 14.000.000 - 20.000.000",
            salaryMinMillions = 14,
            matchScore = 96,
            postedTime = "1 jam lalu",
            logoColorHex = "#10B981",
            skills = listOf("Kotlin", "Jetpack", "MVVM", "REST API"),
            description = "Mengembangkan fitur pembayaran digital berskala jutaan pengguna aktif harian dengan arsitektur modern dan performa tinggi.",
            requirements = "• Menguasai Kotlin dan Android SDK\n• Memahami arsitektur MVVM & Clean Architecture\n• Terbiasa menggunakan Git dan integrasi RESTful API"
        ),
        JobModel(
            id = "JOB-02",
            title = "UI/UX Product Designer",
            company = "Traveloka",
            location = "Tangerang",
            workType = "Remote",
            salaryRange = "Rp 12.000.000 - 17.500.000",
            salaryMinMillions = 12,
            matchScore = 92,
            postedTime = "3 jam lalu",
            logoColorHex = "#2563EB",
            skills = listOf("Figma", "Design System", "Prototyping", "UX Research"),
            description = "Merancang pengalaman pemesanan perjalanan lintas platform yang intuitif dan estetis dari tahap riset hingga prototipe interaktif.",
            requirements = "• Portofolio kuat di bidang Mobile App UI/UX\n• Mahir menggunakan Figma & komponen Design System\n• Mampu melakukan usability testing secara mandiri"
        ),
        JobModel(
            id = "JOB-03",
            title = "Backend Engineer (Kotlin / Spring)",
            company = "Bank Jago",
            location = "Jakarta Pusat",
            workType = "Hybrid",
            salaryRange = "Rp 16.000.000 - 23.000.000",
            salaryMinMillions = 16,
            matchScore = 90,
            postedTime = "5 jam lalu",
            logoColorHex = "#D97706",
            skills = listOf("Kotlin", "Spring Boot", "PostgreSQL", "Kafka"),
            description = "Membangun layanan microservices perbankan digital yang aman, terukur, dan memiliki latensi rendah.",
            requirements = "• Pengalaman membangun REST API dengan Kotlin atau Java\n• Memahami database relasional & optimasi query\n• Familiar dengan Docker dan CI/CD"
        ),
        JobModel(
            id = "JOB-04",
            title = "Flutter Mobile Developer",
            company = "Ruangguru",
            location = "Jakarta Selatan",
            workType = "Remote",
            salaryRange = "Rp 11.000.000 - 16.000.000",
            salaryMinMillions = 11,
            matchScore = 88,
            postedTime = "7 jam lalu",
            logoColorHex = "#0284C7",
            skills = listOf("Flutter", "Dart", "BLoC", "Firebase"),
            description = "Mengembangkan aplikasi pembelajaran interaktif untuk siswa di seluruh Indonesia dengan animasi mulus.",
            requirements = "• Menguasai Dart & state management (BLoC/Riverpod)\n• Berpengalaman merilis aplikasi ke Play Store\n• Teliti terhadap detail UI responsif"
        ),
        JobModel(
            id = "JOB-05",
            title = "Data Analyst & BI Specialist",
            company = "Tokopedia",
            location = "Jakarta",
            workType = "Hybrid",
            salaryRange = "Rp 11.500.000 - 15.500.000",
            salaryMinMillions = 11,
            matchScore = 85,
            postedTime = "1 hari lalu",
            logoColorHex = "#16A34A",
            skills = listOf("SQL", "Python", "Data Mining", "Tableau"),
            description = "Menganalisis perilaku transaksi merchant dan menyusun dashboard strategis berbasis data untuk tim produk.",
            requirements = "• Mahir SQL tingkat lanjut dan Python (Pandas)\n• Memahami teknik clustering/segmentasi pelanggan\n• Mampu memvisualisasikan insight bisnis dengan jelas"
        ),
        JobModel(
            id = "JOB-06",
            title = "Frontend React & Next.js Developer",
            company = "Blibli",
            location = "Jakarta Barat",
            workType = "On-site",
            salaryRange = "Rp 10.500.000 - 15.000.000",
            salaryMinMillions = 10,
            matchScore = 84,
            postedTime = "1 hari lalu",
            logoColorHex = "#1D4ED8",
            skills = listOf("React", "TypeScript", "Next.js", "Tailwind"),
            description = "Membangun antarmuka e-commerce cepat dengan optimasi SEO dan Core Web Vitals.",
            requirements = "• Menguasai React, TypeScript, dan HTML/CSS modern\n• Paham state management dan integrasi API\n• Terbiasa bekerja dalam sprint Agile"
        )
    )

    fun saveState(context: Context, jobs: List<JobModel>) {
        val prefs = context.getSharedPreferences("KarirProState", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val customArray = JSONArray()

        for (job in jobs) {
            editor.putBoolean("bm_${job.id}", job.isBookmarked)
            editor.putString("st_${job.id}", job.applicationStatus)
            editor.putString("cv_${job.id}", job.appliedCvName)
            editor.putString("nt_${job.id}", job.coverNote)
            editor.putBoolean("ic_${job.id}", job.isInterviewConfirmed)
            editor.putBoolean("ma_${job.id}", job.isModerationApproved)
            editor.putLong("rv_${job.id}", job.reviewCompleteAtMillis)

            val appArray = JSONArray()
            for (apl in job.applicants) {
                appArray.put(JSONObject().apply {
                    put("id", apl.id)
                    put("name", apl.name)
                    put("roleExperience", apl.roleExperience)
                    put("cvFileName", apl.cvFileName)
                    put("coverNote", apl.coverNote)
                    put("appliedTime", apl.appliedTime)
                    put("matchScore", apl.matchScore)
                    put("status", apl.status)
                    put("interviewSchedule", apl.interviewSchedule ?: "")
                    put("isCurrentUserAccount", apl.isCurrentUserAccount)
                })
            }
            editor.putString("ap_${job.id}", appArray.toString())

            if (job.isUserCreated) {
                val obj = JSONObject().apply {
                    put("id", job.id)
                    put("title", job.title)
                    put("company", job.company)
                    put("location", job.location)
                    put("workType", job.workType)
                    put("salaryRange", job.salaryRange)
                    put("salaryMinMillions", job.salaryMinMillions)
                    put("matchScore", job.matchScore)
                    put("postedTime", job.postedTime)
                    put("logoColorHex", job.logoColorHex)
                    put("skills", job.skills.joinToString(","))
                    put("description", job.description)
                    put("requirements", job.requirements)
                }
                customArray.put(obj)
            }
        }
        editor.putString("custom_jobs_json", customArray.toString())
        editor.apply()
    }

    fun restoreState(context: Context, jobs: MutableList<JobModel>) {
        val prefs = context.getSharedPreferences("KarirProState", Context.MODE_PRIVATE)
        val customJson = prefs.getString("custom_jobs_json", null)
        if (!customJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(customJson)
                for (i in arr.length() - 1 downTo 0) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.getString("id")
                    if (jobs.none { it.id == id }) {
                        jobs.add(
                            0,
                            JobModel(
                                id = id,
                                title = obj.getString("title"),
                                company = obj.getString("company"),
                                location = obj.getString("location"),
                                workType = obj.getString("workType"),
                                salaryRange = obj.getString("salaryRange"),
                                salaryMinMillions = obj.getInt("salaryMinMillions"),
                                matchScore = obj.getInt("matchScore"),
                                postedTime = obj.getString("postedTime"),
                                logoColorHex = obj.getString("logoColorHex"),
                                skills = obj.getString("skills").split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                description = obj.getString("description"),
                                requirements = obj.getString("requirements"),
                                isUserCreated = true
                            )
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }

        for (job in jobs) {
            job.isBookmarked = prefs.getBoolean("bm_${job.id}", false)
            job.applicationStatus = prefs.getString("st_${job.id}", null)
            job.appliedCvName = prefs.getString("cv_${job.id}", null)
            job.coverNote = prefs.getString("nt_${job.id}", null)
            job.isInterviewConfirmed = prefs.getBoolean("ic_${job.id}", false)
            job.isModerationApproved = prefs.getBoolean("ma_${job.id}", true)
            job.reviewCompleteAtMillis = prefs.getLong("rv_${job.id}", 0L)

            val appJson = prefs.getString("ap_${job.id}", null)
            if (!appJson.isNullOrBlank()) {
                try {
                    val arr = JSONArray(appJson)
                    job.applicants.clear()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        job.applicants.add(
                            ApplicantModel(
                                id = o.getString("id"),
                                name = o.getString("name"),
                                roleExperience = o.getString("roleExperience"),
                                cvFileName = o.getString("cvFileName"),
                                coverNote = o.getString("coverNote"),
                                appliedTime = o.getString("appliedTime"),
                                matchScore = o.getInt("matchScore"),
                                status = o.getString("status"),
                                interviewSchedule = o.optString("interviewSchedule").ifEmpty { null },
                                isCurrentUserAccount = o.optBoolean("isCurrentUserAccount", false)
                            )
                        )
                    }
                } catch (_: Exception) {
                }
            } else if (job.isUserCreated && job.applicants.isEmpty()) {
                job.applicants.addAll(createDefaultApplicants(job.title))
            }
        }
    }
}