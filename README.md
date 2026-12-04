# प्रस्थानत्रयी (Prasthana Trayi) — Offline Android Reader

Offline Android reader for the **Prasthana Trayi** (10 Principal Upanishads, Brahma Sutras, and Srimad Bhagavad Gita) with **Moola Mantra/Sutra/Shloka**, **Sri Shankara Bhashya**, and **Anandagiri Teeka** (*Nyayanirnaya* for Brahma Sutras), sourced from [Advaita Sharada (Sringeri)](https://advaitasharada.sringeri.net/).

## How to Get Your Offline APK (No Android Studio Needed)

1. Create a **new private repository** on GitHub.
2. Unzip this project and upload/push all files (including the `.github/` folder) to the `main` branch.
3. Open the **Actions** tab in your GitHub repository.
4. Wait ~3–5 minutes for the **Build Offline Prasthana Trayi APK** workflow to finish:
   - It automatically fetches all 10 Upanishads, Brahma Sutras, and Bhagavad Gita with Shankara Bhashya & Anandagiri Teeka from `advaitasharada.sringeri.net`.
   - Bundles them into `app/src/main/assets/prasthana_trayi/`.
   - Compiles `app-debug.apk`.
5. Click the completed workflow run and download **PrasthanaTrayi-Offline-APK** under **Artifacts**.
6. Unzip and install `app-debug.apk` on your Android phone. Once installed, it requires **zero internet access**.
