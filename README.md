# K-Combo Auto

AI (expectimax) yang baca papan K-Combo dari skrin dan swipe sendiri.

## Bina APK (tanpa Android Studio)
1. Cipta repo baharu di GitHub, upload semua fail dalam folder ini (termasuk folder `.github`).
2. Tab **Actions** > **Build APK** > **Run workflow**. Tunggu hijau (~3-5 minit).
3. Buka run tu, muat turun artifact **kcombo-auto-apk**, unzip, install `app-debug.apk`.

## Guna
1. Buka app > **Aktifkan Accessibility** > pilih *K-Combo Swipe* > ON.
   Android 13+: kalau butang dikelabukan, pergi Settings > Apps > K-Combo Auto > menu ⋮ > *Allow restricted settings*.
2. Tekan **Mula auto-main** > Start now (benarkan rakaman skrin).
3. Buka game K-Combo hingga papan 4x4 nampak. AI mula swipe sendiri.
4. Henti: butang **Henti** dalam app atau dalam notifikasi.

Papan yang dibaca dipaparkan dalam app (nombor 1-9 = 🍿📦🍟☕🥤🥧🍳🌯🍔, 0 = kosong).
