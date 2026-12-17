# 기능 및 지원 프로토콜

XrayFA는 **Xray-core**의 탄탄한 기본기에 **Compose Multiplatform(Material 3)** 기반의 단순하고 직관적인 인터페이스를 결합했습니다.

## 주요 기능

- **프로필 및 구독 관리**: 공유 링크 가져오기(가져오기 시 보안 강화를 위해 구형 `allowInsecure` 자동 제거), 화면을 막지 않는 백그라운드 구독 업데이트와 완료/오류 알림 지원; 구독 카드의 트래픽 사용량·만료일·공지·웹사이트/지원 링크 표시, 사용자 지정 User-Agent 및 하단 내비게이션 사용량 링을 제공합니다.
- **유연한 가져오기**: 클립보드, QR 코드 스캔, 전체 사용자 지정 Xray JSON 구성 지원.
- **연결 상태 및 트래픽 확인**: 오프라인 연결 지도, 실시간 업로드·다운로드 속도 그래프, 지연 시간 측정 제공.
- **라우팅 및 DNS 설정**: 사용 환경에 맞춰 라우팅 규칙, DNS 서버 및 네트워크 옵션을 세부 조정.
- **간편한 프로필 공유**: 일반 프로필을 링크 또는 QR 코드로 빠르게 공유.
- **Android 플랫폼 통합**:
  - 크기 조절 가능한 홈 화면 연결 위젯
  - 앱별 프록시 규칙
  - 같은 Wi-Fi 기기를 위한 LAN SOCKS5 프록시 공유
  - 부팅 시 자동 시작 및 최근 앱 목록에서 숨기기
  - 상태 표시줄 실시간 알림 및 내장 로그 뷰어

::: info 전체 Xray JSON 구성 안내
전체 사용자 지정 Xray JSON 구성을 사용하는 경우 공유 링크 내보내기, 지연 시간 테스트 및 일부 트래픽 통계에 제한이 있을 수 있습니다.
:::

## 지원 프로토콜 및 전송 방식

세부 설정 필드의 지원 범위는 현재 파서와 포함된 Xray-core 버전에 따라 달라집니다.

| 구분 | 지원 항목 |
| --- | --- |
| **프록시 프로토콜** | `VLESS`, `VMess`, `Shadowsocks`, `Trojan`, `Hysteria2`, `SOCKS`, `HTTP` |
| **네트워크 전송 방식** | `RAW (TCP)`, `XHTTP`, `WebSocket (WS)`, `gRPC`, `HTTPUpgrade`, `KCP`, `XDRIVE (VLESS)` |

## 아키텍처 개요

- **코어 엔진**: [Xray-core](https://github.com/XTLS/Xray-core) ([AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite))
- **TUN 포워딩**: [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel)
- **UI 및 공유 로직**: Kotlin Multiplatform, Compose Multiplatform (Material 3), Decompose, Koin, Room Multiplatform

소스에서 직접 빌드하거나 기여하고 싶다면 [GitHub 저장소](https://github.com/Q7DF1/XrayFA)를 참고해 주세요.
