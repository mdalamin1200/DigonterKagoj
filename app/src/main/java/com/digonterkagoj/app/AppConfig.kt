package com.digonterkagoj.app

/**
 * অ্যাপের মূল কনফিগারেশন। ওয়েবসাইট বা স্প্ল্যাশের সময় বদলাতে এখানে পরিবর্তন করুন।
 */
object AppConfig {
    /** প্রথমে যে পেজ খুলবে */
    const val HOME_URL = "https://digonterkagoj.com"

    /** এই ডোমেইনের লিংক অ্যাপের ভেতরে খুলবে */
    const val HOST = "digonterkagoj.com"

    /** স্প্ল্যাশ স্ক্রিন কমপক্ষে এতক্ষণ দেখাবে (মিলিসেকেন্ড) */
    const val MIN_SPLASH_MS = 2500L
}
