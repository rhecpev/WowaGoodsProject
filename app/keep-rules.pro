# 릴리스 빌드(R8) 보존 규칙
#
# 앱 코드는 줄이지 않고 이름도 그대로 둔다. Gson 이 goods.json·백업 JSON 을 클래스 칸 이름으로 채우고,
# Room·WorkManager·enum 이름(상태 문자열) 등 이름으로 찾는 곳이 많아서, 하나라도 빠지면 실행할 때만 드러난다.
# 앱 코드는 크기가 작아 줄여도 얻는 게 적다. 크기는 라이브러리(아이콘 묶음 등)를 줄여서 얻는다.
-keep class com.example.wowagoodsproject.** { *; }

# Gson: 제네릭 타입(TypeToken)과 칸 이름표를 읽을 수 있게 둔다
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
# Gson 2.10.1 은 자체 R8 규칙이 없다. 앱이 @JsonAdapter·사용자 어댑터를 쓰지 않으므로(Gson 이 이름으로 만드는 것은
# 위의 앱 클래스뿐) 어댑터 보존 규칙은 넣지 않는다. 어댑터를 쓰게 되면 Gson 권장 규칙을 더할 것.

# 새 보존 규칙이 필요한 곳은 scripts/r8_audit.py 가 찾는다(릴리스 빌드 뒤 실행: 생성자만 지워진 클래스를 보여 준다).

# WorkManager: 작업을 시작할 때 InputMerger(OverwritingInputMerger 등)를 이름으로 찾아 빈 생성자로 만든다.
# work-runtime 2.9.0 의 규칙에는 이게 빠져 있어서 R8 이 생성자를 지우면 업데이트·알림 작업이 시작도 못 하고 실패한다
# (12/03 에뮬레이터에서 확인: "Could not create Input Merger androidx.work.OverwritingInputMerger").
-keep class * extends androidx.work.InputMerger { public <init>(); }
-keep class * extends androidx.work.ListenableWorker { public <init>(android.content.Context, androidx.work.WorkerParameters); }

# 오류가 났을 때 줄 번호를 볼 수 있게
-keepattributes SourceFile, LineNumberTable

# 점검용: R8 이 지운 코드 목록과 실제 적용된 규칙 전체를 build 폴더에 남긴다(릴리스 점검 스크립트가 읽는다).
-printusage build/outputs/r8/usage.txt
-printconfiguration build/outputs/r8/configuration.txt
