# 부재중 알리미 (MissedReply)

부재중 전화가 오면 **그 전화가 걸려 온 SIM(번호)에서** 미리 정한 문구를 자동으로 문자(SMS/장문/MMS)로 보내 주는 개인용 안드로이드 앱입니다. 듀얼 SIM(번호 2개)을 지원합니다.

## 기능

- 자동 답장 **켜기/끄기** 스위치 (전체 + SIM별)
- **SIM별 설정**: 번호마다 다른 문구, 다른 답장 시간
- **답장 시간 지정**: 시작/종료 시각 + 요일 (자정을 넘기는 야간 구간 지원)
- **문구 관리**: 추가 · 수정 · 삭제, `{이름}` `{번호}` `{시간}` `{날짜}` 변수, 미리보기
- **전송 방식**: 문자(SMS, 긴 내용은 자동 분할) 또는 MMS(이미지 첨부 가능, 실패 시 문자로 대체)
- **백그라운드 상시 동작**: 포그라운드 서비스 + 통화기록 감시 + 전화 상태 수신기 + 부팅 시 자동 시작
- 추가 기능: 같은 번호 재발송 제한, 휴대폰 번호에만 발송, 저장된 연락처/모르는 번호 필터, 거절한 전화 포함 옵션, 발송 기록(성공·실패·건너뜀 사유), 테스트 문자 발송

## APK 만들기

### A) GitHub 클라우드 빌드 (설치 없이)
1. 이 폴더를 GitHub 저장소(비공개 권장)에 올립니다.
2. 저장소의 **Actions → Build APK → Run workflow**
3. 완료 후 **Artifacts**의 `MissedReply-debug-apk` 를 내려받아 압축을 풀면 `app-debug.apk` 가 나옵니다.

### B) Android Studio
1. Android Studio(최신 안정판)로 이 폴더를 엽니다. (Gradle Sync 가 끝날 때까지 대기)
2. 폰에서 USB 디버깅을 켜고 연결한 뒤 **Run ▶**, 또는 **Build → Build APK(s)** 로 `app/build/outputs/apk/debug/app-debug.apk` 생성.

명령줄: `./gradlew assembleDebug` (JDK 17 + Android SDK 34 필요)

## 폰에 설치하고 처음 설정하기

1. APK 를 폰으로 옮겨 설치합니다. (출처를 알 수 없는 앱 설치 허용 필요. 삼성 폰은 *Auto Blocker* 가 켜져 있으면 꺼야 해요.)
2. 앱을 처음 열면 안내 화면이 나옵니다. **동의하고 계속** → 이어서 뜨는 권한 팝업(전화, 통화기록, 문자, 알림)을 모두 허용 → 배터리 최적화 제외 화면에서 허용합니다.
   - 권한 허용이 눌리지 않으면: **설정 → 앱 → 부재중 알리미 → 오른쪽 위 ⋮ → "제한된 설정 허용"** 후 다시 시도 (Android 13+ 직접 설치 앱의 제한).
3. **배터리 최적화 제외**를 설정합니다. (삼성: 설정 → 배터리 → 백그라운드 사용 제한 → *절전 예외 앱* 에 추가)
4. 홈 화면에서 SIM 1, SIM 2 중 답장할 번호를 켜고 문구와 시간을 고릅니다.
5. **테스트 문자 보내 보기**로 본인의 다른 번호에 실제 발송이 되는지 확인합니다.
6. 다른 전화로 걸어서 받지 않고 끊기게 둔 뒤, **기록 탭**에서 결과를 확인합니다.

## 동작 원리 (요약)

- `AutoReplyService`(포그라운드 서비스)가 통화기록(CallLog)의 변화를 감시합니다.
- `PhoneStateReceiver` 는 통화가 끝날 때 한 번 더 확인하는 안전망이며, 벨이 울릴 때 SIM 힌트를 저장합니다.
- `MissedCallProcessor` 가 새 부재중 전화를 찾아 규칙(SIM·시간·대상·재발송 제한)을 검사하고, 통과하면 `MessageSender` 로 **그 SIM** 의 `SmsManager` 로 발송합니다.
- 켠 시점 이전의 부재중 전화, 15분 넘게 지난 전화에는 답장하지 않습니다.

## 알아둘 점

- 1.1.0부터 Google Play 등록 준비가 들어 있습니다(패키지 `com.haeoncs.missedreply`, 동의 화면, 개인정보처리방침). 다만 통화기록·문자 권한은 Play 심사 승인이 필요합니다. 절차는 `store/PLAY_STORE_GUIDE.md` 참고.
- 일반전화·대표번호(1588 등)·발신번호 표시제한 전화는 문자를 받을 수 없어 기본으로 건너뜁니다.
- MMS 는 통신사/기기별 차이가 커서 **테스트 문자로 꼭 확인**하세요. 실패하면 설정에 따라 문자로 자동 재전송합니다.
- 요금은 통신사 요금제를 따릅니다(문자 무제한 요금제가 아니면 발송 건수만큼 과금될 수 있어요).

## 프로젝트 구조

```
app/src/main/java/com/example/missedreply/
  MainActivity.kt
  core/      Perms, CallLogReader, SimHelper, MessageSender, MmsPduBuilder, ImageUtil, MissedCallProcessor
  data/      Models, Store(저장소), Schedule(시간 규칙), NumberUtil, TemplateRenderer
  service/   AutoReplyService, PhoneStateReceiver, BootReceiver, SendResultReceiver
  ui/        MainApp, HomeScreen, TemplatesScreen(+편집기), HistoryScreen, SettingsScreen, AppViewModel, theme/
app/src/test/  Schedule / 번호 / 문구 / MMS PDU 단위 테스트
```
