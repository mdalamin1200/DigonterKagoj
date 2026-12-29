# দিগন্তের কাগজ – Android WebView অ্যাপ

`https://digonterkagoj.com` ওয়েবসাইটের জন্য একটি WebView অ্যাপ। GitHub Actions দিয়ে APK তৈরি হয়, নিজের কম্পিউটারে Android Studio লাগে না।

## অ্যাপের বৈশিষ্ট্য

- **স্প্ল্যাশ স্ক্রিন:** লোগো ও টেকলাইন অ্যানিমেশনসহ দেখায়। ন্যূনতম সময় (`MIN_SPLASH_MS`) এবং ওয়েবসাইট লোড হওয়া – দুটোই শেষ হলে স্প্ল্যাশ সরে যায়।
- **নেটওয়ার্ক/এরর স্ক্রিন:** ইন্টারনেট না থাকলে বা পেজ লোড ব্যর্থ হলে পালসিং রিং ও ভাসমান ওয়াইফাই আইকনসহ আলাদা স্ক্রিন দেখায়। "আবার চেষ্টা করুন" বাটনে নতুন করে লোড হয়।
- **ফুল-স্ক্রিন ওয়েবসাইট:** কোনো হেডার, নেভিগেশন বা অ্যাকশন বার নেই। শুধু হোম পেজ এবং ওয়েবসাইটের পেজ।
- **লিংক হ্যান্ডলিং:**
  - ওয়েবসাইটের ভেতরের লিংক অ্যাপের ভেতরেই খোলে।
  - বাইরের লিংক (ফেসবুক, ইউটিউব, মেইল, ফোন ইত্যাদি) সংশ্লিষ্ট অ্যাপে খোলে। অ্যাপ না থাকলে ব্রাউজারে খোলে।
  - `target="_blank"` লিংকও একই নিয়মে কাজ করে।
  - `intent://` লিংক এবং `browser_fallback_url` সাপোর্ট করে।
- **ডাউনলোড:** ফাইল ডাউনলোড করা যায়। Android 9 বা তার নিচে স্টোরেজ অনুমতি চাওয়া হয়। ফাইল `Downloads` ফোল্ডারে যায়।
- **ফাইল আপলোড:** ওয়েবসাইটের ফর্মে ফাইল আপলোড করা যায়।
- **এক্সিট পপআপ:** ওয়েবসাইটের আগের পেজে ফিরতে না পারলে ব্যাক বাটনে সুন্দর ডিজাইনের "অ্যাপ থেকে বের হবেন?" পপআপ আসে।
- **ডিপ লিংক:** `digonterkagoj.com` লিংক অন্য অ্যাপ থেকে খুললে এই অ্যাপ খোলে।

## প্রজেক্ট কাঠামো

```
DigonterKagojApp/
├── .github/workflows/build-apk.yml   # GitHub Actions – APK বানানোর ওয়ার্কফ্লো
├── app/
│   ├── build.gradle                  # অ্যাপ বিল্ড কনফিগ, সাইনিং
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/fonts/             # Noto Serif Bengali ফন্ট (CI-তে নামানো হয়)
│       ├── java/com/digonterkagoj/app/
│       │   ├── AppConfig.kt          # URL, স্প্ল্যাশ সময় ইত্যাদি
│       │   ├── MainActivity.kt       # WebView, স্প্ল্যাশ, এরর স্ক্রিন, ডাউনলোড, এক্সিট পপআপ
│       │   └── UrlRouter.kt          # কোন লিংক অ্যাপে, কোনটা বাইরে খুলবে
│       └── res/
│           ├── layout/activity_main.xml
│           ├── layout/dialog_exit.xml
│           ├── drawable/             # বাটন, কার্ড, রিং, আইকন
│           ├── drawable-nodpi/splash_logo.png
│           └── values/               # রং, স্ট্রিং, থিম
├── build.gradle
├── settings.gradle
└── gradle.properties
```

## ধাপে ধাপে: GitHub থেকে APK বানানো

### ১. রিপোজিটরি তৈরি করুন
1. GitHub-এ নতুন রিপোজিটরি বানান, যেমন `digonter-kagoj-app`।
2. এই ফোল্ডারের সব ফাইল আপলোড করুন বা push করুন:
   ```bash
   cd DigonterKagojApp
   git init
   git add .
   git commit -m "Initial commit: Digonter Kagoj WebView app"
   git branch -M main
   git remote add origin https://github.com/<আপনার-ইউজারনেম>/digonter-kagoj-app.git
   git push -u origin main
   ```

### ২. APK ডাউনলোড করুন
1. রিপোজিটরিতে **Actions** ট্যাবে যান।
2. **Build APK** ওয়ার্কফ্লো চলতে থাকবে বা শেষ হবে। শেষ হলে সেটিতে ক্লিক করুন।
3. নিচে **Artifacts**-এ `DigonterKagoj-debug-apk` ডাউনলোড করুন। ZIP-এর ভেতরে `app-debug.apk` থাকবে।
4. ফোনে APK ইনস্টল করুন। "অজানা উৎস থেকে ইনস্টল" অনুমতি দিতে হবে।

ম্যানুয়ালি চালাতে চাইলে: **Actions → Build APK → Run workflow**।

### ৩. Play Store-এর জন্য সাইন করা Release APK (ঐচ্ছিক)
Debug APK নিজেরা ব্যবহারের জন্য ভালো। Play Store-এ দিতে হলে signed release APK লাগবে।

**কী-স্টোর তৈরি (একবারই):**
```bash
keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias digonter
```
পাসওয়ার্ড ও alias মনে রাখুন। `release.jks` ফাইল কখনো রিপোজিটরিতে commit করবেন না।

**GitHub Secrets যোগ করুন:** রিপোজিটরি → Settings → Secrets and variables → Actions → New repository secret

| Secret নাম | কী দেবেন |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w 0 release.jks` কমান্ডের আউটপুট (macOS-এ `base64 -i release.jks`) |
| `KEYSTORE_PASSWORD` | কী-স্টোরের পাসওয়ার্ড |
| `KEY_ALIAS` | `digonter` (বা যা দিয়েছেন) |
| `KEY_PASSWORD` | কী-এর পাসওয়ার্ড |

Secrets যোগ হলে পরের বার workflow-তে `DigonterKagoj-release-apk` artifact-ও তৈরি হবে।

## কাস্টমাইজ

- **ওয়েবসাইট URL বা অ্যাপ নাম:** `app/src/main/java/com/digonterkagoj/app/AppConfig.kt`
- **স্প্ল্যাশ স্ক্রিনের সময়:** `AppConfig.MIN_SPLASH_MS` (মিলিসেকেন্ড)
- **স্প্ল্যাশ লেখা:** `app/src/main/res/values/strings.xml` → `splash_tagline`
- **লোগো বদলাতে:** `app/src/main/res/drawable-nodpi/splash_logo.png` প্রতিস্থাপন করুন
- **রং:** `app/src/main/res/values/colors.xml`
- **Applicaton ID / package:** `app/build.gradle`-এর `applicationId` এবং `namespace`। পরিবর্তন করলে `java/com/digonterkagoj/app` ফোল্ডার নামও মিলিয়ে নিন।
- **Noto Serif Bengali ফন্ট:** Workflow নিজে Google Fonts থেকে নামিয়ে `app/src/main/assets/fonts/NotoSerifBengali-Bold.ttf` বানায়। আগে থেকে ফাইল রেখে দিলে সেটিই ব্যবহৃত হবে। ফন্ট না পেলে Android-এর সাধারণ serif ফন্ট ব্যবহার হয়, অ্যাপ বন্ধ হয় না।

## ডিপ লিংক / অ্যাপ লিংক যাচাই (ঐচ্ছিক)

Android-এ `digonterkagoj.com` লিংক সরাসরি অ্যাপে খুলতে চাইলে ওয়েবসাইটের রুটে এই ফাইলটি রাখুন:

`https://digonterkagoj.com/.well-known/assetlinks.json`

```json
[
  {
    "relation": ["delegate_permission/common.handle_all_urls"],
    "target": {
      "namespace": "android_app",
      "package_name": "com.digonterkagoj.app",
      "sha256_cert_fingerprints": ["<আপনার release APK-এর SHA-256 fingerprint>"]
    }
  }
]
```

SHA-256 বের করতে: `keytool -list -v -keystore release.jks -alias digonter`

## বিশেষ নোট

- এই অ্যাপ কোড ওয়েবসাইটের কন্টেন্ট পরিবর্তন করে না। ওয়েবসাইট যেমন থাকবে, অ্যাপেও তেমনই দেখাবে।
- `blob:` URL-এর ডাউনলোড সরাসরি কাজ করে না। এটি ওয়েবসাইট কোড পরিবর্তনের মাধ্যমে ঠিক করা যায়।
- Google Play-এর নীতি অনুযায়ী ওয়েবভিউ অ্যাপ হলে অ্যাপের মধ্যে যথেষ্ট কার্যকারিতা থাকা দরকার। প্রকাশের আগে অ্যাপ বিবরণ ও প্রাইভেসি পলিসি যোগ করুন।
