# 다운로드 및 빠른 시작

XrayFA는 현재 **Android 9.0(API 28) 이상**을 지원합니다. iOS 버전은 아직 정식 출시되지 않았습니다.

## 다운로드 채널

| 채널 | 특징 | 링크 |
| --- | --- | --- |
| **GitHub Releases** | 새 버전을 가장 빠르게 받을 수 있으며, 아키텍처별 및 범용 APK 제공 | [GitHub Releases](https://github.com/Q7DF1/XrayFA/releases) |
| **F-Droid** | 독립 빌드 배포 및 F-Droid 클라이언트를 통한 자동 업데이트 지원 | [F-Droid 페이지](https://f-droid.org/packages/com.android.xrayfa/) |

::: tip 어떤 APK를 받아야 하나요?
기기의 CPU 아키텍처를 잘 모른다면 **universal(범용) APK**를 선택하세요. 최근 대부분의 Android 스마트폰은 `arm64-v8a`를 사용합니다.
:::

::: warning 설치 채널 변경 안내
GitHub Releases와 F-Droid 설치 파일은 서명 키가 서로 다릅니다. 채널을 바꾸려면 기존 앱을 삭제 후 재설치해야 할 수 있으니 먼저 프로필과 구독 URL을 백업해 두세요.
:::

## 4단계로 빠르게 시작하기

1. **XrayFA 설치**: GitHub Releases 또는 F-Droid에서 앱을 설치합니다.
2. **프로필 또는 구독 가져오기**: Config 또는 Subscription 화면에서 클립보드, QR 코드, 구독 URL, 전체 Xray JSON 중 편한 방식으로 구성을 추가합니다. 새로 추가한 구독은 즉시 저장된 뒤 백그라운드에서 갱신되며 완료·실패 알림과 함께 트래픽·만료일·공지 정보를 카드에 표시합니다.
3. **프로필 선택**: 구성 목록에서 사용할 프로필을 선택합니다.
4. **연결 시작**: 홈(Home) 화면에서 연결 버튼을 누르고, 첫 실행 시 시스템 네트워크 터널 권한 요청을 허용합니다.

연결이 완료되면 홈 화면에서 실시간 업로드·다운로드 속도, 연결 지도, 현재 프로필 정보를 확인할 수 있으며 필요에 따라 설정에서 라우팅과 DNS를 조정할 수 있습니다.

## 홈 화면 위젯 켜기

시스템 위젯 목록을 깔끔하게 유지하기 위해 **Home screen widget** 옵션은 기본으로 꺼져 있습니다.

1. XrayFA의 **Settings → General**에서 **Home screen widget** 스위치를 켭니다.
2. Android 홈 화면 빈 곳을 길게 눌러 **위젯(Widgets)**을 열고 **XrayFA**를 추가합니다.
3. 위젯 크기를 조절해 간단한 토글 형태나 현재 프로필·연결 시간·세션 트래픽이 표시되는 확장 카드 형태로 사용할 수 있습니다.

::: info
설정에서 **Home screen widget**을 끄면 홈 화면에 배치된 기존 위젯이 제거됩니다. 다시 사용하려면 스위치를 켠 뒤 위젯을 새로 추가해 주세요.
:::
