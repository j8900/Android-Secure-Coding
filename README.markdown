InsecureBankv2 시큐어코딩
==========

의도적으로 취약하게 만든 Android 실습 앱 [InsecureBankv2](https://github.com/dineshshetty/Android-InsecureBankv2)를 분석하고, 찾은 취약점을 시큐어코딩으로 조치한 프로젝트입니다.

- 클라이언트: `InsecureBankv2/` (Android, Java)
- 백엔드 서버: `AndroLabServer/` (Python 2, Flask)
- 실습 계정: `dinesh / Dinesh@123$`, `jack / Jack@123$`

> 학습용 실습 앱입니다. 실제 서비스에 사용하지 마세요.

## 조치 내역 요약

| # | 취약점 | 원본 문제 | 조치 내용 | 관련 파일 |
|---|--------|-----------|-----------|-----------|
| 1 | 취약한 암호화 / 하드코딩된 키 | AES-CBC에 키 문자열이 소스에 하드코딩되고 IV가 0으로 고정 | Android Keystore에서 AES-256 키를 생성·보관하고, AES/GCM + 매번 새 IV 사용 (`IV:암호문` 형식으로 저장) | `CryptoClass.java` |
| 2 | 컴포넌트 노출 (Activity) | `PostLogin`, `DoTransfer`, `ViewStatement`, `ChangePassword`가 외부에서 직접 실행 가능해 로그인 우회 | `android:exported="false"` 지정 | `AndroidManifest.xml` |
| 3 | 취약한 Content Provider | Provider가 외부에 공개되어 로그인 사용자 목록을 누구나 조회 가능, 사용자 이름은 평문 저장 | `exported="false"` 지정, 사용자 이름을 암호화해서 저장 | `AndroidManifest.xml`, `DoLogin.java` |
| 4 | 취약한 Broadcast Receiver | 외부 앱이 `theBroadcast`를 보내 비밀번호 변경 SMS를 임의로 발송 가능 | Receiver를 `exported="false"`로 변경 | `AndroidManifest.xml` |
| 5 | 백업 취약점 | `allowBackup="true"`라서 `adb backup`으로 앱 데이터 추출 가능 | `allowBackup="false"` | `AndroidManifest.xml` |
| 6 | 디버깅 가능 앱 | `debuggable="true"`라서 JDWP로 런타임 조작 가능 | `debuggable` 속성 제거 (릴리스 기본값 false) | `AndroidManifest.xml` |
| 7 | 안전하지 않은 로깅 | 로그인 계정·비밀번호, 이체 정보 등을 `Log`로 출력 | `LogUtil`로 일원화하고 `isDebug=false`일 때 아무것도 출력하지 않음 | `LogUtil.java` 외 |
| 8 | 개발자 백도어 | `devadmin` 계정이면 비밀번호 없이 `/devlogin`으로 로그인 | 클라이언트에서 백도어 분기 제거 | `DoLogin.java` |
| 9 | 안전하지 않은 SD카드 저장 | 거래 내역을 외부 저장소에 평문 HTML로 저장해 다른 앱이 읽기·변조 가능 | 앱 내부 저장소(`getFilesDir()`)에 줄 단위로 암호화해 저장 (`Statements_<user>.enc`) | `DoTransfer.java`, `ViewStatement.java` |
| 10 | 안전하지 않은 WebView (XSS) | 거래 내역을 JavaScript가 켜진 WebView에 `file://`로 로드해 저장형 XSS 가능 | 내용을 `TextUtils.htmlEncode`로 이스케이프하고, JavaScript·파일·콘텐츠 접근 비활성화, `loadDataWithBaseURL`로 로드 | `ViewStatement.java`, `DoTransfer.java` |
| 11 | 취약한 비밀번호 변경 (인가 우회) | 서버가 요청 본문의 `username`을 그대로 믿어 다른 사용자의 비밀번호 변경 가능 | 로그인 시 서버가 랜덤 세션 토큰(유효 30분)을 발급하고, 비밀번호 변경은 `Authorization` 헤더의 토큰으로 사용자를 식별 | `app.py`, `DoLogin.java`, `ChangePassword.java` |
| 12 | 파라미터 조작 (이체) | 출금 계좌 번호를 바꾸면 다른 사람 계좌에서 출금 가능 | 출금 계좌가 로그인 사용자 소유인지 서버에서 확인하고, 아니면 `403` 응답 | `app.py` |
| 13 | 클립보드 취약점 | 계좌 번호 필드를 복사할 수 있어 다른 앱이 클립보드에서 읽기 가능 | 계좌 필드에 `textIsSelectable="false"`, `longClickable="false"` 지정 | `activity_do_transfer.xml` |

## 주요 코드

### 1. Android Keystore + AES-GCM (`CryptoClass.java`)

```java
KeyGenerator keyGenerator = KeyGenerator.getInstance(
        KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
keyGenerator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build());

Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
cipher.init(Cipher.ENCRYPT_MODE, getKey(true));   // IV는 매번 새로 생성
byte[] iv = cipher.getIV();
```

키가 소스나 APK에 남지 않으므로 디컴파일해도 키를 얻을 수 없습니다.

### 2. 세션 토큰 기반 인가 (`app.py`)

```python
# 로그인 성공 시
token = binascii.hexlify(os.urandom(32)).decode('ascii')
login_sessions[token] = (user, time.time() + 1800)

# 비밀번호 변경 시
session = login_sessions.get(request.headers.get('Authorization'))
if not session or session[1] <= time.time():
    return makejson({"message": "Unauthorized"}), 401
user = session[0]
```

### 3. 출금 계좌 소유자 확인 (`app.py`)

```python
from_account = Account.query.filter(
    Account.account_number == from_acc,
    Account.user == u.username).first()
if from_account is None:
    return makejson({"message": "Unauthorized account"}), 403
```

### 4. 안전한 WebView 설정 (`ViewStatement.java`)

```java
statement.append(TextUtils.htmlEncode(decryptedStatus));

mWebView.getSettings().setJavaScriptEnabled(false);
mWebView.getSettings().setAllowFileAccess(false);
mWebView.getSettings().setAllowContentAccess(false);
mWebView.loadDataWithBaseURL(null, statement.toString(), "text/html", "UTF-8", null);
```

## 남은 과제

아래 항목은 아직 조치하지 않았습니다.

- **HTTP 평문 통신**: 서버와 `http://`로 통신합니다. HTTPS와 인증서 피닝이 필요합니다.
- **서버의 `/devlogin` 엔드포인트**: 클라이언트 분기는 제거했지만 서버 라우트는 남아 있습니다.
- **로그인 실패 시 서버 오류**: `login()`에서 로그인에 실패하면 `token` 변수가 정의되지 않아 오류가 납니다.
- **비밀번호 평문 저장·전송**: 서버 DB에 비밀번호가 평문으로 저장되고, 이체와 계좌 조회 요청에 비밀번호를 그대로 보냅니다. 해시 저장과 토큰 인증으로 바꿔야 합니다.
- **SMS 내용**: 비밀번호를 바꾸면 이전·새 비밀번호를 SMS 본문에 담아 보냅니다.
- **`MODE_WORLD_READABLE` 사용**: `MyBroadCastReceiver`에 남아 있습니다.
- **사용자 이름 저장**: SharedPreferences에 사용자 이름이 Base64로만 저장됩니다.
- **루팅·에뮬레이터 탐지**: 파일 존재 여부만 확인하는 단순한 방식이라 쉽게 우회됩니다.
- **WebViewClient**: `MyWebViewClient`가 모든 URL을 그대로 로드합니다.

## 실행 방법

1. 서버 실행
   ```bash
   cd AndroLabServer
   pip install -r requirements.txt
   python app.py --port 8888
   ```
2. `InsecureBankv2/` 프로젝트를 Android Studio에서 빌드해 에뮬레이터나 기기에 설치합니다.
3. 앱의 Preferences 메뉴에서 서버 IP와 포트를 설정한 뒤 실습 계정으로 로그인합니다.

## 출처 및 라이선스

- 원본 프로젝트: [dineshshetty/Android-InsecureBankv2](https://github.com/dineshshetty/Android-InsecureBankv2) (Dinesh Shetty)
- 라이선스: MIT ([LICENSE](LICENSE))
