# 하루 통제실 + Placelock (Android)

TNW경영아카데미 2027 세무사 객관식 종합반 **수강생 공용** 안드로이드 앱입니다.
웹 미니앱 `하루 통제실`을 앱 안에 내장하고, **장소/Wi-Fi 기반 잠금(Placelock)** 으로
오늘의 강제 숙제를 끝내기 전까지 딴짓 앱을 차단합니다.

- 패키지명: `com.tnw.harucontrol`
- 버전: **1.1.0** (`versionCode 2`) — **원격 URL 자동 업데이트** 추가
- 플랫폼: Android 8.0(API 26) 이상, `compileSdk/targetSdk 34`
- 언어: Kotlin · AndroidX · Material3
- 개인정보 수집 0건 — 모든 기록은 기기 안(`SharedPreferences`, WebView `localStorage`)에만 저장됩니다.

### 🔄 원격 URL 자동 업데이트 (v1.1.0)

앱을 열 때마다 기본 주소 **`https://enoch4040-hub.github.io/CTA-study/haru-control.html`** 에서
최신 `하루 통제실` 페이지를 **캐시 우회 쿼리(`?t=…`) + `LOAD_NO_CACHE`** 로 불러옵니다.
이제 웹 페이지를 수정해 `CTA-study`에 푸시하기만 하면 **APK 재설치 없이** 다음 실행부터 최신판이 뜹니다.

- **오프라인·네트워크 오류·HTTP 오류·SSL 오류·12초 시간 초과** 시 자동으로 내장 `file:///android_asset/index.html`로 폴백 (빈 화면·에러 화면 없음)
- `window.HaruNative` 브리지와 강제 숙제 자동 동기화 스크립트(`SYNC_JS`)는 **내장 페이지와 신뢰된 HTTPS 호스트 `enoch4040-hub.github.io`에서만** 연결 (다른 원격 주소는 브리지 없이 표시)
- `Placelock 설정` → **`0. 원격 대시보드 (자동 업데이트)`** 에서 원격 URL 입력·**저장**·**기본값 복원**·**지금 새로고침** 가능 (앞으로 개인 페이지 주소가 바뀌어도 APK 재설치 불필요)
- 원격 페이지(`https://…`)와 내장 페이지(`file://…`)는 WebView 저장소(origin)가 분리되어 `localStorage` 기록은 각각 따로 저장됩니다. 원격에서 내장으로 폴백된 경우에도 페이지는 정상 동작합니다.

---

## 1. APK 받기

빌드는 GitHub Actions가 자동으로 합니다 (`main` 브랜치에 푸시할 때마다).

> **현재 상태 (2026-12-28):** Actions 워크플로 파일 `.github/workflows/build-apk.yml`은 준비되어 있으나,
> 이 저장소에 연결된 GitHub 쓰기 권한에 `workflows` 범위가 없어 아직 저장소에 커밋되지 않았습니다.
> 그 전까지는 아래 **로컬 빌드 APK**를 사용하세요 (같은 Gradle 8.7 / JDK 17 / Android SDK 34 구성으로 빌드 성공).
>
> - 파일: `downloads/HaruControl-TNW-v1.1-auto-update-debug.apk` (v1.1.0 · versionCode 2 · 5,720,011 bytes, `com.tnw.harucontrol`, minSdk 26 / targetSdk 34 · v1.0.0과 동일 debug keystore 서명이라 그대로 덮어쓰기 설치 가능)
> - 이전 버전: `downloads/HaruControl-TNW-debug.apk` (v1.0.0 · versionCode 1)
> - 로컬 재현: JDK 17 + Gradle 8.7 + `ANDROID_HOME`(platforms;android-34, build-tools;34.0.0) 설정 후 `gradle assembleDebug`
> - 워크플로 활성화 방법: `.github/workflows/build-apk.yml` 파일을 저장소에 커밋 (Workflows 쓰기 권한이 있는 연결/토큰으로 `git push`, 또는 GitHub 웹 `Add file → Create new file`에 같은 경로로 내용 붙여넣기). 올라가면 이후 `main` 푸시마다 APK·`latest-build` 릴리스가 자동 갱신됩니다.

1. **가장 쉬운 방법 — Releases (워크플로 파일 추가 후)**
   - 저장소 오른쪽 **Releases** → **`latest-build`** → Assets의 **`HaruControl-TNW-debug.apk`** 다운로드
   - URL: `https://github.com/enoch4040-hub/Haru-control/releases/tag/latest-build`
2. **Actions 아티팩트**
   - **Actions** 탭 → 가장 최근 **Build Android APK** (초록불) → 아래 **Artifacts** → `HaruControl-TNW-debug` 다운로드 (zip 안에 APK)

## 2. 설치

1. 받은 `HaruControl-TNW-debug.apk`를 안드로이드 폰에서 연다.
2. "알 수 없는 앱 설치" 허용을 묻으면 파일 관리자/브라우저에 허용한다.
3. 설치 후 **하루 통제실** 앱을 연다. (debug 서명 APK라 업데이트도 같은 파일로 덮어쓰면 된다.)

## 3. 처음 한 번만: 권한 온보딩

앱 오른쪽 아래 **⚙(잠금 중이면 🔒) 버튼** → **Placelock 설정** 화면에서 4가지 권한을 허용합니다.
화면에 각 권한이 **허용(초록) / 필요(빨강)** 배지로 표시되고, `설정` 버튼으로 해당 시스템 화면으로 이동합니다.

| 권한 | 왜 필요한가 |
|---|---|
| ① 사용 정보 접근 (앱 사용 기록) | `UsageStatsManager` 보조 차단 — 접근성 서비스가 꺼져 있어도 잠금 중 차단 앱을 막음 |
| ② 접근성 서비스 (`하루 통제실 앱 차단 (Placelock)`) | **핵심** — 차단 대상 앱이 열리는 순간 즉시 잠금 화면으로 전환 |
| ③ 다른 앱 위에 표시 | 잠금 화면(`BlockActivity`)을 다른 앱 위에 띄우기 위함 |
| ④ 위치 | 현재 Wi-Fi 이름(SSID) 읽기, 등록한 위치 반경 안/밖 판정 |

- 안드로이드 13 이상에서는 **알림** 권한도 함께 허용하면 Placelock 상태 알림이 보입니다.
- 안드로이드 14 이상에서 재부팅 후에도 자동 감시가 유지되게 하려면, 앱 정보 → 권한 → 위치 → **항상 허용**을 선택하세요.
- 접근성 서비스는 안드로이드 보안 정책상 **사용자가 직접 켜야** 합니다(앱이 대신 켤 수 없음).

## 4. 장소 등록과 사용법

`Placelock 설정` → **2. 장소 잠금(Placelock)**

- **Wi-Fi 장소**: 학원/독서실 Wi-Fi에 연결된 상태에서 `현재 Wi-Fi로 추가` (또는 SSID 직접 입력 후 `입력한 SSID 추가`)
- **위치 장소**: 반경(m)을 정하고 `현재 위치 저장` → 위도·경도·반경이 장소로 저장
- 장소는 여러 곳 등록할 수 있고, 목록에서 `삭제` 가능
- `Placelock 사용` 스위치를 켜면 감시가 시작됩니다 (포그라운드 서비스, 10초마다 확인, 상태 알림 표시)

### 잠금 규칙

```
잠금 ON  =  Placelock 켜짐
          AND  (등록한 Wi-Fi에 연결됨 OR 등록한 위치 반경 안)
          AND  오늘의 강제 숙제 미완료
          AND  긴급 15분 해제 중이 아님
```

- 잠금 중 **허용 앱(화이트리스트)** 이외의 앱을 열면 즉시 `잠금 중` 화면이 뜹니다.
- 기본 허용: 하루 통제실(본인), 전화, 문자, 설정, 계산기, 사전.
  설정 화면 **5. 허용 앱**에서 체크박스로 편집할 수 있습니다.
- 시스템 UI, 키보드, 권한 창, 앱 자체 UI는 항상 허용됩니다.
- **오늘의 강제 숙제**를 모두 완료하면 잠금이 자동으로 풀립니다.

### 오늘의 강제 숙제 자동 동기화

앱에 내장된 하루 통제실 페이지는 `🔒 오늘의 강제 숙제`(밀린 숙제 포함)를 자동 배정합니다.
앱은 페이지가 로드된 뒤 스크립트를 주입해 2초마다 페이지의 `hwStats(today())`를 읽어
**남은 강제 숙제(오늘 + 밀린 숙제)가 0건이면 `완료`**, 아니면 `미완료`로 네이티브 잠금 상태에 반영합니다.

- 페이지에서 숙제를 다시 미완료로 바꾸거나, 새벽 4시에 날짜가 바뀌면 자동으로 다시 잠깁니다.
- 하루 통제실의 하루 경계는 웹 페이지와 동일하게 **새벽 4시**입니다.
- 페이지가 강제 숙제 기능을 제공하지 않는 버전이면 설정 화면의 스위치가 **수동 모드**로 활성화됩니다.

### 긴급 15분 해제

잠금 중 급하게 차단 앱을 써야 할 때만 사용합니다.

- **하루 최대 2회**, **1회 15분**만 해제 (15분이 지나면 자동으로 다시 잠김)
- 잠금 화면 또는 설정의 `긴급 해제 서약문 쓰기` → 한국어 179자(공백 제외 132자) 서약문을
  **복사·붙여넣기·자동완성 없이** 한 글자도 틀리지 않고 입력해야 해제 버튼이 열림
- 오타가 나면 "일치 N자 — N+1번째 글자부터 다릅니다" 안내 표시

## 5. 내장 하루 통제실 페이지 교체 방법

내장 페이지는 `app/src/main/assets/index.html` 입니다. 현재 `haru-control/index.html` 사본이 들어 있습니다.
(평소에는 위 **원격 URL 자동 업데이트**가 우선 로드되며, 이 내장 페이지는 오프라인 폴백용입니다.)

웹 미니앱이 업데이트되면:

```bash
cp ../haru-control/index.html app/src/main/assets/index.html
git add app/src/main/assets/index.html
git commit -m "Update bundled 하루 통제실 page"
git push origin main
```

푸시하면 Actions가 자동으로 새 APK를 빌드해 `latest-build` 릴리스에 올립니다.

> 앱은 페이지 HTML을 수정하지 않습니다. 강제 숙제 동기화 스크립트는 WebView `onPageFinished`에서 런타임으로 주입합니다.

## 6. JS Bridge (`window.HaruNative`)

내장 페이지의 스크립트에서 아래 메서드를 호출할 수 있습니다.

| 메서드 | 설명 |
|---|---|
| `HaruNative.setHomeworkComplete(done: Boolean)` | 오늘의 강제 숙제 완료 여부를 저장하고 잠금 상태 JSON을 반환. `true`면 잠금 즉시 해제 |
| `HaruNative.getHomeworkComplete(): Boolean` | 오늘의 강제 숙제 완료 여부 |
| `HaruNative.getLockStatus(): String` | 현재 잠금 상태 JSON 반환 |
| `HaruNative.openLockSettings()` | Placelock 설정/권한/허용앱 화면 열기 |
| `HaruNative.setAutoSync(available: Boolean)` | 페이지의 강제 숙제 자동 동기화 사용 가능 여부 (내장 스크립트가 호출) |
| `HaruNative.setHomeworkInfo(left, overdue, done, total)` | 남은 숙제 수를 네이티브 잠금 화면에 표시용으로 저장 (내장 스크립트가 호출) |

`getLockStatus()` 반환 예:

```json
{
  "locked": true,
  "inPlace": true,
  "placelockEnabled": true,
  "homeworkDone": false,
  "homeworkAutoSync": true,
  "homeworkLeft": 2,
  "homeworkOverdue": 1,
  "homeworkTotal": 4,
  "places": 1,
  "currentSsid": "TNW_5G",
  "emergencyUsedToday": 0,
  "emergencyRemaining": 2,
  "emergencyUnlockActive": false,
  "emergencyUnlockUntil": 0,
  "emergencyRemainingMs": 0,
  "today": "2026-12-28"
}
```

## 7. 프로젝트 구조

```
app/src/main/java/com/tnw/harucontrol/
  MainActivity.kt           하루 통제실 WebView(원격 우선 로드 + 오프라인 폴백) + JS Bridge + ⚙/🔒 설정 버튼
  HaruBridge.kt             window.HaruNative 구현
  LockMonitorService.kt     포그라운드 서비스: Wi-Fi/위치 확인(10초), 알림, UsageStats 보조 차단
  AppBlockerService.kt      AccessibilityService: 차단 앱 실행 즉시 BlockActivity로 전환
  AppGuard.kt               차단 대상 판정(하드 예외·화이트리스트·런처 앱 캐시·포그라운드 조회)
  BlockActivity.kt          전체 화면 잠금 화면
  PledgeActivity.kt         긴급 15분 해제 서약(오타 0개, 붙여넣기 차단)
  NoPasteEditText.kt        복사·붙여넣기·자동완성 차단 EditText
  LockSettingsActivity.kt   원격 대시보드 URL·권한 온보딩·장소 등록·강제 숙제·허용 앱 설정
  LockState.kt              잠금 판정 단일 지점 + 상태 JSON
  Prefs.kt                  SharedPreferences 저장소 (하루 경계 새벽 4시)
  Places.kt                 장소 모델 + Wi-Fi/위치 감지 (프레임워크 LocationManager만 사용)
  Permissions.kt            권한 상태 확인
  Ui.kt                     공용 색상·뷰 헬퍼
  BootReceiver.kt           재부팅 후 감시 재시작
app/src/main/assets/index.html      하루 통제실 페이지 사본
app/src/main/res/xml/accessibility_service_config.xml
.github/workflows/build-apk.yml     Actions: JDK 17 + Gradle 8.7 + Android SDK 34 → assembleDebug
```

외부 의존성은 `androidx.core:core-ktx`, `androidx.appcompat:appcompat`, `com.google.android.material:material` 세 가지뿐입니다.
Play Services(FusedLocation 등)는 사용하지 않습니다.

## 8. 알려진 한계

- **실기기에서의 동작은 아직 검증되지 않았습니다.** (에뮬레이터/실기기 테스트 없이 Actions 빌드 성공까지 확인)
- **접근성 서비스는 사용자가 직접 켜야 합니다.** 앱이 자동으로 켤 수 없습니다.
- **제조사 배터리 최적화**: 삼성 등 일부 기기에서 백그라운드 감시가 끊기면 앱 정보 → 배터리 → **제한 없음**으로 설정하세요.
- **재부팅 후 자동 재시작**: Android 14 이상에서는 위치 권한이 "항상 허용"이 아니면 백그라운드에서 위치 포그라운드 서비스 시작이 제한될 수 있습니다. 그 경우 앱을 한 번 열면 감시가 다시 시작됩니다.
- **긴급 해제 도중 날짜(새벽 4시)가 넘어가면** 해제가 종료되고 잠금이 다시 켜집니다.
- debug 서명 APK이므로 Play Store 배포용이 아닙니다. 수강생 공유용 사이드로드 전용입니다.
