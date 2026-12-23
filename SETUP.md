# Local backend and Android setup

Run these commands from the repository root unless a command changes directory. This guide uses a local development database and the debug Android build. Use Node.js 24, PostgreSQL 16+, Docker with Compose, JDK 17, Android SDK platform tools (`adb`), and an Android SDK installed for Gradle.

## 1. Start the backend

```bash
node --version                 # must be 24.x
npm ci
docker compose up -d redis
docker compose ps
createdb -h localhost -U postgres notekoi_dev
cp apps/api/.env.example apps/api/.env
```

Edit `apps/api/.env` before continuing. Set `DATABASE_URL` to the new `notekoi_dev` database with your PostgreSQL username and password, `REDIS_URL=redis://localhost:6379`, `STORAGE_PROVIDER=LOCAL`, and a unique `JWT_SECRET` of at least 32 characters. Keep `.env` out of Git. The example `TEST_DATABASE_URL` must point to a **separate disposable database** before running API tests. SMTP is needed for real email flows; without it, email delivery cannot be verified.

```bash
npm run db:generate
npm run db:deploy
npm run dev:api
```

Leave the API terminal open. In another terminal, check:

```bash
curl --fail http://localhost:5000/health
```

The response should report both database and Redis as `ok`. To populate a fresh development database with demo accounts, set `SEED_PASSWORD` in `apps/api/.env` and run `npm run db:seed`. **Seeding rebuilds the demo dataset**; do not run it against a database containing data you need to keep.

The optional web app runs in another terminal:

```bash
cp apps/web/.env.example apps/web/.env.local
npm run dev:web
```

## 2. Build the Android debug app

The Android API address is baked into the APK at build time. Using `adb reverse` lets both USB and wireless ADB devices reach the host backend through the device's `localhost`, without relying on a changing Wi-Fi address. Run this from the repository root:

```bash
cd apps/android
API_BASE_URL='http://localhost:5000' ./gradlew :app:assembleDebug --rerun-tasks
cd ../..
```

`--rerun-tasks` matters when changing `API_BASE_URL`: Gradle may otherwise reuse an older generated `BuildConfig`. The debug manifest permits local HTTP; production builds require an HTTPS API. Never put a machine-specific address into source control.

## 3A. Connect over USB

On the phone, enable **Developer options** and **USB debugging**, connect the cable, and accept the phone's debugging prompt. Then run:

```bash
adb devices -l
adb -s DEVICE_SERIAL reverse tcp:5000 tcp:5000
adb -s DEVICE_SERIAL install -r apps/android/app/build/outputs/apk/debug/app-debug.apk
adb -s DEVICE_SERIAL shell am start -n com.notekoi.app/.MainActivity
```

Replace `DEVICE_SERIAL` with the serial shown by `adb devices -l`. `install -r` updates the app while preserving its data. Stop if installation reports a signing mismatch; do not uninstall or clear the phone's app data to work around it.

## 3B. Connect with wireless debugging

The computer and phone must be on the same network. On Android 11 or newer, enable **Wireless debugging** in Developer options. Open **Pair device with pairing code** and use its pairing address and port for `adb pair`. Then use the **main Wireless debugging screen's** address and port for `adb connect`; the two ports are usually different.

```bash
adb pair PHONE_IP:PAIRING_PORT
# Enter the pairing code shown on the phone when prompted.
adb connect PHONE_IP:DEBUG_PORT
adb devices -l
adb -s PHONE_IP:DEBUG_PORT reverse tcp:5000 tcp:5000
adb -s PHONE_IP:DEBUG_PORT install -r apps/android/app/build/outputs/apk/debug/app-debug.apk
adb -s PHONE_IP:DEBUG_PORT shell am start -n com.notekoi.app/.MainActivity
```

If wireless ADB disconnects, reconnect with `adb connect PHONE_IP:DEBUG_PORT`, confirm `adb devices -l` says `device`, and repeat `adb reverse`. Re-pair only if the phone requests it or the debug port changes. If USB and wireless entries refer to the same phone, always pass `-s` with the intended serial.

## Verify and troubleshoot

```bash
adb -s DEVICE_SERIAL reverse --list
adb -s DEVICE_SERIAL shell am force-stop com.notekoi.app
adb -s DEVICE_SERIAL shell am start -W -n com.notekoi.app/.MainActivity
adb -s DEVICE_SERIAL logcat -d -s AndroidRuntime:E
```

`am start -W` reports launch time; repeat it to compare cold launches. If the app opens but cannot load data, confirm `/health`, the ADB connection, the reverse mapping, and that the APK was rebuilt with the intended `API_BASE_URL`. A saved login belongs to its original backend: switching an installed app to a different backend can invalidate that session. Use a fresh test install or account when changing backends.

For automated API tests, create a separate throwaway PostgreSQL database and isolated Redis instance; never point `TEST_DATABASE_URL` at `notekoi_dev` or a shared database. See [AGENTS.md](AGENTS.md) for this repository's verification rules.
