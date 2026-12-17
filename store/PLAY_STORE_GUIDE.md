# Google Play 등록 안내 (부재중 알리미 1.1.1)

작성 2026-12-17. Google Play 정책은 자주 바뀌므로 제출 직전에 Play Console 안내를 다시 확인하세요.

## 0. 가장 큰 위험: 문자·통화기록 권한 심사

이 앱은 `SEND_SMS`와 `READ_CALL_LOG`를 씁니다. Google Play에서는 **기본 문자/전화 앱이 아니면 원칙적으로 금지**이고, 정해진 예외 용도로 "권한 선언 양식"을 내서 승인받아야 합니다.

- 공식 예외 목록에 "부재중 전화 자동 답장"은 **따로 없습니다.**
- 가장 가까운 예외는 **기기 자동화(Device automation)**: "사용자가 정한 조건(트리거)에 따라 반복 작업을 자동화하는 앱". 이 예외는 SEND_SMS·READ_CALL_LOG를 모두 허용합니다. 다만 정책 문구가 "OS의 여러 영역에 걸친 자동화"라서, 단일 기능 앱은 거절될 수 있습니다(심사관 재량).
- 거절되면 현실적인 대안: ① 원스토어(국내) 등록, ② 직접 APK 배포(지금 방식), ③ Play용은 SEND_SMS를 빼고 "답장 문자 작성 화면을 열어 주는" 반자동 방식으로 바꾸기.
- 근거: [SMS·통화기록 권한 정책](https://support.google.com/googleplay/android-developer/answer/10208820), [권한 선언 양식](https://support.google.com/googleplay/android-developer/answer/9214102)

## 1. 이번 버전에서 앱에 반영한 것

| 항목 | 내용 |
|---|---|
| 패키지 이름 | `com.example.missedreply` → **`com.haeoncs.missedreply`** (com.example은 Play 등록 불가). 출시 후에는 바꿀 수 없음 |
| 대상 API | targetSdk / compileSdk **36 (Android 16)** — 2026-08-31부터 신규 앱·업데이트 필수 |
| 명시적 공개·동의 | 첫 실행 시 "무엇을 왜 쓰는지" 안내 화면 → **동의하고 계속**을 눌러야 권한 요청 |
| 권한 팝업 | 동의 직후 시스템 권한 팝업(전화·통화기록·문자·전화번호·알림) 자동 표시, 이후에도 권한이 없으면 앱 실행 때 1회 다시 요청 |
| 개인정보처리방침 | 앱 설정 → 정보 → **개인정보처리방침** (앱 안에서 전체 보기). 웹 게시용: `store/privacy-policy.html` |
| 서명 | `keystore.properties`가 있으면 release(AAB) 자동 서명. 예시: `keystore.properties.example` |
| 버전 | versionCode 2 / versionName 1.1.0 |

## 2. 사용자가 해야 할 일 (순서대로)

1. **Play 개발자 계정** 등록(일회 25달러). 개인 계정이면 출시 전 "테스터 12명 × 14일 비공개 테스트" 조건이 있습니다(조직 계정은 면제).
2. **개인정보처리방침을 공개 주소에 올리기**: `store/privacy-policy.html`을 GitHub Pages나 haeoncs.com 같은 곳에 올린 뒤 그 주소를 Play Console에 입력. 앱 안 웹 링크도 쓰려면 `ui/PrivacyPolicy.kt`의 `URL`에 같은 주소를 넣고 다시 빌드.
3. **업로드 키 만들기**(한 번만, 비밀번호는 직접 입력하고 잘 보관):
   ```powershell
   & "C:\Users\sston\AndroidBuild\jdk17\bin\keytool.exe" -genkeypair -v -keystore "C:\Users\sston\AndroidBuild\keys\missedreply-upload.jks" -alias upload -keyalg RSA -keysize 2048 -validity 10000
   ```
   그다음 `keystore.properties.example`을 `keystore.properties`로 복사해 경로·비밀번호를 채웁니다. (이 두 파일은 Git에 올리지 않음)
4. **AAB 빌드**: `gradlew.bat bundleRelease` → `app/build/outputs/bundle/release/app-release.aab` 업로드. "Play 앱 서명" 사용.
5. Play Console **앱 콘텐츠** 항목 작성(아래 3~6장 내용 복사).
6. **시연 영상** 촬영(권한 선언·포그라운드 서비스 선언에 필요): 첫 실행 동의 화면 → 권한 허용 → 규칙 켜기 → 다른 폰에서 전화 → 받지 않음 → 자동 문자 도착 → 기록 탭 확인. YouTube(일부 공개) 링크로 제출.

## 3. 권한 선언 양식 (Permissions Declaration Form)

- 핵심 기능 선택: **Device automation**
- 설명(영문, 그대로 붙여 넣기):

> MissedReply lets the user automate a repetitive task: replying to calls they could not answer. The user sets their own trigger conditions (which SIM/number, time window and days, saved contacts only / unknown numbers only, rejected calls included or not, repeat-send cooldown) and their own message text. When a call that matches these user-defined conditions is missed, the app automatically sends the user's message by SMS/MMS from the SIM that received the call.
> READ_CALL_LOG is required to detect that a call was actually missed (not answered), and to read the caller's number and the receiving SIM. SEND_SMS is required to send the reply automatically while the phone is unattended (driving, meetings, at night); opening the messaging app with an SMS intent would defeat the core purpose because the user is unavailable. All data stays on the device; nothing is uploaded, sold or shared, and the app has no ads or analytics. A prominent disclosure and consent screen is shown before any permission is requested.

- 앱 액세스: "모든 기능을 특별한 액세스 없이 사용 가능"(로그인 없음). 심사 안내: "실제 SIM이 있는 기기에서 다른 전화로 걸고 받지 않으면 자동 문자가 발송됩니다."

## 4. 포그라운드 서비스 선언 (specialUse)

- 유형: **Special use** — 부재중 전화를 놓치지 않도록 통화기록 변화를 상시 감시.
- 사용자 영향: 서비스가 멈추면 부재중 전화에 답장이 나가지 않음. 상단 알림으로 동작 중임을 항상 표시하며, 홈 화면 스위치로 언제든 끌 수 있음.
- 시연 영상: 2장 6번 영상과 같이 사용 가능.

## 5. 데이터 보안(Data safety) 답변

모든 처리가 기기 안에서만 이뤄지고 개발자에게 전송되지 않으므로, Google 기준으로 **"수집"·"공유"에 해당하지 않습니다.**

| 질문 | 답 |
|---|---|
| 필수 사용자 데이터 유형을 수집하거나 공유하나요? | **아니요** |
| (참고) 기기 안에서만 처리하는 데이터 | 통화기록, 전화번호, 연락처 이름(통화기록의 캐시), 답장 문구, 발송 기록, 사용자가 고른 사진 |
| 전송 중 암호화 | 해당 없음(앱이 인터넷 전송을 하지 않음) |
| 데이터 삭제 요청 방법 | 앱의 기록 화면에서 삭제, 또는 앱 삭제 시 전부 삭제 |

> 주의: 답장 문자는 사용자의 통신사를 통해 "사용자가 정한 상대(부재중 발신자)"에게 사용자가 쓴 문구로 보내지는 것이므로 개발자의 수집·공유로 보지 않았습니다. 심사에서 다르게 판단하면 "전화번호 / 앱 기능 / 공유" 로 바꿔 신고하세요.

## 6. 그 밖의 앱 콘텐츠 항목

- 광고: 없음 · 대상 연령: 18세 이상(또는 13세 이상) · 콘텐츠 등급 설문: 유틸리티, 해당 항목 없음
- 정부 앱 아님, 금융 기능 없음, 건강 앱 아님
- **배터리 최적화 제외 요청(REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)**: 핵심 기능이 백그라운드 상시 동작에 달려 있어 사용. 심사에서 문제가 되면 매니페스트에서 이 권한을 빼고 "설정 화면 열기" 안내만 남기면 됩니다.

## 7. 스토어 등록정보 초안

- 앱 이름: 부재중 알리미
- 개발자 이름: 해온서티시스템 · 웹사이트: https://www.haeoncs.com · 이메일: haeoncs@haeoncs.com
- 간단한 설명(80자 이내): 받지 못한 전화에 내가 정한 문구를 자동으로 문자로 보내 드려요. 듀얼 SIM 지원.
- 자세한 설명:

```
운전 중, 회의 중, 잠든 사이 받지 못한 전화에 자동으로 답장 문자를 보내 드립니다.

■ 주요 기능
• 부재중 전화가 온 SIM(번호)에서 바로 답장 — 듀얼 SIM 지원
• 번호별로 다른 문구와 답장 시간·요일 설정
• {이름} {번호} {시간} {날짜} 자동 채우기
• 문자(SMS·장문) 또는 MMS(사진 첨부) 선택
• 같은 번호 재발송 제한, 저장된 연락처만/모르는 번호만 답장
• 발송 기록과 테스트 문자 보내기

■ 개인정보
모든 설정과 기록은 휴대폰 안에만 저장되며 서버로 전송되지 않습니다. 광고가 없습니다.

■ 안내
문자 요금은 이용 중인 통신사 요금제를 따릅니다. 일반전화·대표번호·발신번호 표시제한 전화에는 보내지 않습니다.
```

- 필요한 그래픽: 앱 아이콘 512×512 PNG, 그래픽 이미지 1024×500, 휴대폰 스크린샷 2~8장.
